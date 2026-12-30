import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';

const readStyle = (name: string) =>
  readFileSync(new URL(`../app/${name}.css`, import.meta.url), 'utf8');
const account = readStyle('account-ui');

// Source assertions only: browser computed-style checks remain a separate gate.
function declarations(selector: string, source = account) {
  const blocks = [
    ...source.replace(/\/\*[\s\S]*?\*\//g, '').matchAll(/([^{}]+)\{([^{}]*)\}/g),
  ].filter((match) =>
    match[1]
      .trim()
      .split(',')
      .some((part) => part.trim() === selector),
  );
  assert.ok(blocks.length > 0, `Missing rule: ${selector}`);
  return Object.fromEntries(
    blocks.flatMap((match) =>
      match[2]
        .split(';')
        .filter((part) => part.trim())
        .map((part) => {
          const colon = part.indexOf(':');
          return [part.slice(0, colon).trim(), part.slice(colon + 1).trim()];
        }),
    ),
  );
}

function media(query: string) {
  const start = account.indexOf(`@media (${query}) {`);
  assert.notEqual(start, -1, `Missing media query: ${query}`);
  const open = account.indexOf('{', start);
  let depth = 1;
  let end = open + 1;
  for (; depth > 0 && end < account.length; end += 1) {
    if (account[end] === '{') depth += 1;
    if (account[end] === '}') depth -= 1;
  }
  assert.equal(depth, 0);
  return account.slice(open + 1, end - 1);
}

test('Account selectors have one stylesheet owner; shared rail and controls stay separate', () => {
  const dedicated =
    /\.(?:account-[\w-]+|kc-account-popover|kc-shell-account|android-qr-login[\w-]*|password-field|password-visibility|change-password[\w-]*)\b/;
  for (const name of [
    'globals',
    'redesign',
    'map-workspace',
    'radix-ui',
    'workspace-theme',
    'workspace-ux',
  ]) {
    assert.doesNotMatch(readStyle(name), dedicated, `${name}.css owns an Account rule`);
  }
  assert.match(readStyle('map-workspace'), /\.workspace-rail \.rail-account\[aria-current\]/);
  assert.match(readStyle('radix-ui'), /\.rt-TextFieldRoot\s*\{/);
  assert.match(readStyle('globals'), /\.button-link\s*\{/);
});

test('Account and Map share the same rail and panel tracks', () => {
  const workspace = readStyle('map-workspace');
  const tracks = declarations('.single-workspace', workspace);
  assert.equal(tracks['--rail-width'], '68px');
  assert.equal(tracks['--panel-width'], '318px');
  assert.equal(
    declarations('.cartographer-stage.single-workspace', workspace)['grid-template-columns'],
    'var(--rail-width) var(--panel-width) minmax(0, 1fr)',
  );
  assert.equal(
    declarations('.kc-shell-account')['grid-template-columns'],
    'var(--rail-width) minmax(0, 1fr)',
  );
  const desktop = account.split('@media')[0];
  assert.equal(
    declarations('.account-settings-layout', desktop)['grid-template-columns'],
    'var(--panel-width) minmax(0, 1fr)',
  );
  assert.equal(declarations('.account-sidebar', desktop).overflow, 'auto');
  assert.equal(declarations('.account-settings-content', desktop).overflow, 'auto');
  assert.equal(declarations('.account-identity')['margin-top'], 'auto');
  assert.equal(declarations('.account-security-list').gap, '0');
  assert.equal(declarations('.account-security-row').padding, '12px 0');
  assert.equal(declarations('.account-security-row')['border-top'], '1px solid var(--border)');
});

test('Account opens directly and the old popup no longer owns sign-out', () => {
  const rail = readFileSync(new URL('./cartographer/WorkspaceRail.tsx', import.meta.url), 'utf8');
  const sidebar = readFileSync(
    new URL('../app/dashboard/account/AccountSidebar.tsx', import.meta.url),
    'utf8',
  );
  assert.match(rail, /<Link\s+className="rail-account"/);
  assert.doesNotMatch(rail, /PopoverFrame|onLogout/);
  assert.doesNotMatch(account, /kc-account-popover|account-menu-/);
  assert.match(sidebar, /onSignOut\(event\.currentTarget\)/);
});

test('Account responsive rules retain their breakpoints and final narrow-screen values', () => {
  for (const selector of [
    '.account-security-grid',
    '.account-security-confirm',
    '.android-qr-login-layout',
  ]) {
    assert.equal(declarations(selector, media('max-width: 800px'))['grid-template-columns'], '1fr');
  }
  const section = declarations('.account-security-section-header', media('max-width: 767px'));
  assert.equal(section['align-items'], 'center');
  assert.equal(section['flex-direction'], 'row');
  assert.equal(section['flex-wrap'], 'wrap');
  const narrow = media('max-width: 560px');
  assert.equal(declarations('.account-security-row', narrow)['flex-direction'], 'column');
  assert.equal(declarations('.account-security-row button', narrow).width, '100%');
  assert.doesNotMatch(narrow, /\.account-security-shell\s*\{/);
  assert.equal(
    declarations('.account-appearance-options', media('max-width: 640px'))['grid-template-columns'],
    'minmax(0, 1fr)',
  );
  assert.equal(
    declarations('.account-settings-layout', media('max-width: 960px'))['grid-template-columns'],
    'minmax(0, 1fr)',
  );
});

test('Password inputs retain their Account-specific control reset', () => {
  assert.deepEqual(declarations('.password-field .password-input input.rt-TextFieldInput'), {
    background: 'transparent',
    border: '0',
    'box-shadow': 'none',
    'min-height': '0',
    padding: '0',
  });
  assert.equal(declarations('.password-field .password-visibility').height, '44px');
  assert.equal(
    declarations('.change-password-form .account-security-actions')['justify-content'],
    'flex-start',
  );
});
