import type { Place, Route } from '@/lib/api';

export type LibrarySort = 'name' | 'updated';
export type LibraryEntry = { kind: 'places'; item: Place } | { kind: 'routes'; item: Route };

// Number namesakes within one kind, before filtering, so a search or sort never renumbers them.
export function duplicateNameNumbers(
  items: ReadonlyArray<Pick<Place | Route, 'id' | 'name'>>,
  locale: string,
): Map<string, number> {
  const byName = new Map<string, string[]>();
  for (const { id, name } of items) {
    const key = name.trim().normalize().toLocaleLowerCase(locale);
    const group = byName.get(key);
    if (group) group.push(id);
    else byName.set(key, [id]);
  }

  const numbers = new Map<string, number>();
  for (const ids of byName.values()) {
    if (ids.length < 2) continue;
    for (const [index, id] of ids.sort().entries()) numbers.set(id, index + 1);
  }
  return numbers;
}

function updatedRank(entry: LibraryEntry): number {
  const timestamp = Date.parse(entry.item.updatedAt);
  return Number.isFinite(timestamp) ? timestamp : Number.NEGATIVE_INFINITY;
}

export function sortLibraryEntries(
  entries: LibraryEntry[],
  sort: LibrarySort,
  locale = 'en',
): LibraryEntry[] {
  const names = new Intl.Collator(locale, { numeric: true, sensitivity: 'base' });
  return [...entries].sort((a, b) => {
    if (sort === 'updated') {
      const aRank = updatedRank(a);
      const bRank = updatedRank(b);
      if (aRank !== bRank) return aRank > bRank ? -1 : 1;
    }
    return (
      names.compare(a.item.name, b.item.name) ||
      a.kind.localeCompare(b.kind) ||
      a.item.id.localeCompare(b.item.id)
    );
  });
}
