import assert from 'node:assert/strict';
import test from 'node:test';
import {
  oidcAccountHref,
  rememberAiWorkspace,
  resolveAccountNavigation,
  restoreAiWorkspace,
} from './accountNavigation.ts';

const base = 'https://kestrel.test/dashboard/account';

test('account settings defaults to Preferences and accepts category targets', () => {
  for (const hash of ['', '#preferences', '#unknown', '#%E0%A4%A']) {
    const navigation = resolveAccountNavigation(new URL(`${base}${hash}`));
    assert.equal(navigation.section, 'preferences');
    assert.equal(navigation.target, 'preferences');
    assert.equal(navigation.linked, false);
  }
  assert.equal(resolveAccountNavigation(new URL(`${base}#security`)).section, 'security');
});

test('AI assistant links select the AI section and preserve their target', () => {
  const navigation = resolveAccountNavigation(new URL(`${base}#ai-assistant`));
  assert.equal(navigation.section, 'ai-assistant');
  assert.equal(navigation.target, 'ai-assistant');
  assert.equal(navigation.href, '/dashboard/account#ai-assistant');
  assert.equal(navigation.linked, false);
  const linked = resolveAccountNavigation(new URL(`${base}?oidc=linked#ai-assistant`));
  assert.equal(linked.section, 'security');
  assert.equal(linked.target, 'security');
});

test('changing the account section keeps the map return context separate from the hash', () => {
  for (const hash of ['#preferences', '#security', '#ai-assistant', '#devices-heading']) {
    const url = new URL(
      `${base}?panel=editor&kind=places&selected=place%2F1&library=places${hash}`,
    );
    assert.deepEqual(resolveAccountNavigation(url).workspace, {
      panel: 'editor',
      kind: 'places',
      selected: 'place/1',
      library: 'places',
      create: false,
    });
  }
});

test('legacy security links resolve to Security before scrolling to the heading', () => {
  for (const target of ['sign-in-heading', 'sessions-heading', 'devices-heading']) {
    const navigation = resolveAccountNavigation(new URL(`${base}#${target}`));
    assert.equal(navigation.section, 'security');
    assert.equal(navigation.target, target);
    assert.equal(navigation.href, `/dashboard/account#${target}`);
  }
});

test('OIDC success selects Security and consumes only the OIDC query parameter', () => {
  const url = new URL(`${base}?oidc=linked&keep=one&keep=two#preferences`);
  const navigation = resolveAccountNavigation(url);
  assert.equal(navigation.section, 'security');
  assert.equal(navigation.target, 'security');
  assert.equal(navigation.linked, true);
  assert.equal(navigation.href, '/dashboard/account?keep=one&keep=two#security');
  assert.equal(url.searchParams.get('oidc'), 'linked', 'resolution must not mutate its input');
  const reloaded = resolveAccountNavigation(new URL(navigation.href, base));
  assert.equal(reloaded.section, 'security');
  assert.equal(reloaded.linked, false);
});

test('OIDC success and Back keep the view, but only success sets the notice', () => {
  const { workspace } = resolveAccountNavigation(
    new URL(`${base}?selected=p%2F1&kind=places&library=places&panel=editor&unknown=x`),
  );
  for (const linked of [true, false]) {
    const result = resolveAccountNavigation(new URL(oidcAccountHref(workspace, linked), base));
    assert.equal(result.linked, linked);
    assert.equal(result.section, 'security');
    assert.deepEqual(result.workspace, workspace);
    assert.equal(
      result.href,
      '/dashboard/account?kind=places&selected=p%2F1&library=places&panel=editor#security',
    );
  }
});

test('AI return consumes the view once for the same attempt and session, before provider status is known', (t) => {
  const values = new Map<string, string>();
  const sessionStorage = {
    getItem: (key: string) => values.get(key) ?? null,
    setItem: (key: string, value: string) => values.set(key, value),
    removeItem: (key: string) => values.delete(key),
  };
  const original = Object.getOwnPropertyDescriptor(globalThis, 'window');
  Object.defineProperty(globalThis, 'window', { configurable: true, value: { sessionStorage } });
  t.after(() => {
    if (original) Object.defineProperty(globalThis, 'window', original);
    else Reflect.deleteProperty(globalThis, 'window');
  });
  const workspace = resolveAccountNavigation(
    new URL(`${base}?selected=r1&panel=closed&tool=editor&library=routes&unknown=ignored`),
  ).workspace;
  rememberAiWorkspace('a1', 'session', workspace);
  const url = new URL(`${base}?aiAttempt=a1#ai-assistant`);
  const other = new URL(`${base}?aiAttempt=a2#ai-assistant`);
  restoreAiWorkspace(other, 'session');
  restoreAiWorkspace(url, 'other');
  assert.equal(other.search, '?aiAttempt=a2');
  assert.equal(url.search, '?aiAttempt=a1');
  restoreAiWorkspace(url, 'session');
  assert.equal(url.search, '?aiAttempt=a1&selected=r1&library=routes&panel=closed&tool=editor');
  assert.equal(url.hash, '#ai-assistant');
  assert.deepEqual(resolveAccountNavigation(url).workspace, workspace);
  assert.equal(values.size, 0);
  sessionStorage.setItem = () => {
    throw new Error('storage unavailable');
  };
  assert.doesNotThrow(() => rememberAiWorkspace('a2', 'session', workspace));
});

test('non-success OIDC parameters and selected category survive navigation and refresh', () => {
  for (const hash of ['#preferences', '#security', '#sessions-heading', '#ai-assistant']) {
    const url = new URL(`${base}?oidc=cancelled&keep=one${hash}`);
    const initial = resolveAccountNavigation(url);
    assert.equal(initial.linked, false);
    assert.equal(initial.href, `${url.pathname}${url.search}${url.hash}`);
    assert.deepEqual(resolveAccountNavigation(new URL(initial.href, base)), initial);
  }
});
