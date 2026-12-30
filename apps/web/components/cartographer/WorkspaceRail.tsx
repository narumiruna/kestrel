'use client';

import Link from 'next/link';
import { useTranslations } from 'next-intl';
import { useRef } from 'react';
import { BrandMark } from '@/components/BrandMark';
import { LayersIcon, Pencil1Icon, PlusIcon, ReloadIcon } from '@/components/ui/icons';
import { Button, Menu, MenuSurface } from '@/components/ui/radix-ui';
import { type MapKind, type PanelTool, type WorkspaceLocation, workspaceHref } from './workspace';

type WorkspaceRailProps = {
  username: string;
  isRefreshing: boolean;
  statusError?: string | null;
  statusLabel?: string | null;
  onRefresh: () => void;
  onNew: (kind: MapKind) => void;
  accountHref: string;
} & (
  | { panel: 'account'; workspace: WorkspaceLocation }
  | {
      panel: PanelTool | 'closed';
      onToggle: (tool: PanelTool) => void;
      onNavigateAccount: (href: string) => void;
    }
);

export function WorkspaceRail(props: WorkspaceRailProps) {
  const { panel, username, isRefreshing, statusError, statusLabel, onRefresh, onNew, accountHref } =
    props;
  const t = useTranslations('Stage');
  const tm = useTranslations('MapWorkspace');
  const tabs = useTranslations('WorkspaceTabs');
  const header = useTranslations('WorkspaceHeader');
  const account = useTranslations('Account');
  const inSettings = panel === 'account';
  const creating = useRef(false);
  const refreshLabel =
    statusLabel == null
      ? header('refreshWorkspace')
      : header('refreshStatus', { status: statusLabel });

  function create(kind: MapKind) {
    creating.current = true;
    onNew(kind);
  }

  return (
    <nav className="workspace-rail" aria-label={t('mapWorkspacePanels')}>
      <BrandMark titleAs={inSettings ? 'strong' : 'h1'} subtitle={t('mapWorkspacePanels')} />
      <MenuSurface
        align="start"
        side="right"
        onCloseAutoFocus={(event) => {
          if (creating.current) event.preventDefault();
          creating.current = false;
        }}
        trigger={
          <Button type="button" className="rail-new">
            <PlusIcon />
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
      {(['library', 'editor'] as const).map((tool) => {
        const content =
          tool === 'library' ? (
            <>
              <LayersIcon />
              {tabs('library')}
            </>
          ) : (
            <>
              <Pencil1Icon />
              {t('editor')}
            </>
          );
        return props.panel === 'account' ? (
          <Link
            key={tool}
            className="rail-panel"
            href={workspaceHref('map', { ...props.workspace, panel: tool })}
          >
            {content}
          </Link>
        ) : (
          <Button
            key={tool}
            type="button"
            variant="ghost"
            aria-expanded={panel === tool}
            aria-controls={`workspace-${tool}`}
            onClick={() => props.onToggle(tool)}
          >
            {content}
          </Button>
        );
      })}
      <div className="workspace-rail-actions">
        {statusError ? (
          <span className="workspace-sync-status is-error" role="alert">
            {statusError}
          </span>
        ) : null}
        <Button
          aria-busy={isRefreshing}
          aria-label={refreshLabel}
          className="secondary workspace-refresh-button"
          disabled={isRefreshing}
          title={statusError ?? refreshLabel}
          type="button"
          onClick={onRefresh}
        >
          <ReloadIcon />
          <span>{!statusError && statusLabel ? statusLabel : header('refresh')}</span>
        </Button>
        <Link
          className="rail-account"
          aria-current={inSettings ? 'page' : undefined}
          title={inSettings ? account('back') : account('title')}
          href={accountHref}
          onNavigate={(event) => {
            if (props.panel === 'account') return;
            event.preventDefault();
            props.onNavigateAccount(accountHref);
          }}
        >
          <span aria-hidden className="kc-avatar">
            {username.slice(0, 1).toUpperCase()}
          </span>
          {header('account')}
        </Link>
      </div>
    </nav>
  );
}
