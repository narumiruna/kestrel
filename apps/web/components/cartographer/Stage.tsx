'use client';

import { useTranslations } from 'next-intl';
import type { ReactNode } from 'react';
import type { MapKind, PanelTool } from './workspace';

type StageProps = {
  children: ReactNode;
  mode: MapKind;
  panel: PanelTool | 'closed';
  rail: ReactNode;
  map: ReactNode;
  library: ReactNode;
  editor: ReactNode;
  onLibraryFocus: (target: HTMLElement) => void;
  onWorkbar: (bar: HTMLDivElement | null) => void;
};

export function Stage({
  children,
  mode,
  panel,
  rail,
  map,
  library,
  editor,
  onLibraryFocus,
  onWorkbar,
}: StageProps) {
  const t = useTranslations('Stage');
  const tabs = useTranslations('WorkspaceTabs');

  return (
    <main
      className={`cartographer-stage cartographer-stage-${mode} cartographer-stage-map single-workspace`}
      data-panel={panel}
    >
      {rail}
      <aside
        onFocusCapture={(e) => onLibraryFocus(e.target)}
        id="workspace-library"
        className="workspace-library"
        aria-label={tabs('library')}
        hidden={panel !== 'library'}
      >
        {library}
      </aside>
      <aside
        id="workspace-editor"
        className="workspace-editor"
        aria-label={t('editor')}
        hidden={panel !== 'editor'}
      >
        {editor}
      </aside>
      <div className="cartographer-map-layer">{map}</div>
      <div className="workspace-workbar" ref={onWorkbar} />
      {children}
    </main>
  );
}
