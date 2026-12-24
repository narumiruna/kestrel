import assert from 'node:assert/strict';
import test from 'node:test';
import { type PanelState, readWorkspaceRequest, togglePanel } from './workspace.ts';

test('Library entry filters never select a map item or create a draft', () => {
  for (const filter of ['all', 'places', 'routes']) {
    assert.deepEqual(readWorkspaceRequest(`?library=${filter}`), {
      library: filter,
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
    kind: 'places',
    selected: 'p/1',
    create: false,
  });
  for (const kind of ['routes', 'places']) {
    assert.deepEqual(readWorkspaceRequest(`?kind=${kind}&new=1&selected=old`), {
      library: null,
      kind,
      selected: null,
      create: true,
    });
  }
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
