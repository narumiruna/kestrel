import type { LibraryFilter } from '../dashboard/librarySearch.ts';
import type { LibraryEntry } from '../dashboard/librarySort.ts';

export type MapKind = LibraryEntry['kind'];
export type PanelTool = 'library' | 'editor';
export type PanelState = { tool: PanelTool; open: boolean };

export function togglePanel(state: PanelState, tool: PanelTool): PanelState {
  return { tool, open: state.tool !== tool || !state.open };
}

export function readWorkspaceRequest(search: string) {
  const params = new URLSearchParams(search);
  const kind: MapKind = params.get('kind') === 'places' ? 'places' : 'routes';
  const create = params.get('new') === '1';
  const filter = params.get('library');
  const library: LibraryFilter | null =
    filter === 'all' || filter === 'places' || filter === 'routes' ? filter : null;
  return { library, kind, selected: create ? null : params.get('selected'), create };
}
