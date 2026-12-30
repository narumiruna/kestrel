import type { Place, Route } from '@/lib/api';
import type { LibraryEntry } from './librarySort.ts';

export type LibraryFilter = 'all' | LibraryEntry['kind'];

export function searchLibrary(
  { places, routes }: { places: Place[]; routes: Route[] },
  filter: LibraryFilter,
  query: string,
  locale: string,
  modeLabel: (mode: Route['mode']) => string,
): LibraryEntry[] {
  const normalized = query.trim().toLocaleLowerCase(locale);
  const results: LibraryEntry[] = [];
  if (filter !== 'routes') {
    for (const item of places) {
      if (!normalized || matchesPlaceSearch(item, normalized, locale)) {
        results.push({ kind: 'places', item });
      }
    }
  }
  if (filter !== 'places') {
    for (const item of routes) {
      if (!normalized || matchesRouteSearch(item, normalized, locale, modeLabel(item.mode))) {
        results.push({ kind: 'routes', item });
      }
    }
  }
  return results;
}

// Search aliases stay stable; translated mode labels can add matches.
export function matchesPlaceSearch(place: Place, normalizedQuery: string, locale = 'en'): boolean {
  return [place.name, place.description ?? '', ...place.tags]
    .join(' ')
    .toLocaleLowerCase(locale)
    .includes(normalizedQuery);
}

export function matchesRouteSearch(
  route: Route,
  normalizedQuery: string,
  locale = 'en',
  modeLabel = '',
): boolean {
  const content = [route.name, route.description ?? '', modeLabel]
    .join(' ')
    .toLocaleLowerCase(locale);
  const aliases = [
    route.mode === 'PING_PONG'
      ? 'pingpong ping-pong back and forth'
      : route.mode === 'ONCE'
        ? 'once one way'
        : 'loop repeat',
    route.mode.replaceAll('_', '-').toLowerCase(),
  ].join(' ');
  // Protocol and existing English aliases must not acquire Turkish dotted/dotless I.
  const aliasQuery = normalizedQuery.replaceAll('ı', 'i').toLowerCase();
  return content.includes(normalizedQuery) || aliases.includes(aliasQuery);
}
