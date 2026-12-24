'use client';

import type { Map as MapLibreMap, Marker } from 'maplibre-gl';
import * as maplibregl from 'maplibre-gl';
import { useTranslations } from 'next-intl';
import { type MutableRefObject, useEffect, useRef } from 'react';
import { arePlaceCoordinatesValid } from '@/components/dashboard/placeCoordinates';
import { getMapPadding } from '@/components/dashboard/routeViewport';
import { DEFAULT_MAP_CENTER, getStyleByName } from '@/components/mapStyle';
import { useMapStyle } from '@/hooks/useMapStyle';
import { mapLibreLocale, updateMapLabels } from '@/i18n/map';
import type { Place } from '@/lib/api';

export type PlaceViewportControls = {
  fit: () => void;
  zoomIn: () => void;
  zoomOut: () => void;
};

type Props = {
  className?: string;
  draftCoords: { latitude: number; longitude: number } | null;
  onChangeDraftCoords?: (coords: { latitude: number; longitude: number }) => void;
  onReady?: (controls: PlaceViewportControls) => void;
  onSelectPlace: (placeId: string) => void;
  places: Place[];
  selectedPlaceId: string | null;
};

type PlaceMapState = Pick<Props, 'draftCoords' | 'places' | 'selectedPlaceId'>;

export default function CartographerPlaceMap({
  className = 'cartographer-map',
  draftCoords,
  onChangeDraftCoords,
  onReady,
  onSelectPlace,
  places,
  selectedPlaceId,
}: Props) {
  const t = useTranslations('MapControls');
  const labelsRef = useRef(t);
  labelsRef.current = t;
  const { styleName } = useMapStyle();
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<MapLibreMap | null>(null);
  const markersRef = useRef<Marker[]>([]);
  const draftMarkerRef = useRef<Marker | null>(null);
  const stateRef = useRef({ draftCoords, places, selectedPlaceId });
  const callbacksRef = useRef({ onChangeDraftCoords, onReady, onSelectPlace });
  const currentStyleNameRef = useRef(styleName);
  const selectedPlace = places.find((place) => place.id === selectedPlaceId);
  const selectedLatitude = selectedPlace?.latitude;
  const selectedLongitude = selectedPlace?.longitude;
  const hasUnselectedPins =
    selectedPlaceId == null && (places.length > 0 || arePlaceCoordinatesValid(draftCoords));

  useEffect(() => {
    stateRef.current = { draftCoords, places, selectedPlaceId };
  }, [draftCoords, places, selectedPlaceId]);

  useEffect(() => {
    callbacksRef.current = { onChangeDraftCoords, onReady, onSelectPlace };
  }, [onChangeDraftCoords, onReady, onSelectPlace]);

  useEffect(() => {
    if (containerRef.current == null || mapRef.current != null) {
      return;
    }

    const initial = stateRef.current;
    const initialCenter =
      (arePlaceCoordinatesValid(initial.draftCoords)
        ? initial.draftCoords
        : initial.places.find(arePlaceCoordinatesValid)) ?? DEFAULT_MAP_CENTER;
    const map = new maplibregl.Map({
      attributionControl: { compact: false },
      center: [initialCenter.longitude, initialCenter.latitude],
      container: containerRef.current,
      locale: mapLibreLocale(labelsRef.current),
      style: getStyleByName(currentStyleNameRef.current),
      zoom: initial.places.length === 0 ? 11 : 13,
    });
    map.addControl(new maplibregl.ScaleControl(), 'bottom-left');
    mapRef.current = map;

    // The camera and DOM markers work before tiles load. Don't replay an old view on style.load.
    callbacksRef.current.onReady?.({
      fit: () => fitPlaces(map, stateRef.current),
      zoomIn: () => map.zoomIn({ duration: 180 }),
      zoomOut: () => map.zoomOut({ duration: 180 }),
    });

    map.on('click', (event) => {
      if (callbacksRef.current.onChangeDraftCoords == null) {
        return;
      }

      const coords = {
        latitude: roundCoord(event.lngLat.lat),
        longitude: roundCoord(event.lngLat.lng),
      };
      if (arePlaceCoordinatesValid(coords)) {
        callbacksRef.current.onChangeDraftCoords(coords);
      }
    });

    return () => {
      markersRef.current.forEach((marker) => {
        marker.remove();
      });
      markersRef.current = [];
      draftMarkerRef.current?.remove();
      draftMarkerRef.current = null;
      callbacksRef.current.onReady?.(createEmptyViewportControls());
      map.remove();
      mapRef.current = null;
    };
  }, []);

  useEffect(() => {
    const map = mapRef.current;

    if (map == null) {
      return;
    }

    syncPlaceMarkers({
      draftCoords,
      places,
      selectedPlaceId,
      draftMarkerRef,
      markersRef: markersRef.current,
      map,
      onChangeDraftCoords: (coords) => callbacksRef.current.onChangeDraftCoords?.(coords),
      onSelectPlace: (id) => callbacksRef.current.onSelectPlace(id),
      labels: t,
    });
    updateMapLabels(map.getContainer(), t);
  }, [draftCoords, places, selectedPlaceId, t]);

  useEffect(() => {
    const map = mapRef.current;
    if (map == null) return;
    if (selectedPlaceId == null) {
      if (hasUnselectedPins) fitPlaces(map, stateRef.current);
      return;
    }
    // The editor can publish its new draft after the selection changes. Follow the saved ID,
    // not the previous draft or a new array of otherwise unchanged places.
    if (selectedLatitude == null || selectedLongitude == null) return;
    if (!arePlaceCoordinatesValid({ latitude: selectedLatitude, longitude: selectedLongitude }))
      return;
    map.easeTo({
      center: [selectedLongitude, selectedLatitude],
      duration: 350,
      zoom: Math.max(map.getZoom(), 14),
    });
  }, [hasUnselectedPins, selectedLatitude, selectedLongitude, selectedPlaceId]);

  useEffect(() => {
    if (currentStyleNameRef.current === styleName) return;
    currentStyleNameRef.current = styleName;
    mapRef.current?.setStyle(getStyleByName(styleName));
  }, [styleName]);

  return <div className={className} ref={containerRef} />;
}

function visibleSavedPlaces({ draftCoords, places, selectedPlaceId }: PlaceMapState) {
  const replacedId = arePlaceCoordinatesValid(draftCoords) ? selectedPlaceId : null;
  return places.filter((place) => place.id !== replacedId && arePlaceCoordinatesValid(place));
}

function syncPlaceMarkers({
  draftCoords,
  draftMarkerRef,
  markersRef,
  map,
  onChangeDraftCoords,
  onSelectPlace,
  places,
  selectedPlaceId,
  labels,
}: {
  labels: (key: 'draftCoordinates' | 'place') => string;
  draftCoords: { latitude: number; longitude: number } | null;
  draftMarkerRef: MutableRefObject<Marker | null>;
  markersRef: Marker[];
  map: MapLibreMap;
  onChangeDraftCoords?: (coords: { latitude: number; longitude: number }) => void;
  onSelectPlace: (placeId: string) => void;
  places: Place[];
  selectedPlaceId: string | null;
}) {
  markersRef.forEach((marker) => {
    marker.remove();
  });
  markersRef.length = 0;

  visibleSavedPlaces({ draftCoords, places, selectedPlaceId }).forEach((place) => {
    const isActive = place.id === selectedPlaceId;
    const marker = new maplibregl.Marker({
      element: createPlaceMarkerElement({
        active: isActive,
        label: place.name.trim() || labels('place'),
      }),
    })
      .setLngLat([place.longitude, place.latitude])
      .addTo(map);

    marker.getElement().addEventListener('click', (event) => {
      event.stopPropagation();
      onSelectPlace(place.id);
    });
    markersRef.push(marker);
  });

  if (!arePlaceCoordinatesValid(draftCoords)) {
    draftMarkerRef.current?.remove();
    draftMarkerRef.current = null;
    return;
  }

  let draftMarker = draftMarkerRef.current;
  if (draftMarker == null) {
    const createdMarker = new maplibregl.Marker({
      draggable: true,
      element: createPlaceMarkerElement({ active: true, label: labels('draftCoordinates') }),
    })
      .setLngLat([draftCoords.longitude, draftCoords.latitude])
      .addTo(map);
    createdMarker.getElement().addEventListener('click', (event) => event.stopPropagation());
    createdMarker.on('dragend', () => {
      const lngLat = createdMarker.getLngLat();

      const coords = {
        latitude: roundCoord(lngLat.lat),
        longitude: roundCoord(lngLat.lng),
      };
      if (arePlaceCoordinatesValid(coords)) onChangeDraftCoords?.(coords);
    });
    draftMarkerRef.current = createdMarker;
    draftMarker = createdMarker;
  }

  draftMarker.getElement().ariaLabel = labels('draftCoordinates');
  draftMarker.setLngLat([draftCoords.longitude, draftCoords.latitude]);
}

function createPlaceMarkerElement({ active, label }: { active: boolean; label: string }) {
  const markerLabel = label.trim();
  const element = document.createElement('button');
  element.ariaLabel = markerLabel;
  element.className = `place-marker${active ? ' active' : ''}`;
  element.textContent = markerLabel.charAt(0).toUpperCase();
  element.type = 'button';

  return element;
}

function fitPlaces(map: MapLibreMap, state: PlaceMapState) {
  const points = [
    ...visibleSavedPlaces(state),
    ...(arePlaceCoordinatesValid(state.draftCoords) ? [state.draftCoords] : []),
  ];

  if (points.length === 0) {
    map.easeTo({
      center: [DEFAULT_MAP_CENTER.longitude, DEFAULT_MAP_CENTER.latitude],
      duration: 250,
      zoom: 11,
    });
    return;
  }

  if (points.length === 1) {
    map.easeTo({
      center: [points[0].longitude, points[0].latitude],
      duration: 250,
      zoom: Math.max(map.getZoom(), 13),
    });
    return;
  }

  const bounds = points.reduce(
    (currentBounds, point) => currentBounds.extend([point.longitude, point.latitude]),
    new maplibregl.LngLatBounds(
      [points[0].longitude, points[0].latitude],
      [points[0].longitude, points[0].latitude],
    ),
  );

  map.fitBounds(bounds, {
    duration: 250,
    maxZoom: 14,
    padding: getMapPadding(map.getContainer()),
  });
}

function createEmptyViewportControls(): PlaceViewportControls {
  return {
    fit: () => undefined,
    zoomIn: () => undefined,
    zoomOut: () => undefined,
  };
}

function roundCoord(value: number): number {
  return Math.round(value * 1_000_000) / 1_000_000;
}
