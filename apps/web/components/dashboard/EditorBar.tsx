'use client';

import { useTranslations } from 'next-intl';
import type { ReactNode } from 'react';
import { createPortal } from 'react-dom';
import { Button } from '@/components/ui/radix-ui';

type Props = {
  workbar: HTMLElement | null;
  kind: 'place' | 'route';
  name: string;
  status: 'idle' | 'warning' | 'progress' | 'success' | 'error';
  statusId: string;
  title: string;
  detail?: string | null;
  formId: string;
  saveLabel: string | null;
  saveDisabled: boolean;
  children: ReactNode;
};

export function EditorBar({
  workbar,
  kind,
  name,
  status,
  statusId,
  title,
  detail,
  formId,
  saveLabel,
  saveDisabled,
  children,
}: Props) {
  const t = useTranslations('LibraryCatalog');
  const mapT = useTranslations('MapWorkspace');
  const displayName = name.trim() || mapT(kind === 'route' ? 'newRoute' : 'newPlace');
  if (workbar == null) return null;

  return createPortal(
    <div className="editor-bar" data-kind={kind}>
      <div className="editor-bar-item">
        <span>{t(kind)}</span>
        <strong title={displayName} dir="auto">
          {displayName}
        </strong>
      </div>
      <div
        className="editor-bar-status"
        id={statusId}
        data-status={status}
        role={status === 'error' ? 'alert' : 'status'}
        aria-atomic="true"
      >
        <strong>{title}</strong>
        {detail ? <span>{detail}</span> : null}
      </div>
      <div className="editor-bar-actions">
        {children}
        {saveLabel == null ? null : (
          <Button className="editor-bar-save" disabled={saveDisabled} form={formId} type="submit">
            {saveLabel}
          </Button>
        )}
      </div>
    </div>,
    workbar,
  );
}
