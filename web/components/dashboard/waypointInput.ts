import type { RouteWaypoint } from '../../lib/api.ts';
import { isPlaceCoordinateValid } from './placeCoordinates.ts';

export type WaypointField = 'latitude' | 'longitude' | 'speedKmh' | 'pauseSeconds';

export function parseWaypointInput(
  values: FormData,
): { field: WaypointField } | { waypoint: RouteWaypoint } {
  const read = (field: WaypointField) => {
    const value = values.get(field);
    return typeof value === 'string' && value.trim() !== '' ? Number(value) : null;
  };
  const latitude = read('latitude');
  const longitude = read('longitude');
  const speedKmh = read('speedKmh');
  const pauseSeconds = read('pauseSeconds');
  if (latitude == null || !isPlaceCoordinateValid(latitude, 'latitude'))
    return { field: 'latitude' };
  if (longitude == null || !isPlaceCoordinateValid(longitude, 'longitude'))
    return { field: 'longitude' };
  if (speedKmh != null && (!Number.isFinite(speedKmh) || speedKmh <= 0))
    return { field: 'speedKmh' };
  if (pauseSeconds != null && (!Number.isFinite(pauseSeconds) || pauseSeconds < 0))
    return { field: 'pauseSeconds' };
  return { waypoint: { latitude, longitude, speedKmh, pauseSeconds } };
}
