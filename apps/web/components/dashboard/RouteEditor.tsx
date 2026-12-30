'use client';

import { useLocale, useTranslations } from 'next-intl';
import {
  type Dispatch,
  type FormEvent,
  type ReactNode,
  type SetStateAction,
  useEffect,
  useId,
  useMemo,
  useRef,
  useState,
} from 'react';
import { EditorBar } from '@/components/dashboard/EditorBar';
import { RouteRemoteControlAction } from '@/components/dashboard/RemoteControlPanel';
import { RouteSharePanel } from '@/components/dashboard/RouteSharePanel';
import {
  addRouteWaypoint,
  closeRouteLoop,
  getRouteChangeSummary,
  getRouteValidation,
  insertRouteWaypointAfter,
  isRouteDraftDirty,
  moveRouteWaypoint,
  type RouteDraftState,
  type RouteDraftWaypoint,
  redoRoutePath,
  removeRouteWaypoint,
  resetRouteDraft,
  reverseRoute,
  setRouteDraftField,
  toRouteInput,
  undoRoutePath,
  updateRouteWaypoint,
} from '@/components/dashboard/routeDraftState';
import {
  formatWaypointCoords,
  formatWaypointName,
  getWaypointBadgeClassName,
} from '@/components/dashboard/routeEditorUtils';
import { getRouteSavePresentation } from '@/components/dashboard/routeSavePresentation';
import type { RouteWorkflowMode } from '@/components/dashboard/routeWorkflow';
import { useRemoteDevices } from '@/components/dashboard/useRemoteDevices';
import { formatRouteDistanceFromWaypoints } from '@/components/dashboard/utils';
import {
  type CoordinateDialogState,
  WaypointCoordinateDialog,
} from '@/components/dashboard/WaypointCoordinateDialog';
import {
  canEditRouteOnMap,
  getRouteMapInstruction,
  type RouteMapCapability,
} from '@/components/routeMapCapability';
import {
  DotsHorizontalIcon,
  PlusIcon,
  ResetIcon,
  ResumeIcon,
  Share2Icon,
} from '@/components/ui/icons';
import {
  Button,
  CheckboxField,
  ConfirmDialog,
  DialogFrame,
  Disclosure,
  Menu,
  MenuSurface,
  Tabs,
  TextArea,
  TextInput,
  Toggle,
  ToggleGroup,
} from '@/components/ui/radix-ui';
import { errorMessage } from '@/i18n/errors';
import type { Place, Route, RouteInput, RouteMode, RouteWaypoint } from '@/lib/api';

type Props = {
  assistant?: ReactNode;
  draftState: RouteDraftState;
  hoveredWaypointIndex?: number | null;
  workbar: HTMLElement | null;
  onRevealEditor: () => void;
  onDelete?: () => Promise<void> | void;
  onFocusTargetChange?: (waypoint: RouteWaypoint | null) => void;
  onHoverWaypointIndexChange?: (index: number | null) => void;
  isAddingWaypoint: boolean;
  isSaving: boolean;
  onAddingWaypointChange: (adding: boolean) => void;
  onSelectedWaypointIdChange: (id: string | null) => void;
  onModeChange: (mode: RouteWorkflowMode) => void;
  mode: RouteWorkflowMode;
  onShowEntireRoute: () => void;
  onSave: (input: RouteInput) => Promise<void> | void;
  onSelectedWaypointIndexChange?: (index: number | null) => void;
  places?: Place[];
  route: Route | null;
  routeMapCapability?: RouteMapCapability;
  selectedWaypointIndex?: number | null;
  setDraftState: Dispatch<SetStateAction<RouteDraftState>>;
};

export default function RouteEditor({
  assistant,
  draftState,
  hoveredWaypointIndex = null,
  onRevealEditor,
  workbar,
  onDelete,
  onFocusTargetChange,
  onHoverWaypointIndexChange,
  onSave,
  onModeChange,
  mode,
  onShowEntireRoute,
  isAddingWaypoint,
  isSaving,
  onAddingWaypointChange,
  onSelectedWaypointIdChange,
  onSelectedWaypointIndexChange,
  places = [],
  route,
  routeMapCapability = 'ready',
  selectedWaypointIndex = null,
  setDraftState,
}: Props) {
  const remote = useRemoteDevices();
  const t = useTranslations('routeEditor');
  const ts = useTranslations('routeSave');
  const td = useTranslations('routeDraft');
  const tm = useTranslations('routeMapInstructions');
  const te = useTranslations('Errors');
  const locale = useLocale();
  const revisionLabel =
    route?.currentRevision == null
      ? '—'
      : new Intl.NumberFormat(locale).format(route.currentRevision.revisionNumber);
  const { draft } = draftState;
  const isPointEditing = mode === 'edit';
  const formId = useId();
  const statusId = useId();
  const nameRef = useRef<HTMLInputElement>(null);
  const speedRef = useRef<HTMLInputElement>(null);
  const descriptionRef = useRef<HTMLTextAreaElement>(null);
  const saveInFlightRef = useRef(false);
  const deleteAfterMenuClose = useRef(false);
  const [showInvalid, setShowInvalid] = useState(false);
  const [coordinateDialog, setCoordinateDialog] = useState<CoordinateDialogState | null>(null);
  const [draggedWaypointIndex, setDraggedWaypointIndex] = useState<number | null>(null);
  const [dragOverWaypointIndex, setDragOverWaypointIndex] = useState<number | null>(null);
  const [error, setError] = useState<{ cause: unknown } | null>(null);
  const [isDeleteOpen, setIsDeleteOpen] = useState(false);
  const [deleteError, setDeleteError] = useState<{ cause: unknown } | null>(null);
  const deleteInFlightRef = useRef(false);
  const [isDiscardOpen, setIsDiscardOpen] = useState(false);
  const [isManageOpen, setIsManageOpen] = useState(true);
  const [isMoreDetailsOpen, setIsMoreDetailsOpen] = useState(false);
  const [isShareDialogOpen, setIsShareDialogOpen] = useState(false);
  const [saveNotice, setSaveNotice] = useState<'savedNow' | null>(null);
  const moreTriggerRef = useRef<HTMLButtonElement | null>(null);
  const addTriggerRef = useRef<HTMLButtonElement | null>(null);
  const discardTriggerRef = useRef<HTMLButtonElement | null>(null);
  const coordinateRestoreFocusRef = useRef<HTMLElement | null>(null);
  const shareTriggerRef = useRef<HTMLButtonElement | null>(null);
  const waypointRowRefs = useRef<Array<HTMLLIElement | null>>([]);
  const validation = useMemo(() => {
    // Keep the first failing field and point alongside its localized reason.
    let issue = '';
    let pointIndex = 0;
    const result = getRouteValidation(draft, (key, values) => {
      issue = key;
      pointIndex = (values?.number ?? 1) - 1;
      return td(key, values);
    });
    return { ...result, issue, pointIndex };
  }, [draft, td]);
  const invalidName = validation.issue === 'nameRequired' || validation.issue === 'nameLength';
  const changes = useMemo(() => getRouteChangeSummary(draftState, td), [draftState, td]);
  const isDirty = isRouteDraftDirty(draftState);
  const distanceLabel = useMemo(
    () => formatRouteDistanceFromWaypoints(draft.waypoints, locale),
    [draft.waypoints, locale],
  );
  const canCloseLoop = shouldOfferCloseLoop(draft.mode, draft.waypoints);
  const canUseMap = canEditRouteOnMap(routeMapCapability);
  const mapInstruction = getRouteMapInstruction(routeMapCapability, tm);
  const savePresentation = getRouteSavePresentation(
    {
      changeSummary: changes.join(' · '),
      error: error == null ? null : errorMessage(error.cause, te),
      isDirty,
      isNew: route == null,
      isSaving,
      revisionNumber: route?.currentRevision?.revisionNumber ?? null,
      saveNotice: saveNotice == null ? null : t(saveNotice),
      validationReason: validation.saveDisabledReason,
    },
    ts,
  );
  useEffect(() => {
    if (selectedWaypointIndex != null && selectedWaypointIndex >= draft.waypoints.length) {
      onSelectedWaypointIndexChange?.(null);
    }
  }, [draft.waypoints.length, onSelectedWaypointIndexChange, selectedWaypointIndex]);

  useEffect(() => {
    if (selectedWaypointIndex != null) setIsManageOpen(true);
  }, [selectedWaypointIndex]);

  useEffect(() => {
    if (mode === 'playback' || !isManageOpen || selectedWaypointIndex == null) {
      return;
    }
    const row = waypointRowRefs.current[selectedWaypointIndex];
    const list = row?.closest<HTMLElement>('.index-card-body');
    if (row == null || list == null) return;
    let frame = 0;
    const revealSelection = () => {
      window.cancelAnimationFrame(frame);
      frame = window.requestAnimationFrame(() => {
        if (list.clientHeight === 0 || list.contains(document.activeElement)) return;
        const rowBounds = row.getBoundingClientRect();
        const viewport = list.getBoundingClientRect();
        const bottom = viewport.bottom - 12;
        if (rowBounds.top < viewport.top + 12) {
          list.scrollTop += rowBounds.top - viewport.top - 12;
        } else if (rowBounds.bottom > bottom) {
          list.scrollTop += rowBounds.bottom - bottom;
        }
      });
    };
    const observer = new ResizeObserver(revealSelection);
    observer.observe(list);
    revealSelection();
    return () => {
      observer.disconnect();
      window.cancelAnimationFrame(frame);
    };
  }, [isManageOpen, mode, selectedWaypointIndex]);

  function revealInvalid() {
    setShowInvalid(true);
    onRevealEditor();
    const targetMode = validation.issue === 'speed' ? 'playback' : 'edit';
    if (mode !== targetMode) onModeChange(targetMode);
    if (validation.issue === 'descriptionLength') setIsMoreDetailsOpen(true);
    if (!invalidName && validation.issue !== 'descriptionLength' && targetMode === 'edit') {
      setIsManageOpen(true);
    }
    window.requestAnimationFrame(() => {
      if (invalidName) nameRef.current?.focus();
      else if (validation.issue === 'descriptionLength') descriptionRef.current?.focus();
      else if (validation.issue === 'speed') speedRef.current?.focus();
      else if (validation.issue === 'moreWaypoints') addTriggerRef.current?.focus();
      else waypointRowRefs.current[validation.pointIndex]?.querySelector('button')?.focus();
    });
  }

  function updateState(
    transform: (state: RouteDraftState) => RouteDraftState,
    selectIndex?: number,
  ) {
    const next = transform(draftState);
    setDraftState(next);
    if (selectIndex != null)
      onSelectedWaypointIdChange(next.draft.waypoints[selectIndex]?.draftId ?? null);
    setError(null);
    setSaveNotice(null);
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saveInFlightRef.current || isSaving) return;
    setError(null);
    setSaveNotice(null);
    if (!validation.isValid) {
      revealInvalid();
      return;
    }
    if (!isDirty) return;

    setShowInvalid(false);
    saveInFlightRef.current = true;
    try {
      await onSave(toRouteInput(draft));
      setSaveNotice('savedNow');
    } catch (nextError) {
      setError({ cause: nextError });
    } finally {
      saveInFlightRef.current = false;
    }
  }

  function selectWaypoint(waypoint: RouteDraftWaypoint, index: number) {
    onSelectedWaypointIndexChange?.(index);
    if (canUseMap) onFocusTargetChange?.(waypoint);
  }

  function moveWaypoint(fromIndex: number, toIndex: number) {
    updateState((state) => moveRouteWaypoint(state, fromIndex, toIndex));
  }

  function removeWaypoint(waypoint: RouteDraftWaypoint) {
    updateState((state) => removeRouteWaypoint(state, waypoint.draftId));
  }

  function insertAfter(_waypoint: RouteDraftWaypoint, index: number) {
    updateState((state) => insertRouteWaypointAfter(state, index), index + 1);
  }

  return (
    <form
      id={formId}
      className="panel route-editor route-editor-redesign"
      noValidate
      onSubmit={submit}
    >
      <div className="route-editor-content">
        <section className="route-identity-section" aria-labelledby="route-identity-heading">
          <div className="route-editor-title-row">
            <label className="route-title-field" htmlFor="route-name">
              <span id="route-identity-heading">{t('routeName')}</span>
              <TextInput
                id="route-name"
                data-draft-name=""
                ref={nameRef}
                aria-invalid={(showInvalid && invalidName) || undefined}
                aria-describedby={showInvalid && invalidName ? statusId : undefined}
                readOnly={mode !== 'edit'}
                maxLength={128}
                required
                value={draft.name}
                onChange={(event) =>
                  updateState((state) => setRouteDraftField(state, 'name', event.target.value))
                }
              />
            </label>
            <MenuSurface
              onCloseAutoFocus={(event) => {
                if (deleteAfterMenuClose.current) {
                  event.preventDefault();
                  deleteAfterMenuClose.current = false;
                  setIsDeleteOpen(true);
                }
              }}
              trigger={
                <Button
                  ref={moreTriggerRef}
                  aria-label={t('moreActions')}
                  className="secondary route-more-trigger"
                  type="button"
                >
                  <DotsHorizontalIcon />
                </Button>
              }
            >
              <Menu.Item
                className="ui-menu-item"
                disabled={!canUseMap || draft.waypoints.length === 0}
                onSelect={onShowEntireRoute}
              >
                {t('showEntire')}
              </Menu.Item>
              {isPointEditing ? (
                <Menu.Item
                  className="ui-menu-item"
                  disabled={isSaving || draft.waypoints.length < 2}
                  onSelect={() => updateState(reverseRoute)}
                >
                  {t('reverse')}
                </Menu.Item>
              ) : null}
              {onDelete == null ? null : (
                <>
                  <Menu.Separator className="ui-menu-separator" />
                  <Menu.Item
                    className="ui-menu-item danger"
                    disabled={isSaving || isDirty}
                    onSelect={() => {
                      deleteAfterMenuClose.current = true;
                    }}
                  >
                    {t('deleteAction')}
                  </Menu.Item>
                </>
              )}
            </MenuSurface>
          </div>
          <section className="route-status-line" aria-label={t('draftSummary')}>
            <strong>{t('waypointCount', { count: draft.waypoints.length })}</strong>
            <span>{distanceLabel}</span>
          </section>
        </section>

        <Tabs.Root value={mode} onValueChange={(value) => onModeChange(value as RouteWorkflowMode)}>
          <Tabs.List aria-label={t('workflow')} className="route-settings-tabs">
            <Tabs.Trigger value="view">{t('view')}</Tabs.Trigger>
            <Tabs.Trigger value="edit">{t('edit')}</Tabs.Trigger>
            <Tabs.Trigger value="playback">{t('playback')}</Tabs.Trigger>
          </Tabs.List>
          <div hidden={!isPointEditing}>{assistant}</div>
          {(['view', 'edit'] as const).map((panelMode) => (
            <Tabs.Content key={panelMode} value={panelMode}>
              <section className="route-path-section" aria-labelledby="route-path-heading">
                <h3 id="route-path-heading" className="sr-only">
                  {t('path')}
                </h3>
                {!canUseMap ? (
                  <p className="muted no-margin">{mapInstruction}</p>
                ) : isPointEditing && !isAddingWaypoint && draft.waypoints.length === 0 ? (
                  <p className="muted no-margin">{t('firstMapHelp')}</p>
                ) : null}

                {isPointEditing && canCloseLoop ? (
                  <div className="close-loop-callout">
                    <span>{t('loopHelp')}</span>
                    <Button
                      className="secondary"
                      type="button"
                      onClick={() => updateState(closeRouteLoop)}
                    >
                      {t('closeLoop')}
                    </Button>
                  </div>
                ) : null}

                <Disclosure
                  className="route-editor-collapsible route-manage-disclosure"
                  open={isManageOpen}
                  summary={<span>{t('waypointsHeading', { count: draft.waypoints.length })}</span>}
                  onOpenChange={setIsManageOpen}
                >
                  <div className="route-editor-collapsible-content">
                    <WaypointList
                      isEditing={isPointEditing}
                      draggedWaypointIndex={draggedWaypointIndex}
                      dragOverWaypointIndex={dragOverWaypointIndex}
                      hoveredWaypointIndex={hoveredWaypointIndex}
                      places={places}
                      selectedWaypointIndex={selectedWaypointIndex}
                      setDraggedWaypointIndex={setDraggedWaypointIndex}
                      setDragOverWaypointIndex={setDragOverWaypointIndex}
                      waypointRowRefs={waypointRowRefs}
                      waypoints={draft.waypoints}
                      onEdit={(waypoint, index) => {
                        coordinateRestoreFocusRef.current =
                          waypointRowRefs.current[index]?.querySelector('.waypoint-menu-trigger') ??
                          null;
                        setCoordinateDialog({ index, kind: 'edit', waypoint });
                      }}
                      onHover={onHoverWaypointIndexChange}
                      onInsert={insertAfter}
                      onMove={moveWaypoint}
                      onRemove={removeWaypoint}
                      onSelect={selectWaypoint}
                    />
                  </div>
                </Disclosure>
              </section>
            </Tabs.Content>
          ))}
          <Tabs.Content value="playback">
            <section className="route-playback-section" aria-labelledby="route-playback-heading">
              <div>
                <h3 id="route-playback-heading" className="sr-only">
                  {t('playback')}
                </h3>
                <p className="muted no-margin">{t('playbackHelp')}</p>
              </div>
              <label htmlFor="route-speed">
                {t('speed')}
                <TextInput
                  id="route-speed"
                  ref={speedRef}
                  aria-invalid={(showInvalid && validation.issue === 'speed') || undefined}
                  aria-describedby={
                    showInvalid && validation.issue === 'speed' ? statusId : undefined
                  }
                  inputMode="decimal"
                  required
                  value={draft.defaultSpeedKmh}
                  onChange={(event) =>
                    updateState((state) =>
                      setRouteDraftField(state, 'defaultSpeedKmh', event.target.value),
                    )
                  }
                />
              </label>
              <div className="route-mode-choice">
                <span>{t('mode')}</span>
                <ToggleGroup
                  aria-label={t('mode')}
                  type="single"
                  value={draft.mode}
                  onValueChange={(mode) => {
                    if (mode !== '') {
                      updateState((state) => setRouteDraftField(state, 'mode', mode as RouteMode));
                    }
                  }}
                >
                  <Toggle value="ONCE">{t('once')}</Toggle>
                  <Toggle value="LOOP">{t('loop')}</Toggle>
                  <Toggle value="PING_PONG">{t('pingPong')}</Toggle>
                </ToggleGroup>
              </div>
              <p className="muted no-margin">
                {draft.mode === 'ONCE'
                  ? t('onceHelp')
                  : draft.mode === 'LOOP'
                    ? t('loopModeHelp')
                    : t('pingPongHelp')}
              </p>
            </section>
          </Tabs.Content>
        </Tabs.Root>

        {isPointEditing ? (
          <Disclosure
            className="route-editor-collapsible route-more-details-disclosure"
            open={isMoreDetailsOpen}
            summary={t('details')}
            onOpenChange={setIsMoreDetailsOpen}
          >
            <div className="route-editor-collapsible-content">
              <label htmlFor="route-description">
                {t('description')}
                <TextArea
                  id="route-description"
                  ref={descriptionRef}
                  aria-invalid={
                    (showInvalid && validation.issue === 'descriptionLength') || undefined
                  }
                  aria-describedby={
                    showInvalid && validation.issue === 'descriptionLength' ? statusId : undefined
                  }
                  maxLength={1024}
                  value={draft.description}
                  onChange={(event) =>
                    updateState((state) =>
                      setRouteDraftField(state, 'description', event.target.value),
                    )
                  }
                />
              </label>
              <CheckboxField
                checked={draft.isPublic}
                onCheckedChange={(isPublic) =>
                  updateState((state) => setRouteDraftField(state, 'isPublic', isPublic))
                }
              >
                {t('markPublic')}
              </CheckboxField>
              <p className="muted no-margin">{t('publicHelp')}</p>
            </div>
          </Disclosure>
        ) : null}

        <section className="route-save-use-section" aria-labelledby="route-save-use-heading">
          <h3 className="sr-only" id="route-save-use-heading">
            {mode === 'playback' ? t('saveUse') : t('saveShare')}
          </h3>
          {route == null ? (
            <p className="route-use-note no-margin">{t('saveFirst')}</p>
          ) : (
            <div className="route-use-panel">
              {mode === 'playback' || isDirty ? (
                <p className="route-use-note no-margin">
                  {isDirty
                    ? t('draftRevision', { revision: revisionLabel })
                    : t('savedRevision', { revision: revisionLabel })}
                </p>
              ) : null}
              <div className="route-use-actions">
                {mode === 'playback' ? (
                  <RouteRemoteControlAction
                    remote={remote}
                    isDirty={isDirty}
                    mode={draft.mode}
                    route={route}
                    speedKmh={Number(draft.defaultSpeedKmh)}
                    waypoints={draft.waypoints}
                  />
                ) : null}
                <Button
                  ref={shareTriggerRef}
                  aria-haspopup="dialog"
                  className="secondary route-share-action"
                  type="button"
                  onClick={() => setIsShareDialogOpen(true)}
                >
                  <Share2Icon /> {t('shareRevision')}
                </Button>
              </div>
            </div>
          )}
        </section>
      </div>

      <EditorBar
        workbar={workbar}
        kind="route"
        name={draft.name || route?.name || ''}
        formId={formId}
        statusId={statusId}
        status={showInvalid && !validation.isValid ? 'error' : savePresentation.status}
        title={savePresentation.title}
        detail={savePresentation.detail}
        saveLabel={
          isPointEditing || savePresentation.showSaveButton
            ? isSaving
              ? t('saving')
              : t('saveRoute')
            : null
        }
        saveDisabled={isSaving || (!isDirty && route != null)}
      >
        {isPointEditing ? (
          <>
            <fieldset>
              <legend className="sr-only">{t('addWaypoint')}</legend>
              <Button
                className="secondary"
                type="button"
                aria-pressed={isAddingWaypoint}
                disabled={!canUseMap}
                title={
                  !canUseMap
                    ? mapInstruction
                    : isAddingWaypoint
                      ? t('cancelAdding')
                      : t('addingHelp')
                }
                onClick={() => onAddingWaypointChange(!isAddingWaypoint)}
              >
                <PlusIcon /> {t('addOnMap')}
              </Button>
              <Button
                ref={addTriggerRef}
                className="secondary"
                type="button"
                aria-haspopup="dialog"
                onClick={() => {
                  coordinateRestoreFocusRef.current = addTriggerRef.current;
                  setCoordinateDialog({ kind: 'add', index: draft.waypoints.length });
                }}
              >
                {t('enterCoordinates')}
              </Button>
            </fieldset>
            <fieldset>
              <legend className="sr-only">{t('history')}</legend>
              <Button
                aria-label={t('undoLabel')}
                className="secondary"
                disabled={draftState.pastPaths.length === 0}
                type="button"
                onClick={() => updateState(undoRoutePath)}
              >
                <ResetIcon /> {t('undo')}
              </Button>
              <Button
                aria-label={t('redoLabel')}
                className="secondary"
                disabled={draftState.futurePaths.length === 0}
                type="button"
                onClick={() => updateState(redoRoutePath)}
              >
                <ResumeIcon /> {t('redo')}
              </Button>
            </fieldset>
          </>
        ) : null}
        {savePresentation.showDiscard ? (
          <Button
            ref={discardTriggerRef}
            className="secondary"
            disabled={isSaving}
            type="button"
            onClick={() => setIsDiscardOpen(true)}
          >
            {t('discard')}
          </Button>
        ) : null}
      </EditorBar>

      <DialogFrame
        className="place-action-dialog-card"
        description={
          route == null
            ? t('saveBeforeLink')
            : isDirty
              ? t('shareDirtyHelp', { revision: revisionLabel })
              : t('shareHelp', { revision: revisionLabel })
        }
        eyebrow={t('shareSaved')}
        open={isShareDialogOpen}
        restoreFocusElement={shareTriggerRef.current}
        title={route?.name ?? t('shareRoute')}
        onOpenChange={setIsShareDialogOpen}
      >
        <RouteSharePanel route={route} />
      </DialogFrame>

      <WaypointCoordinateDialog
        state={coordinateDialog}
        restoreFocusElement={coordinateRestoreFocusRef.current}
        onOpenChange={(open) => {
          if (!open) {
            setCoordinateDialog(null);
          }
        }}
        onSave={(nextWaypoint) => {
          if (coordinateDialog?.kind === 'edit') {
            updateState((state) =>
              updateRouteWaypoint(state, coordinateDialog.waypoint.draftId, nextWaypoint),
            );
            onSelectedWaypointIdChange(coordinateDialog.waypoint.draftId);
          } else {
            updateState((state) => addRouteWaypoint(state, nextWaypoint), draft.waypoints.length);
          }
          if (canUseMap) onFocusTargetChange?.(nextWaypoint);
          setCoordinateDialog(null);
        }}
      />

      <ConfirmDialog
        confirmLabel={t('discardChanges')}
        description={t('discardHelp')}
        open={isDiscardOpen}
        restoreFocusElement={discardTriggerRef.current}
        title={t('discardTitle')}
        onConfirm={() => {
          setDraftState(resetRouteDraft);
          onSelectedWaypointIndexChange?.(null);
          onFocusTargetChange?.(null);
          onAddingWaypointChange(false);
          setError(null);
          setSaveNotice(null);
          setShowInvalid(false);
          setIsDiscardOpen(false);
        }}
        onOpenChange={setIsDiscardOpen}
      />

      <ConfirmDialog
        confirmLabel={t('deleteRoute')}
        description={
          <>
            {t('deleteHelp')}
            {deleteError == null ? null : (
              <span className="error" role="alert">
                {errorMessage(deleteError.cause, te)}
              </span>
            )}
          </>
        }
        open={isDeleteOpen}
        restoreFocusElement={moreTriggerRef.current}
        title={t('deleteTitle', { name: route?.name ?? draft.name })}
        onConfirm={async () => {
          deleteInFlightRef.current = true;
          setDeleteError(null);
          try {
            await onDelete?.();
            setIsDeleteOpen(false);
          } catch (nextError) {
            setDeleteError({ cause: nextError });
          } finally {
            deleteInFlightRef.current = false;
          }
        }}
        onOpenChange={(open) => {
          if (!deleteInFlightRef.current) setIsDeleteOpen(open);
        }}
      />
    </form>
  );
}

function WaypointList({
  isEditing,
  draggedWaypointIndex,
  dragOverWaypointIndex,
  hoveredWaypointIndex,
  onEdit,
  onHover,
  onInsert,
  onMove,
  onRemove,
  onSelect,
  places,
  selectedWaypointIndex,
  setDraggedWaypointIndex,
  setDragOverWaypointIndex,
  waypointRowRefs,
  waypoints,
}: {
  isEditing: boolean;
  draggedWaypointIndex: number | null;
  dragOverWaypointIndex: number | null;
  hoveredWaypointIndex: number | null;
  onEdit: (waypoint: RouteDraftWaypoint, index: number) => void;
  onHover?: (index: number | null) => void;
  onInsert: (waypoint: RouteDraftWaypoint, index: number) => void;
  onMove: (fromIndex: number, toIndex: number) => void;
  onRemove: (waypoint: RouteDraftWaypoint, index: number) => void;
  onSelect: (waypoint: RouteDraftWaypoint, index: number) => void;
  places: Place[];
  selectedWaypointIndex: number | null;
  setDraggedWaypointIndex: (index: number | null) => void;
  setDragOverWaypointIndex: (index: number | null) => void;
  waypointRowRefs: React.MutableRefObject<Array<HTMLLIElement | null>>;
  waypoints: RouteDraftWaypoint[];
}) {
  const t = useTranslations('routeEditor');
  const locale = useLocale();
  const editAfterMenuClose = useRef<string | null>(null);
  if (waypoints.length === 0) {
    return <p className="muted no-margin">{t('noWaypoints')}</p>;
  }

  return (
    <ul className="waypoint-list" aria-label={t('waypointsLabel')}>
      {waypoints.map((waypoint, index) => {
        const name = formatWaypointName(waypoint, places, t('waypoint', { number: index + 1 }));
        const className = [
          'waypoint-row',
          selectedWaypointIndex === index ? 'selected' : '',
          hoveredWaypointIndex === index ? 'hovered' : '',
          draggedWaypointIndex === index ? 'is-dragging' : '',
          dragOverWaypointIndex === index && draggedWaypointIndex !== index ? 'is-drop-target' : '',
        ]
          .filter(Boolean)
          .join(' ');

        return (
          <li
            aria-current={selectedWaypointIndex === index ? 'true' : undefined}
            className={className}
            draggable={isEditing}
            key={waypoint.draftId}
            ref={(element) => {
              waypointRowRefs.current[index] = element;
            }}
            onDragEnd={() => {
              setDraggedWaypointIndex(null);
              setDragOverWaypointIndex(null);
            }}
            onDragEnter={() => {
              if (isEditing && draggedWaypointIndex != null) setDragOverWaypointIndex(index);
            }}
            onDragOver={(event) => {
              if (isEditing && draggedWaypointIndex != null) event.preventDefault();
            }}
            onDragStart={(event) => {
              if (!isEditing) {
                event.preventDefault();
                return;
              }
              setDraggedWaypointIndex(index);
              event.dataTransfer.effectAllowed = 'move';
              event.dataTransfer.setData('text/plain', String(index));
            }}
            onDrop={(event) => {
              if (!isEditing || draggedWaypointIndex == null) return;
              event.preventDefault();
              onMove(draggedWaypointIndex, index);
              setDraggedWaypointIndex(null);
              setDragOverWaypointIndex(null);
            }}
            onFocusCapture={() => onHover?.(index)}
            onMouseEnter={() => onHover?.(index)}
            onMouseLeave={() => onHover?.(null)}
          >
            <Button
              className="waypoint-focus"
              type="button"
              onClick={() => onSelect(waypoint, index)}
            >
              <span className={getWaypointBadgeClassName(index, waypoints.length)}>
                {new Intl.NumberFormat(locale).format(index + 1)}
              </span>
              <span className="waypoint-main">
                <span className="waypoint-name">{name}</span>
                <span className="waypoint-coordinates mono">{formatWaypointCoords(waypoint)}</span>
              </span>
            </Button>
            {isEditing ? (
              <MenuSurface
                className="waypoint-menu-content"
                onCloseAutoFocus={(event) => {
                  if (editAfterMenuClose.current === waypoint.draftId) {
                    event.preventDefault();
                    editAfterMenuClose.current = null;
                    onEdit(waypoint, index);
                  }
                }}
                trigger={
                  <Button
                    aria-label={t('moreOptions', { name })}
                    className="waypoint-menu-trigger"
                    type="button"
                  >
                    <DotsHorizontalIcon />
                  </Button>
                }
              >
                <Menu.Item
                  className="ui-menu-item"
                  disabled={index === 0}
                  onClick={() => onMove(index, index - 1)}
                >
                  {t('moveUp')}
                </Menu.Item>
                <Menu.Item
                  className="ui-menu-item"
                  disabled={index === waypoints.length - 1}
                  onClick={() => onMove(index, index + 1)}
                >
                  {t('moveDown')}
                </Menu.Item>
                <Menu.Item className="ui-menu-item" onClick={() => onInsert(waypoint, index)}>
                  {t('duplicateAfter')}
                </Menu.Item>
                <Menu.Item
                  className="ui-menu-item"
                  onSelect={() => {
                    editAfterMenuClose.current = waypoint.draftId;
                  }}
                >
                  {t('editCoordinates')}
                </Menu.Item>
                <Menu.Separator className="ui-menu-separator" />
                <Menu.Item
                  className="ui-menu-item danger"
                  onClick={() => onRemove(waypoint, index)}
                >
                  {t('remove')}
                </Menu.Item>
              </MenuSurface>
            ) : null}
          </li>
        );
      })}
    </ul>
  );
}

function shouldOfferCloseLoop(mode: RouteMode, waypoints: RouteDraftWaypoint[]): boolean {
  if (mode !== 'LOOP' || waypoints.length < 2) {
    return false;
  }
  const first = waypoints[0];
  const last = waypoints.at(-1);
  return last != null && (first.latitude !== last.latitude || first.longitude !== last.longitude);
}
