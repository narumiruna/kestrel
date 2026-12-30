import assert from 'node:assert/strict';
import test from 'node:test';
import {
  addRouteWaypoint,
  createRouteDraftState,
  toRouteInput,
  undoRoutePath,
  updateRouteWaypoint,
} from './routeDraftState.ts';
import { parseWaypointInput } from './waypointInput.ts';

function parse(latitude: string, longitude: string, speedKmh = '', pauseSeconds = '') {
  const data = new FormData();
  for (const [name, value] of Object.entries({ latitude, longitude, speedKmh, pauseSeconds })) {
    data.set(name, value);
  }
  return parseWaypointInput(data);
}

test('coordinate submission reports the first invalid field, including empty and non-finite input', () => {
  for (const value of ['', ' ', '91', '-91', '1,2', 'NaN']) {
    assert.deepEqual(parse(value, '181'), { field: 'latitude' });
  }
  for (const value of ['', '-181', '181', 'Infinity']) {
    assert.deepEqual(parse('90', value), { field: 'longitude' });
  }
  for (const value of ['0', '-1', 'Infinity', 'NaN']) {
    assert.deepEqual(parse('0', '0', value, '-1'), { field: 'speedKmh' });
  }
  for (const value of ['-1', '1e999', 'text']) {
    assert.deepEqual(parse('0', '0', '1', value), { field: 'pauseSeconds' });
  }
});

test('coordinate edits preserve precise coordinates, accept zero pause and clear optional values', () => {
  const before = parse('-90', '180', '3.75', '0');
  const after = parse('25.12345678', '-180', '', ' ');
  assert.ok('waypoint' in before && 'waypoint' in after);
  const original = addRouteWaypoint(createRouteDraftState(null), before.waypoint);
  const { draftId } = original.draft.waypoints[0];
  const edited = updateRouteWaypoint(original, draftId, after.waypoint);
  assert.equal(edited.draft.waypoints[0].draftId, draftId);
  assert.deepEqual(toRouteInput(edited.draft).waypoints, [
    { latitude: 25.12345678, longitude: -180, speedKmh: null, pauseSeconds: null },
  ]);
  assert.deepEqual(toRouteInput(undoRoutePath(edited).draft).waypoints, [
    { latitude: -90, longitude: 180, speedKmh: 3.75, pauseSeconds: 0 },
  ]);
});
