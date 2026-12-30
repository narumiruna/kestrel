'use client';

import { useCallback, useLayoutEffect, useRef, useState } from 'react';
import type { LibraryFilter } from '@/components/dashboard/librarySearch';
import { type PanelState, type PanelTool, togglePanel } from './workspace';

export function useWorkspacePanels() {
  const [state, setState] = useState<PanelState>({ tool: 'library', open: true });
  const [filter, setFilter] = useState<LibraryFilter>('all');
  const searchRef = useRef<HTMLInputElement>(null);
  const lastControl = useRef<HTMLElement | null>(null);
  const [focus, setFocus] = useState<'search' | 'restore' | 'name' | null>(null);
  const panel = state.open ? state.tool : ('closed' as const);

  const openLibrary = useCallback((filter?: LibraryFilter, search = false) => {
    if (filter) setFilter(filter);
    setState({ tool: 'library', open: true });
    setFocus(search ? 'search' : 'restore');
  }, []);

  const openEditor = useCallback((isNew = false) => {
    setState({ tool: 'editor', open: true });
    setFocus(isNew ? 'name' : null);
  }, []);

  const focusMap = useCallback((tool?: PanelTool) => {
    setState((current) => ({ tool: tool ?? current.tool, open: false }));
  }, []);

  function toggle(tool: PanelTool) {
    const next = togglePanel(state, tool);
    setState(next);
    setFocus(next.open && tool === 'library' ? 'restore' : null);
  }

  useLayoutEffect(() => {
    if (!focus) return;
    const frame = requestAnimationFrame(() => {
      if (focus === 'name') {
        const input = document.querySelector<HTMLElement>('#workspace-editor [data-draft-name]');
        const body = input?.closest('.index-card-body');
        if (body) body.scrollTop = 0;
        input?.focus();
      } else {
        const previous = lastControl.current;
        const target =
          focus === 'restore' && previous?.isConnected && !previous.matches(':disabled')
            ? previous
            : searchRef.current;
        target?.focus({ preventScroll: true });
      }
      setFocus(null);
    });
    return () => cancelAnimationFrame(frame);
  }, [focus]);

  return {
    panel,
    tool: state.tool,
    filter,
    setFilter,
    searchRef,
    lastControl,
    toggle,
    openLibrary,
    openEditor,
    toggleMapFocus: () => toggle(state.tool),
    focusMap,
  };
}
