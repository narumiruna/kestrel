import assert from 'node:assert/strict';
import test from 'node:test';
import { getRouteCameraAction } from './routeCameraAction.ts';

const idle = {
  fitRequest: 1,
  lastFitRequest: 1,
  hasFocusRequest: false,
  isReady: true,
};

test('selection during loading stays pending and is applied when the map becomes ready', () => {
  const pending = { ...idle, hasFocusRequest: true, isReady: false };
  assert.equal(getRouteCameraAction(pending), null);
  assert.equal(getRouteCameraAction({ ...pending, isReady: true }), 'focus');
});

test('a panel resize, including one during style loading, never replays a completed fit', () => {
  assert.equal(getRouteCameraAction(idle), null);
  assert.equal(getRouteCameraAction({ ...idle, isReady: false }), null);
  assert.equal(getRouteCameraAction(idle), null);
});

test('a new map fits once, even without a request from the page', () => {
  const initial = { ...idle, fitRequest: 0, lastFitRequest: null };
  assert.equal(getRouteCameraAction({ ...initial, isReady: false }), null);
  assert.equal(getRouteCameraAction(initial), 'fit');
  assert.equal(getRouteCameraAction({ ...initial, lastFitRequest: 0 }), null);
});

test('a fit reveals the full route instead of allowing stale focus to override it', () => {
  assert.equal(getRouteCameraAction({ ...idle, fitRequest: 2, hasFocusRequest: true }), 'fit');
  assert.equal(
    getRouteCameraAction({ ...idle, lastFitRequest: null, hasFocusRequest: true }),
    'fit',
  );
});

test('a route switch or explicit fit gets one fit per request, even during loading', () => {
  for (const lastFitRequest of [null, 1]) {
    const pending = { ...idle, fitRequest: 2, lastFitRequest, isReady: false };
    assert.equal(getRouteCameraAction(pending), null);
    const ready = { ...pending, isReady: true };
    assert.equal(getRouteCameraAction(ready), 'fit');
    assert.equal(getRouteCameraAction({ ...ready, lastFitRequest: 2 }), null);
  }
});

test('clearing a request is not a new fit', () => {
  assert.equal(getRouteCameraAction({ ...idle, fitRequest: 0 }), null);
});
