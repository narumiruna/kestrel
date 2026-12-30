import type { LibraryFilter } from '../dashboard/librarySearch.ts';
import type { LibraryEntry } from '../dashboard/librarySort.ts';

export type MapKind = LibraryEntry['kind'];
export type PanelTool = 'library' | 'editor';
export type PanelState = { tool: PanelTool; open: boolean };

export function togglePanel(state: PanelState, tool: PanelTool): PanelState {
  return { tool, open: state.tool !== tool || !state.open };
}

export type WorkspaceLocation = {
  kind: MapKind;
  selected: string | null;
  library: LibraryFilter | null;
  panel: PanelTool | 'closed' | null;
  closedTool?: PanelTool;
};

export function workspaceParams(location: WorkspaceLocation) {
  const query = new URLSearchParams();
  if (location.kind === 'places') query.set('kind', location.kind);
  if (location.selected) query.set('selected', location.selected);
  if (location.library && location.library !== 'all') query.set('library', location.library);
  if (location.panel && location.panel !== 'library') query.set('panel', location.panel);
  if (location.panel === 'closed' && location.closedTool === 'editor') query.set('tool', 'editor');
  return query;
}

export function workspaceHref(page: 'map' | 'account', location: WorkspaceLocation) {
  const query = workspaceParams(location);
  return `/dashboard/${page}${query.size ? `?${query}` : ''}`;
}

export function readWorkspaceRequest(search: string): WorkspaceLocation & { create: boolean } {
  const params = new URLSearchParams(search);
  const kind: MapKind = params.get('kind') === 'places' ? 'places' : 'routes';
  const create = params.get('new') === '1';
  const filter = params.get('library');
  const library: LibraryFilter | null =
    filter === 'all' || filter === 'places' || filter === 'routes' ? filter : null;
  const panel = params.get('panel');
  return {
    library,
    kind,
    selected: create ? null : params.get('selected'),
    create,
    panel: panel === 'editor' || panel === 'closed' ? panel : null,
    ...(panel === 'closed' && params.get('tool') === 'editor'
      ? { closedTool: 'editor' as const }
      : {}),
  };
}
