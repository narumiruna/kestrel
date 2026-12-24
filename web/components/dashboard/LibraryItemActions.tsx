'use client';

import { IconButton } from '@radix-ui/themes';
import { useLocale, useTranslations } from 'next-intl';
import { useEffect, useId, useRef, useState } from 'react';
import { useAuth } from '@/components/AuthProvider';
import type { LibraryEntry } from '@/components/dashboard/librarySort';
import { ShareLinkFeedback } from '@/components/dashboard/ShareLinkFeedback';
import type { ShareLinkReadState } from '@/components/dashboard/shareLinkState';
import { useShareLink } from '@/components/dashboard/useShareLink';
import { toAbsolutePublicUrl } from '@/components/dashboard/utils';
import { DotsHorizontalIcon, EyeOpenIcon, Share2Icon, TrashIcon } from '@/components/ui/icons';
import {
  Button,
  ConfirmDialog,
  DialogFrame,
  Menu,
  MenuSurface,
  TextInput,
} from '@/components/ui/radix-ui';
import { formatSpeed } from '@/i18n/format';
import type { ShareLink } from '@/lib/api';

type Action = 'details' | 'share' | 'delete';

type Props = {
  entry: LibraryEntry;
  name: string;
  actionName: string;
  metadata: string;
  disableDelete: boolean;
  onDeleted: () => void;
};

export function LibraryItemActions({
  entry,
  name,
  actionName,
  metadata,
  disableDelete,
  onDeleted,
}: Props) {
  const t = useTranslations('LibraryItemActions');
  const catalog = useTranslations('LibraryCatalog');
  const saved = useTranslations('Remote');
  const auth = useAuth();
  const { kind, item } = entry;
  const itemLabel = kind === 'places' ? 'place' : 'route';
  const [dialog, setDialog] = useState<Action | null>(null);
  const pendingAction = useRef<Action | null>(null);
  const moreButtonRef = useRef<HTMLButtonElement>(null);
  const deleting = useRef(false);
  const {
    createShareLink,
    error,
    readState,
    canMutate,
    isMutating,
    loadShareLink,
    setDisabled,
    setError,
    setIsMutating,
    setShareLink,
    shareLink,
  } = useShareLink(kind, item.id);
  const [notice, setNotice] = useState<'copied' | 'copyFailed' | null>(null);

  useEffect(() => {
    if (dialog !== 'share') return;
    setNotice(null);
    void loadShareLink();
  }, [dialog, loadShareLink]);

  async function copyShareUrl() {
    if (shareLink == null) return;
    try {
      await navigator.clipboard.writeText(toAbsolutePublicUrl(shareLink.publicUrl));
      setNotice('copied');
    } catch {
      setNotice('copyFailed');
    }
  }

  async function deleteItem() {
    if (disableDelete || isMutating || deleting.current) return;
    deleting.current = true;
    setIsMutating(true);
    setError(null);
    try {
      await auth.apiRequest(`/${kind}/${encodeURIComponent(item.id)}`, { method: 'DELETE' });
    } catch (nextError) {
      setError(nextError);
      return;
    } finally {
      deleting.current = false;
      setIsMutating(false);
    }
    setDialog(null);
    onDeleted();
  }

  return (
    <>
      <MenuSurface
        className="library-more-menu-content"
        onCloseAutoFocus={(event) => {
          const action = pendingAction.current;
          if (action == null) return;
          event.preventDefault();
          pendingAction.current = null;
          setError(null);
          setDialog(action);
        }}
        trigger={
          <IconButton
            ref={moreButtonRef}
            aria-label={t('moreActions', { name: actionName })}
            className="library-more-menu-trigger"
            type="button"
            variant="ghost"
          >
            <DotsHorizontalIcon />
          </IconButton>
        }
      >
        <Menu.Item
          className="ui-menu-item"
          onSelect={() => {
            pendingAction.current = 'details';
          }}
        >
          <EyeOpenIcon /> {catalog('details')}
        </Menu.Item>
        <Menu.Item
          className="ui-menu-item"
          disabled={isMutating}
          onSelect={() => {
            pendingAction.current = 'share';
          }}
        >
          <Share2Icon /> {t('share')}
        </Menu.Item>
        <Menu.Separator className="ui-menu-separator" />
        <Menu.Item
          className="ui-menu-item danger"
          disabled={disableDelete || isMutating}
          onSelect={() => {
            pendingAction.current = 'delete';
          }}
        >
          <TrashIcon /> {t('deleteKind', { kind: itemLabel, menu: 'yes' })}
        </Menu.Item>
      </MenuSurface>
      <DialogFrame
        className="place-action-dialog-card library-item-dialog"
        description={
          <>
            {saved(kind === 'places' ? 'savedPlace' : 'saved')} · {metadata}
            {dialog === 'share' && (
              <span className="library-share-help">{t('manageAccess', { kind: itemLabel })}</span>
            )}
          </>
        }
        eyebrow={dialog === 'share' ? t('shareKind', { kind: itemLabel }) : catalog('details')}
        open={dialog === 'share' || dialog === 'details'}
        restoreFocusElement={moreButtonRef.current}
        title={name}
        onOpenChange={(open) => {
          if (open) return;
          if (dialog === 'share') setShareLink(null);
          setDialog(null);
        }}
      >
        {dialog === 'details' && <LibraryDetails entry={entry} />}
        {dialog === 'share' && (
          <ShareDialogContent
            error={error}
            readState={readState}
            canMutate={canMutate}
            isMutating={isMutating}
            onRetry={() => void loadShareLink()}
            itemLabel={itemLabel}
            notice={notice}
            shareLink={shareLink}
            onCopyShareUrl={copyShareUrl}
            onCreateShareLink={() => {
              setNotice(null);
              void createShareLink();
            }}
            onSetShareDisabled={(disabled) => {
              setNotice(null);
              void setDisabled(disabled);
            }}
          />
        )}
      </DialogFrame>
      <ConfirmDialog
        confirmLabel={t('deleteKind', { kind: itemLabel, menu: 'no' })}
        description={
          <>
            {metadata} · {t('thisCannotBeUndoneTheItemAndItsShareLink')}
            {error != null && (
              <span className="library-item-error" role="alert">
                {error}
              </span>
            )}
          </>
        }
        disabled={disableDelete}
        isConfirming={isMutating}
        open={dialog === 'delete'}
        restoreFocusElement={moreButtonRef.current}
        title={t('deleteName', { name })}
        onConfirm={deleteItem}
        onOpenChange={(open) => {
          // AlertDialog.Action also requests a close immediately, before the DELETE resolves.
          if (!open && !deleting.current) setDialog(null);
        }}
      />
    </>
  );
}

function LibraryDetails({ entry }: { entry: LibraryEntry }) {
  const t = useTranslations('LibraryCatalog');
  const workspace = useTranslations('MapWorkspace');
  const locale = useLocale();
  const referenceUrlId = useId();
  const { kind, item } = entry;
  const description = item.description?.trim();
  const link = description && /^https?:\/\/\S+$/i.test(description) ? description : null;
  const updated = Date.parse(item.updatedAt);
  return (
    <div className="library-item-details">
      {kind === 'routes' && (
        <p>
          {t('routeDetails', {
            count: item.currentRevision?.waypoints.length ?? 0,
            speed: formatSpeed(item.defaultSpeedKmh, locale),
          })}
          {item.isPublic && <> · {t('public')}</>}
        </p>
      )}
      {Number.isFinite(updated) && (
        <p className="muted">
          {workspace('updated', { time: new Date(updated).toLocaleString(locale) })}
        </p>
      )}
      {link ? (
        <>
          <a href={link} target="_blank" rel="noopener noreferrer">
            {t('linkToReference')}
          </a>
          <label htmlFor={referenceUrlId}>
            {t('referenceURL')}
            <TextInput id={referenceUrlId} readOnly value={link} />
          </label>
        </>
      ) : description ? (
        <p className="library-item-notes">{description}</p>
      ) : null}
      {kind === 'places' && item.tags.length > 0 && (
        <p>{t('tagsList', { tags: item.tags.join(' · ') })}</p>
      )}
    </div>
  );
}

function ShareDialogContent({
  error,
  readState,
  canMutate,
  isMutating,
  onRetry,
  itemLabel,
  notice,
  onCopyShareUrl,
  onCreateShareLink,
  onSetShareDisabled,
  shareLink,
}: {
  error: string | null;
  readState: ShareLinkReadState;
  canMutate: boolean;
  isMutating: boolean;
  onRetry: () => void;
  itemLabel: string;
  notice: 'copied' | 'copyFailed' | null;
  onCopyShareUrl: () => void;
  onCreateShareLink: () => void;
  onSetShareDisabled: (disabled: boolean) => void;
  shareLink: ShareLink | null;
}) {
  const t = useTranslations('LibraryItemActions');
  const shareUrlId = useId();

  return (
    <>
      <ShareLinkFeedback
        readState={readState}
        error={error}
        createLabel={t('createPublicLink')}
        onRetry={onRetry}
      />
      {readState === 'ready' ? (
        <>
          {notice == null ? null : (
            <div className={notice === 'copied' ? 'success' : 'error'} role="status">
              {t(notice)}
            </div>
          )}
          {shareLink == null ? (
            <div className="stack">
              <p className="muted no-margin">{t('createHelp', { kind: itemLabel })}</p>
              <Button disabled={!canMutate} type="button" onClick={onCreateShareLink}>
                {isMutating ? t('creating') : t('createPublicLink')}
              </Button>
            </div>
          ) : null}
          {shareLink == null ? null : (
            <div className="stack">
              <label htmlFor={shareUrlId}>
                {t('publicURL')}
                <TextInput
                  id={shareUrlId}
                  readOnly
                  value={toAbsolutePublicUrl(shareLink.publicUrl)}
                />
              </label>
              <p className="muted no-margin">
                {t('linkStatus', { status: shareLink.disabledAt == null ? 'active' : 'disabled' })}
              </p>
              <div className="library-share-actions">
                <Button
                  className="action-state-soft"
                  highContrast
                  variant="soft"
                  type="button"
                  onClick={onCopyShareUrl}
                >
                  {t('copyURL')}
                </Button>
                <a href={shareLink.publicUrl} rel="noreferrer" target="_blank">
                  {t('openPublicPage')}
                </a>
                <Button
                  className="action-state-soft"
                  highContrast
                  variant="soft"
                  color={shareLink.disabledAt == null ? 'red' : undefined}
                  disabled={!canMutate}
                  type="button"
                  onClick={() => onSetShareDisabled(shareLink.disabledAt == null)}
                >
                  {isMutating
                    ? t('saving')
                    : shareLink.disabledAt == null
                      ? t('disableLink')
                      : t('reEnableLink')}
                </Button>
              </div>
            </div>
          )}
        </>
      ) : null}
    </>
  );
}
