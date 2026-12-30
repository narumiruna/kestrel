import assert from 'node:assert/strict';
import test from 'node:test';
import type { Place, Route } from '@/lib/api';
import { matchesPlaceSearch, matchesRouteSearch, searchLibrary } from './librarySearch.ts';

const place = (id: string, name: string, description: string | null, tags: string[]): Place =>
  ({ id, name, description, tags }) as Place;
const route = (id: string, name: string, description: string | null, mode: Route['mode']): Route =>
  ({ id, name, description, mode }) as Route;

const places = [
  place('first', 'Taipei', null, ['Night Market']),
  place('second', 'Harbor', 'Quiet notes', []),
  place('third', 'TAIPEI East', null, ['photo']),
];
const routes = [
  route('loop', 'Harbor trail', null, 'LOOP'),
  route('once', 'Morning', 'quiet NOTES', 'ONCE'),
  route('ping', 'Round trip', null, 'PING_PONG'),
];

test('saved place matching retains substring, case, tags, notes and original order', () => {
  for (const [query, expected] of [
    ['', ['first', 'second', 'third']],
    ['taipei', ['first', 'third']],
    ['night market', ['first']],
    ['quiet', ['second']],
    ['missing', []],
  ] as const) {
    assert.deepEqual(
      places.filter((item) => matchesPlaceSearch(item, query)).map((item) => item.id),
      expected,
    );
  }
});

test('saved route matching includes formatted mode, null descriptions and order', () => {
  for (const [query, expected] of [
    ['', ['loop', 'once', 'ping']],
    ['harbor', ['loop']],
    ['quiet notes', ['once']],
    ['ping-pong', ['ping']],
    ['back and forth', ['ping']],
    ['one way', ['once']],
    ['repeat', ['loop']],
    ['loop', ['loop']],
    ['missing', []],
  ] as const) {
    assert.deepEqual(
      routes.filter((item) => matchesRouteSearch(item, query)).map((item) => item.id),
      expected,
    );
  }
});

test('protocol aliases remain invariant under Turkish locale folding', () => {
  const ping = routes.find((item) => item.mode === 'PING_PONG');
  assert.ok(ping);
  for (const query of ['ping-pong', 'PING-PONG', 'PingPong', 'back and forth']) {
    assert.equal(matchesRouteSearch(ping, query.toLocaleLowerCase('tr'), 'tr', 'İleri geri'), true);
  }
  assert.equal(matchesRouteSearch(ping, 'ileri geri', 'tr', 'İleri geri'), true);
  assert.equal(matchesRouteSearch(ping, 'missing', 'tr', 'İleri geri'), false);
});

test('the embedded list trims and folds search input across all three filters', () => {
  const data = { places, routes };
  const ids = (filter: 'all' | 'places' | 'routes', query: string) =>
    searchLibrary(data, filter, query, 'en', () => '').map(({ item }) => item.id);
  assert.deepEqual(ids('all', '  NIGHT MARKET  '), ['first']);
  assert.deepEqual(ids('all', ' Quiet '), ['second', 'once']);
  assert.deepEqual(ids('places', 'quiet'), ['second']);
  assert.deepEqual(ids('routes', 'QUIET'), ['once']);
  assert.deepEqual(ids('routes', 'night market'), []);
  assert.deepEqual(ids('all', '  '), ['first', 'second', 'third', 'loop', 'once', 'ping']);
});

test('localized modes match without losing either kind when names and IDs overlap', () => {
  const data = {
    places: [place('shared', 'Harbor', null, []), place('other', 'Harbor', null, ['pier'])],
    routes: [route('shared', 'Harbor', null, 'LOOP')],
  };
  const find = (query: string) =>
    searchLibrary(data, 'all', query, 'zh-TW', (mode) => (mode === 'LOOP' ? '循環' : '')).map(
      ({ kind, item }) => [kind, item.id],
    );
  assert.deepEqual(find('harbor'), [
    ['places', 'shared'],
    ['places', 'other'],
    ['routes', 'shared'],
  ]);
  assert.deepEqual(find('循環'), [['routes', 'shared']]);
  assert.deepEqual(find('pier'), [['places', 'other']]);
});
