'use client';

import dynamic from 'next/dynamic';
import { useRouter } from 'next/navigation';
import { useLocale, useTranslations } from 'next-intl';
import { useCallback, useEffect, useMemo, useReducer, useRef, useState } from 'react';
import { IndexCard } from '@/components/cartographer/IndexCard';
import { KeyboardCheatsheet } from '@/components/cartographer/KeyboardCheatsheet';
import { Stage } from '@/components/cartographer/Stage';
import { useKeyboardShortcuts } from '@/components/cartographer/useKeyboardShortcuts';
import { useWorkspacePanels } from '@/components/cartographer/useWorkspacePanels';
import { WorkspaceRail } from '@/components/cartographer/WorkspaceRail';
import {
  type MapKind,
  readWorkspaceRequest,
  workspaceHref,
} from '@/components/cartographer/workspace';
import { useDraftHistoryGuard } from '@/components/DraftHistoryProvider';
import LibraryCatalog from '@/components/dashboard/LibraryCatalog';
import PlaceEditor from '@/components/dashboard/PlaceEditor';
import { RouteAssistant } from '@/components/dashboard/RouteAssistant';
import RouteEditor from '@/components/dashboard/RouteEditor';
import {
  addRouteWaypoint,
  createRouteDraftState,
  getSelectedWaypointIndex,
  isRouteDraftDirty,
  type RouteDraftState,
  rebaseRouteDraftAfterSave,
  refreshRouteDraftFromRoute,
  replaceRoutePath,
  resetRouteDraft,
} from '@/components/dashboard/routeDraftState';
import { routeWorkflowReducer } from '@/components/dashboard/routeWorkflow';
import { useDashboardLibraryData } from '@/components/dashboard/useDashboardLibraryData';

import { DEFAULT_MAP_CENTER } from '@/components/mapStyle';
import {
  getRouteViewportControlState,
  type RouteMapCapability,
} from '@/components/routeMapCapability';
import { ConfirmDialog } from '@/components/ui/radix-ui';
import { formatRelativeUpdated } from '@/i18n/format';
import type { Place, PlaceInput, Route, RouteInput, RouteWaypoint } from '@/lib/api';
import type { AssistantProposal, AssistantSnapshot } from '@/lib/route-assistant';

const CartographerPlaceMap = dynamic(
  () => import('@/components/cartographer/CartographerPlaceMap'),
  { ssr: false },
);
const RouteMapEditor = dynamic(() => import('@/components/RouteMapEditor'), { ssr: false });
const ZoomStack = dynamic(
  () => import('@/components/cartographer/ZoomStack').then((module) => module.ZoomStack),
  { ssr: false },
);

import { createDraftActionGuard } from './navigationGuard';

type ViewportControls = {
  fit: () => void;
  zoomIn: () => void;
  zoomOut: () => void;
};

type Coordinates = { latitude: number; longitude: number };

export default function DashboardMapPage() {
  const t = useTranslations('MapWorkspace');
  const placeT = useTranslations('PlaceEditor');
  const [draftActionGuard] = useState(createDraftActionGuard);
  const panels = useWorkspacePanels();
  const { panel, searchRef, openLibrary, openEditor } = panels;
  const [workbar, setWorkbar] = useState<HTMLDivElement | null>(null);
  const [isPlaceSaving, setIsPlaceSaving] = useState(false);
  const libraryData = useDashboardLibraryData();
  const {
    auth,
    error,
    isLoading,
    lastLoadedAt,
    places,
    placesError,
    refresh,
    routes,
    routesError,
    removeItem,
    upsertPlace,
    setSelectedPlaceId,
    setSelectedRouteId,
    upsertRoute,
  } = libraryData;
  const router = useRouter();

  const pendingDraftRestoreFocusRef = useRef<HTMLElement | null>(null);
  const [pendingRequest, setPendingRequest] = useState<ReturnType<
    typeof readWorkspaceRequest
  > | null>(null);
  // Do not expose the loader's first item while a specific selection is pending.
  const selectedPlaceId =
    pendingRequest?.kind === 'places'
      ? (pendingRequest.selected ?? libraryData.selectedPlaceId)
      : libraryData.selectedPlaceId;
  const selectedRouteId =
    pendingRequest?.kind === 'routes'
      ? (pendingRequest.selected ?? libraryData.selectedRouteId)
      : libraryData.selectedRouteId;
  const initialCreationKindRef = useRef<MapKind | null>(null);
  const routeDraftRouteIdRef = useRef<string | null>(null);
  const placeDraftPlaceIdRef = useRef<string | null>(null);
  const routeSaveInFlightRef = useRef(false);
  const [isRouteSaving, setIsRouteSaving] = useState(false);
  const [activeKind, setActiveKind] = useState<MapKind>('routes');

  const [viewportControls, setViewportControls] = useState<ViewportControls | null>(null);

  const [isHelpOpen, setIsHelpOpen] = useState(false);
  const [routeDraftState, setRouteDraftState] = useState<RouteDraftState>(() =>
    createRouteDraftState(null),
  );
  const [selectedWaypointId, setSelectedWaypointId] = useState<string | null>(null);
  const [{ mode: routeMode, isAdding: isAddingWaypoint }, dispatchWorkflow] = useReducer(
    routeWorkflowReducer,
    { mode: 'view', isAdding: false },
  );
  const isPointEditing = routeMode === 'edit';
  const [hoveredWaypointIndex, setHoveredWaypointIndex] = useState<number | null>(null);
  const [focusTarget, setFocusTarget] = useState<RouteWaypoint | null>(null);
  const [fitRequest, setFitRequest] = useState(0);
  const [isNewRoute, setIsNewRoute] = useState(false);
  const [routeMapCapability, setRouteMapCapability] = useState<RouteMapCapability>('loading');
  const [assistantCandidate, setAssistantCandidate] = useState<AssistantProposal | null>(null);
  const [captureMap, setCaptureMap] = useState<
    ((signal: AbortSignal) => Promise<Omit<AssistantSnapshot, 'binding'>>) | null
  >(null);
  const [captureViewGeneration, setCaptureViewGeneration] = useState(0);
  const [newAssistantRouteId, setNewAssistantRouteId] = useState(
    () => `new:${crypto.randomUUID()}`,
  );
  const captureReady = useCallback(
    (capture: typeof captureMap) => setCaptureMap(() => capture),
    [],
  );
  const captureViewChanged = useCallback(() => setCaptureViewGeneration((value) => value + 1), []);
  const [draftPlaceCoords, setDraftPlaceCoords] = useState<Coordinates | null>(null);
  const [isPlaceDirty, setIsPlaceDirty] = useState(false);
  const placeDraftIsDirtyRef = useRef(isPlaceDirty);
  placeDraftIsDirtyRef.current = isPlaceDirty;
  const [isNewPlace, setIsNewPlace] = useState(false);
  const [placeDraftNonce, setPlaceDraftNonce] = useState(0);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const confirmOnClose = useRef(false);

  const selectedPlace = useMemo(
    () => places.find((place) => place.id === selectedPlaceId) ?? null,
    [places, selectedPlaceId],
  );
  const selectedRoute = useMemo(
    () => routes.find((route) => route.id === selectedRouteId) ?? null,
    [routes, selectedRouteId],
  );
  const activePlaceCoords =
    draftPlaceCoords ??
    (selectedPlace == null
      ? DEFAULT_MAP_CENTER
      : { latitude: selectedPlace.latitude, longitude: selectedPlace.longitude });

  const lastUpdatedLabel = useRelativeUpdatedLabel(lastLoadedAt);
  const isRouteDirty = isRouteDraftDirty(routeDraftState);
  const draftWaypoints = routeDraftState.draft.waypoints;
  const routeViewportControls = getRouteViewportControlState(
    routeMapCapability,
    draftWaypoints.length,
  );
  const selectedWaypointIndex = getSelectedWaypointIndex(draftWaypoints, selectedWaypointId);
  function setSelectedWaypointIndex(index: number | null) {
    setSelectedWaypointId(index == null ? null : (draftWaypoints[index]?.draftId ?? null));
  }

  useEffect(() => {
    void selectedRouteId;
    dispatchWorkflow({ type: 'cancel-add' });
  }, [selectedRouteId]);
  const hasDirtyDraft = isRouteDirty || isPlaceDirty;
  const isSaving = isRouteSaving || isPlaceSaving;
  const selectedId =
    activeKind === 'routes'
      ? isNewRoute
        ? null
        : selectedRouteId
      : isNewPlace
        ? null
        : selectedPlaceId;
  const resetDraftState = useCallback(() => {
    dispatchWorkflow({ type: 'cancel-add' });
    dispatchWorkflow({ type: 'mode', mode: 'view' });
    setSelectedWaypointId(null);
    setHoveredWaypointIndex(null);
    setFocusTarget(null);
    setRouteDraftState(resetRouteDraft);
    setDraftPlaceCoords(null);
    setPlaceDraftNonce((nonce) => nonce + 1);
    setIsPlaceDirty(false);
    setIsNewRoute(false);
    setIsNewPlace(false);
  }, []);
  useDraftHistoryGuard(hasDirtyDraft || isSaving, (proceed) => requestDraftAction(proceed));

  useEffect(() => {
    function readRequest() {
      const request = readWorkspaceRequest(window.location.search);
      setPendingRequest(request);
      setActiveKind(request.kind);
      if (request.library) panels.setFilter(request.library);
    }
    function syncHistorySelection() {
      if (window.location.pathname !== '/dashboard/map') return;
      resetDraftState();
      readRequest();
    }
    readRequest();
    window.addEventListener('popstate', syncHistorySelection);
    return () => window.removeEventListener('popstate', syncHistorySelection);
  }, [resetDraftState, panels.setFilter]);

  useEffect(() => {
    if (isLoading || !pendingRequest) return;
    const {
      kind: requestedKind,
      selected: requestedId,
      create: isNew,
      panel: requestedPanel,
      closedTool,
    } = pendingRequest;
    const isPlace = requestedKind === 'places';
    if (requestedId && (isPlace ? placesError : routesError)) return;

    setPendingRequest(null);
    if (requestedId) {
      const found = (isPlace ? places : routes).some((item) => item.id === requestedId);
      const select = isPlace ? setSelectedPlaceId : setSelectedRouteId;
      select(found ? requestedId : null);
      if (!found) {
        openLibrary();
        return;
      }
    }
    if (isNew) openEditor(true);
    else if (requestedPanel === 'editor') openEditor();
    else if (requestedPanel === 'closed') panels.focusMap(closedTool ?? 'library');
    else if (panel !== 'library') openLibrary();

    if (!isNew) return;
    initialCreationKindRef.current = requestedKind;
    if (isPlace) {
      setSelectedPlaceId(null);
      setDraftPlaceCoords(DEFAULT_MAP_CENTER);
      setIsNewPlace(true);
      setPlaceDraftNonce((current) => current + 1);
    } else {
      setSelectedRouteId(null);
      routeDraftRouteIdRef.current = null;
      setRouteDraftState(createRouteDraftState(null));
      setIsNewRoute(true);
      dispatchWorkflow({ type: 'mode', mode: 'edit' });
    }
  }, [
    pendingRequest,
    panel,
    isLoading,
    places,
    placesError,
    routes,
    routesError,
    setSelectedPlaceId,
    setSelectedRouteId,
    openEditor,
    openLibrary,
    panels.focusMap,
  ]);

  useEffect(() => {
    if (isNewRoute || initialCreationKindRef.current === 'routes') {
      return;
    }

    const routeId = selectedRoute?.id ?? null;
    const isRouteSelectionChange = routeDraftRouteIdRef.current !== routeId;
    routeDraftRouteIdRef.current = routeId;
    setRouteDraftState((currentState) =>
      isRouteSelectionChange
        ? createRouteDraftState(selectedRoute)
        : refreshRouteDraftFromRoute(currentState, selectedRoute),
    );

    if (!isRouteSelectionChange) {
      return;
    }

    const nextWaypoints = getRouteWaypoints(selectedRoute);
    dispatchWorkflow({ type: 'mode', mode: 'view' });
    setSelectedWaypointId(null);
    setHoveredWaypointIndex(null);
    setFocusTarget(null);

    if (nextWaypoints.length > 0) {
      setFitRequest((currentRequest) => currentRequest + 1);
    }
  }, [isNewRoute, selectedRoute]);

  useEffect(() => {
    if (isNewPlace || initialCreationKindRef.current === 'places') {
      return;
    }

    const placeId = selectedPlace?.id ?? null;
    if (placeDraftIsDirtyRef.current && placeDraftPlaceIdRef.current === placeId) return;
    placeDraftPlaceIdRef.current = placeId;
    setDraftPlaceCoords(
      selectedPlace == null
        ? null
        : { latitude: selectedPlace.latitude, longitude: selectedPlace.longitude },
    );
    setIsPlaceDirty(false);
  }, [isNewPlace, selectedPlace]);

  useEffect(() => {
    if (isNewRoute || isNewPlace) {
      initialCreationKindRef.current = null;
    }
  }, [isNewPlace, isNewRoute]);

  useEffect(() => {
    if (!hasDirtyDraft && !isSaving) {
      return;
    }

    const handleBeforeUnload = (event: BeforeUnloadEvent) => {
      event.preventDefault();
      event.returnValue = '';
    };

    window.addEventListener('beforeunload', handleBeforeUnload);
    return () => window.removeEventListener('beforeunload', handleBeforeUnload);
  }, [hasDirtyDraft, isSaving]);

  useKeyboardShortcuts({
    onClose: () => dispatchWorkflow({ type: 'cancel-add' }),
    onFocusSearch: () => openLibrary(undefined, true),
    onGoLibrary: () => openLibrary('all'),
    onGoMap: panels.focusMap,
    onGoPlaces: () => openLibrary('places'),
    onGoRoutes: () => openLibrary('routes'),
    onNew: () => createItem(activeKind),
    onToggleHelp: () => setIsHelpOpen((current) => !current),
  });

  if (!auth.isHydrated || !auth.isAuthenticated || auth.session == null) {
    return (
      <main className="shell">
        <p className="muted">{t('loadingSession')}</p>
      </main>
    );
  }

  async function saveRoute(input: RouteInput) {
    if (routeSaveInFlightRef.current) throw new Error('A route save is already in progress.');
    routeSaveInFlightRef.current = true;
    setIsRouteSaving(true);
    try {
      const submittedState = routeDraftState;
      const routeId = isNewRoute ? null : selectedRouteId;
      const savedRoute =
        routeId == null
          ? await auth.apiRequest<Route>('/routes', {
              body: JSON.stringify(input),
              method: 'POST',
            })
          : await auth.apiRequest<Route>(`/routes/${routeId}`, {
              body: JSON.stringify(input),
              method: 'PATCH',
            });

      routeDraftRouteIdRef.current = savedRoute.id;
      setRouteDraftState((currentState) =>
        rebaseRouteDraftAfterSave(currentState, submittedState, savedRoute),
      );
      upsertRoute(savedRoute);
      setIsNewRoute(false);
      router.replace(`/dashboard/map?kind=routes&selected=${encodeURIComponent(savedRoute.id)}`);
    } finally {
      routeSaveInFlightRef.current = false;
      setIsRouteSaving(false);
    }
  }

  async function savePlace(input: PlaceInput) {
    const savedPlace =
      selectedPlace == null || isNewPlace
        ? await auth.apiRequest<Place>('/places', {
            body: JSON.stringify(input),
            method: 'POST',
          })
        : await auth.apiRequest<Place>(`/places/${selectedPlace.id}`, {
            body: JSON.stringify(input),
            method: 'PATCH',
          });

    placeDraftPlaceIdRef.current = savedPlace.id;
    upsertPlace(savedPlace);
    setIsNewPlace(false);
    router.replace(`/dashboard/map?kind=places&selected=${encodeURIComponent(savedPlace.id)}`);
    return savedPlace;
  }

  function requestDraftAction(action: () => void) {
    if (hasDirtyDraft || routeSaveInFlightRef.current || isPlaceSaving) {
      const active = document.activeElement;
      if (active?.closest('[role=menu]')) {
        pendingDraftRestoreFocusRef.current = document.querySelector('.rail-new');
      } else {
        pendingDraftRestoreFocusRef.current =
          active instanceof HTMLElement && active !== document.body
            ? active
            : document.querySelector('.workspace-rail [aria-expanded=true]');
      }
      draftActionGuard.request(true, action);
      setConfirmOpen(true);
    } else {
      draftActionGuard.request(false, action);
    }
  }

  function navigateIfDraftSafe(href: string) {
    requestDraftAction(() => router.push(href));
  }

  function selectItem(kind: MapKind, id: string) {
    const href = `/dashboard/map?kind=${kind}&selected=${encodeURIComponent(id)}`;
    if (kind === activeKind && id === selectedId) {
      if (window.location.pathname + window.location.search !== href) router.push(href);
      return;
    }
    requestDraftAction(() => {
      setPendingRequest(null);
      resetDraftState();
      setActiveKind(kind);
      if (kind === 'routes') setSelectedRouteId(id);
      else setSelectedPlaceId(id);
      router.push(href);
    });
  }

  function createItem(kind: MapKind) {
    requestDraftAction(() => {
      setPendingRequest(null);
      resetDraftState();
      setActiveKind(kind);
      if (kind === 'routes') {
        setNewAssistantRouteId(`new:${crypto.randomUUID()}`);
        dispatchWorkflow({ type: 'mode', mode: 'edit' });
        setSelectedRouteId(null);
        routeDraftRouteIdRef.current = null;
        setRouteDraftState(createRouteDraftState(null));
        setIsNewRoute(true);
      } else {
        setSelectedPlaceId(null);
        setDraftPlaceCoords(DEFAULT_MAP_CENTER);
        setIsNewPlace(true);
      }
      openEditor(true);
      router.push(`/dashboard/map?kind=${kind}&new=1`);
    });
  }

  function onDeleted(kind: MapKind, id: string) {
    removeItem(kind, id);
    if (kind !== activeKind || id !== selectedId) return;
    resetDraftState();
    openLibrary();
    router.replace(`/dashboard/map?kind=${kind}`);
  }

  function appendPlace(place: Place) {
    const next = addRouteWaypoint(routeDraftState, {
      latitude: place.latitude,
      longitude: place.longitude,
    });
    setRouteDraftState(next);
    setSelectedWaypointId(next.draft.waypoints.at(-1)?.draftId ?? null);
  }

  function refreshMapData() {
    requestDraftAction(() => {
      if (isRouteDirty) {
        setRouteDraftState(createRouteDraftState(isNewRoute ? null : selectedRoute));
      }
      if (isPlaceDirty) {
        setDraftPlaceCoords(
          selectedPlace == null || isNewPlace
            ? DEFAULT_MAP_CENTER
            : { latitude: selectedPlace.latitude, longitude: selectedPlace.longitude },
        );
        setPlaceDraftNonce((current) => current + 1);
      }
      setIsPlaceDirty(false);
      void refresh();
    });
  }

  const map =
    activeKind === 'places' ? (
      <CartographerPlaceMap
        draftCoords={isNewPlace || selectedPlace ? activePlaceCoords : null}
        places={places}
        selectedPlaceId={isNewPlace ? null : selectedPlaceId}
        onChangeDraftCoords={setDraftPlaceCoords}
        onReady={setViewportControls}
        onSelectPlace={(id) => selectItem('places', id)}
      />
    ) : (
      <RouteMapEditor
        className="cartographer-map"
        fitRequest={fitRequest}
        focusTarget={focusTarget}
        hoveredWaypointIndex={hoveredWaypointIndex}
        isEditing={isPointEditing}
        isAdding={isAddingWaypoint}
        onCancelAdding={() => dispatchWorkflow({ type: 'cancel-add' })}
        selectedWaypointIndex={selectedWaypointIndex}
        waypoints={draftWaypoints}
        onCapabilityChange={setRouteMapCapability}
        onCaptureReady={captureReady}
        onCaptureViewChange={captureViewChanged}
        candidateWaypoints={assistantCandidate?.waypoints ?? null}
        onChange={(waypoints) => {
          const next = replaceRoutePath(routeDraftState, waypoints);
          setRouteDraftState(next);
          if (waypoints.length > draftWaypoints.length) {
            setSelectedWaypointId(next.draft.waypoints.at(-1)?.draftId ?? null);
          }
        }}
        onHoverWaypoint={setHoveredWaypointIndex}
        onReady={setViewportControls}
        onSelectWaypoint={setSelectedWaypointIndex}
      />
    );
  const selectedLabel =
    activeKind === 'places'
      ? isNewPlace
        ? t('newPlace')
        : (selectedPlace?.name ?? t('choosePlace'))
      : isNewRoute
        ? t('newRoute')
        : (selectedRoute?.name ?? t('chooseRoute'));

  const accountHref = workspaceHref('account', {
    kind: activeKind,
    selected: selectedId,
    library: panels.filter,
    panel,
    closedTool: panels.tool,
  });

  return (
    <Stage
      panel={panel}
      mode={activeKind}
      onLibraryFocus={(target) => {
        panels.lastControl.current = target;
      }}
      onWorkbar={setWorkbar}
      map={
        <>
          {map}
          <ZoomStack
            isMapFocused={panel === 'closed'}
            viewportDisabled={activeKind === 'routes' && routeViewportControls.viewportDisabled}
            fitDisabled={activeKind === 'routes' && routeViewportControls.fitDisabled}
            fitLabel={activeKind === 'routes' ? t('showEntireRoute') : t('fitToAllPins')}
            onFit={() => {
              if (activeKind === 'routes') setFitRequest((request) => request + 1);
              else viewportControls?.fit();
            }}
            onToggleMapFocus={panels.toggleMapFocus}
            onZoomIn={() => viewportControls?.zoomIn()}
            onZoomOut={() => viewportControls?.zoomOut()}
          />
        </>
      }
      rail={
        <WorkspaceRail
          panel={panel}
          onToggle={panels.toggle}
          onNew={createItem}
          isRefreshing={isLoading}
          statusError={error}
          statusLabel={lastUpdatedLabel == null ? null : t('updated', { time: lastUpdatedLabel })}
          username={auth.session.user.username}
          accountHref={accountHref}
          onNavigateAccount={navigateIfDraftSafe}
          onRefresh={refreshMapData}
        />
      }
      library={
        <LibraryCatalog
          data={libraryData}
          onRetry={refreshMapData}
          activeKind={activeKind}
          selectedId={selectedId}
          filter={panels.filter}
          onFilterChange={panels.setFilter}
          searchRef={searchRef}
          onSelect={selectItem}
          onAdd={
            activeKind === 'routes' && isPointEditing && (isNewRoute || selectedRoute != null)
              ? appendPlace
              : undefined
          }
          onDeleted={onDeleted}
          disableSelectedDelete={hasDirtyDraft || isSaving}
        />
      }
      editor={
        activeKind === 'routes' ? (
          <IndexCard
            eyebrow={<span>{t('mapRoutes')}</span>}
            stamp={
              selectedRoute?.currentRevision == null || isNewRoute
                ? undefined
                : t('revision', { count: selectedRoute.currentRevision.revisionNumber })
            }
            title={selectedLabel}
            variant="route"
          >
            {selectedRoute == null && !isNewRoute ? (
              <MapEmptySelection kind="route" />
            ) : (
              <RouteEditor
                workbar={workbar}
                onRevealEditor={openEditor}
                key={isNewRoute ? newAssistantRouteId : selectedRoute?.id}
                assistant={
                  <RouteAssistant
                    apiRequest={auth.apiRequest}
                    session={auth.session}
                    draftState={routeDraftState}
                    setDraftState={setRouteDraftState}
                    routeId={
                      isNewRoute ? newAssistantRouteId : (selectedRoute?.id ?? newAssistantRouteId)
                    }
                    viewGeneration={captureViewGeneration}
                    captureMap={captureMap ?? (() => Promise.reject(new Error('Map unavailable')))}
                    isSaving={isRouteSaving || routeMapCapability !== 'ready'}
                    onCandidateChange={setAssistantCandidate}
                    onNavigateSettings={() => navigateIfDraftSafe(`${accountHref}#ai-assistant`)}
                    onApplied={() => {
                      setSelectedWaypointId(null);
                      setFocusTarget(null);
                      setFitRequest((request) => request + 1);
                    }}
                  />
                }
                isSaving={isRouteSaving}
                draftState={routeDraftState}
                hoveredWaypointIndex={hoveredWaypointIndex}
                places={places}
                route={isNewRoute ? null : selectedRoute}
                routeMapCapability={routeMapCapability}
                selectedWaypointIndex={selectedWaypointIndex}
                mode={routeMode}
                onModeChange={(mode) => {
                  dispatchWorkflow({ type: 'mode', mode });
                }}
                onShowEntireRoute={() => {
                  if (window.matchMedia('(max-width: 760px)').matches) panels.focusMap();
                  setFitRequest((request) => request + 1);
                }}
                isAddingWaypoint={isAddingWaypoint}
                onAddingWaypointChange={(adding) => {
                  dispatchWorkflow({ type: adding ? 'start-add' : 'cancel-add' });
                  if (adding && window.matchMedia('(max-width: 760px)').matches) panels.focusMap();
                }}
                onSelectedWaypointIdChange={setSelectedWaypointId}
                setDraftState={setRouteDraftState}
                onDelete={
                  selectedRoute == null || isNewRoute
                    ? undefined
                    : async () => {
                        await auth.apiRequest(`/routes/${selectedRoute.id}`, { method: 'DELETE' });
                        onDeleted('routes', selectedRoute.id);
                      }
                }
                onFocusTargetChange={setFocusTarget}
                onHoverWaypointIndexChange={setHoveredWaypointIndex}
                onSave={saveRoute}
                onSelectedWaypointIndexChange={setSelectedWaypointIndex}
              />
            )}
          </IndexCard>
        ) : (
          <IndexCard title={isNewPlace ? t('newPlace') : placeT('detailsTitle')} variant="place">
            {selectedPlace == null && !isNewPlace ? (
              <MapEmptySelection kind="place" />
            ) : (
              <PlaceEditor
                draftCoords={activePlaceCoords}
                workbar={workbar}
                onRevealEditor={openEditor}
                onSavingChange={setIsPlaceSaving}
                key={placeDraftNonce}
                onCoordinatesChange={setDraftPlaceCoords}
                onDirtyChange={setIsPlaceDirty}
                onDiscard={(coords) => {
                  setDraftPlaceCoords(coords);
                  setIsPlaceDirty(false);
                }}
                onSave={savePlace}
                place={isNewPlace ? null : selectedPlace}
              />
            )}
          </IndexCard>
        )
      }
    >
      <KeyboardCheatsheet isOpen={isHelpOpen} onClose={() => setIsHelpOpen(false)} />
      <ConfirmDialog
        cancelLabel={t('keepEditing')}
        confirmLabel={t('discardChanges')}
        description={
          isPlaceSaving
            ? placeT('saving')
            : isRouteSaving
              ? t('waitForTheRouteSaveToFinishBeforeLeavingThis')
              : t('yourUnsavedMapEditsWillBeLostSaveFirstIf')
        }
        disabled={isSaving}
        open={confirmOpen}
        restoreFocusElement={pendingDraftRestoreFocusRef.current}
        title={t('discardUnsavedChanges')}
        onConfirm={() => {
          confirmOnClose.current = true;
          setConfirmOpen(false);
        }}
        onOpenChange={(open) => {
          if (!open && !confirmOnClose.current) draftActionGuard.cancel();
          setConfirmOpen(open);
        }}
        onCloseAutoFocus={(event) => {
          if (!confirmOnClose.current) return;
          // Let the destination take focus after the dialog releases its focus trap.
          event.preventDefault();
          confirmOnClose.current = false;
          draftActionGuard.confirm();
        }}
      />
    </Stage>
  );
}

function MapEmptySelection({ kind }: { kind: 'place' | 'route' }) {
  const t = useTranslations('MapWorkspace');
  return (
    <div className="map-empty-selection">
      <h3>{t('chooseKind', { kind })}</h3>
      <p className="muted">{t('chooseKindHelp', { kind })}</p>
    </div>
  );
}

function getRouteWaypoints(route: Route | null): RouteWaypoint[] {
  return (
    route?.currentRevision?.waypoints.map((waypoint) => ({
      latitude: waypoint.latitude,
      longitude: waypoint.longitude,
    })) ?? []
  );
}

function useRelativeUpdatedLabel(lastUpdatedAt: Date | null): string | null {
  const locale = useLocale();
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    if (lastUpdatedAt == null) {
      return;
    }

    setNow(Date.now());
    const intervalId = window.setInterval(() => setNow(Date.now()), 30_000);
    return () => window.clearInterval(intervalId);
  }, [lastUpdatedAt]);

  if (lastUpdatedAt == null) {
    return null;
  }

  return formatRelativeUpdated(lastUpdatedAt, now, locale);
}
