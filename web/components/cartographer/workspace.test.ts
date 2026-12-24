import assert from 'node:assert/strict';
import test from 'node:test';
import { type PanelState, readWorkspaceRequest, togglePanel, workspaceHref } from './workspace.ts';

test('Library entry filters never select a map item or create a draft', () => {
  for (const filter of ['all', 'places', 'routes']) {
    assert.deepEqual(readWorkspaceRequest(`?library=${filter}`), {
      library: filter,
      panel: null,
      kind: 'routes',
      selected: null,
      create: false,
    });
  }
  assert.equal(readWorkspaceRequest('?library=unknown').library, null);
});

test('direct links and history traversal identify the same item, not its name', () => {
  assert.deepEqual(readWorkspaceRequest('?kind=places&selected=p%2F1'), {
    library: null,
    panel: null,
    kind: 'places',
    selected: 'p/1',
    create: false,
  });
  for (const kind of ['routes', 'places']) {
    assert.deepEqual(readWorkspaceRequest(`?kind=${kind}&new=1&selected=old`), {
      library: null,
      panel: null,
      kind,
      selected: null,
      create: true,
    });
  }
});

test('Account links round-trip the saved item, filter and open or closed map panel', () => {
  for (const panel of ['editor', 'closed', 'library'] as const) {
    const location = { kind: 'places', selected: 'p/1 & +?', library: 'routes', panel } as const;
    const href = workspaceHref('account', location);
    const account = new URL(href, 'https://example.test');
    assert.equal(account.pathname, '/dashboard/account');
    const request = readWorkspaceRequest(account.search);
    assert.deepEqual(request, {
      ...location,
      panel: panel === 'library' ? null : panel,
      create: false,
    });
    assert.equal(workspaceHref('map', request), `/dashboard/map${account.search}`);
  }
});

test('a closed panel remembers Editor only until the user chooses a panel', () => {
  const request = readWorkspaceRequest('?panel=closed&tool=editor');
  assert.equal(request.closedTool, 'editor');
  assert.equal(workspaceHref('account', request), '/dashboard/account?panel=closed&tool=editor');
  assert.equal(workspaceHref('map', request), '/dashboard/map?panel=closed&tool=editor');
  assert.equal(workspaceHref('map', { ...request, panel: 'library' }), '/dashboard/map');
  assert.equal(
    workspaceHref('map', { ...request, panel: 'editor' }),
    '/dashboard/map?panel=editor',
  );
  assert.equal(readWorkspaceRequest('?panel=closed&tool=other').closedTool, undefined);
  assert.equal(readWorkspaceRequest('?tool=editor').closedTool, undefined);
});

test('leaving settings cannot replay a discarded draft or use arbitrary return URLs', () => {
  const request = readWorkspaceRequest(
    '?new=1&selected=old&panel=other&returnTo=https://example.test',
  );
  assert.equal(workspaceHref('map', request), '/dashboard/map');
  assert.equal(
    workspaceHref('map', { ...request, panel: 'editor' }),
    '/dashboard/map?panel=editor',
  );
});

test('switching tools does not collapse first; focus map restores the last tool', () => {
  let state: PanelState = { tool: 'library', open: true };
  state = togglePanel(state, 'editor');
  assert.deepEqual(state, { tool: 'editor', open: true });
  state = togglePanel(state, 'editor');
  assert.deepEqual(state, { tool: 'editor', open: false });
  assert.deepEqual(togglePanel(state, state.tool), { tool: 'editor', open: true });
  assert.deepEqual(togglePanel(state, 'library'), { tool: 'library', open: true });
});
