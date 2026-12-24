'use client';

import { useTranslations } from 'next-intl';
import { type ReactNode, useRef } from 'react';
import { BrandMark } from '@/components/BrandMark';
import { LayersIcon, Pencil1Icon, PlusIcon } from '@/components/ui/icons';
import { Button, Menu, MenuSurface } from '@/components/ui/radix-ui';
import type { MapKind, PanelTool } from './workspace';

type StageProps = {
  children: ReactNode;
  mode: MapKind;
  panel: PanelTool | 'closed';
  services: ReactNode;
  map: ReactNode;
  library: ReactNode;
  editor: ReactNode;
  onLibraryFocus: (target: HTMLElement) => void;
  onToggle: (tool: PanelTool) => void;
  onNew: (kind: MapKind) => void;
  onWorkbar: (bar: HTMLDivElement | null) => void;
};

export function Stage({
  children,
  mode,
  panel,
  services,
  map,
  library,
  editor,
  onLibraryFocus,
  onToggle,
  onNew,
  onWorkbar,
}: StageProps) {
  const t = useTranslations('Stage');
  const tm = useTranslations('MapWorkspace');
  const tabs = useTranslations('WorkspaceTabs');
  const creating = useRef(false);

  function create(kind: MapKind) {
    creating.current = true;
    onNew(kind);
  }

  return (
    <main
      className={`cartographer-stage cartographer-stage-${mode} cartographer-stage-map single-workspace`}
      data-panel={panel}
    >
      <nav className="workspace-rail" aria-label={t('mapWorkspacePanels')}>
        <BrandMark titleAs="h1" subtitle={t('mapWorkspacePanels')} />
        <MenuSurface
          align="start"
          side="right"
          onCloseAutoFocus={(event) => {
            if (creating.current) event.preventDefault();
            creating.current = false;
          }}
          trigger={
            <Button type="button" className="rail-new">
              <PlusIcon aria-hidden />
              {t('newItem')}
            </Button>
          }
        >
          <Menu.Item className="ui-menu-item" onSelect={() => create('routes')}>
            {tm('newRoute')}
          </Menu.Item>
          <Menu.Item className="ui-menu-item" onSelect={() => create('places')}>
            {tm('newPlace')}
          </Menu.Item>
        </MenuSurface>
        <Button
          type="button"
          variant="ghost"
          aria-expanded={panel === 'library'}
          aria-controls="workspace-library"
          onClick={() => onToggle('library')}
        >
          <LayersIcon aria-hidden />
          {tabs('library')}
        </Button>
        <Button
          type="button"
          variant="ghost"
          aria-expanded={panel === 'editor'}
          aria-controls="workspace-editor"
          onClick={() => onToggle('editor')}
        >
          <Pencil1Icon aria-hidden />
          {t('editor')}
        </Button>
        {services}
      </nav>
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
