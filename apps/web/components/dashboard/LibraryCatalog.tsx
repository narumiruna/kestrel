'use client';

import { IconButton, Select, TextField } from '@radix-ui/themes';
import Link from 'next/link';
import { useLocale, useTranslations } from 'next-intl';
import { type RefObject, useMemo, useRef, useState } from 'react';
import { LibraryItemActions } from '@/components/dashboard/LibraryItemActions';
import { type LibraryFilter, searchLibrary } from '@/components/dashboard/librarySearch';
import {
  duplicateNameNumbers,
  type LibraryEntry,
  type LibrarySort,
  sortLibraryEntries,
} from '@/components/dashboard/librarySort';
import type { useDashboardLibraryData } from '@/components/dashboard/useDashboardLibraryData';
import {
  formatCoord,
  formatMode,
  formatRouteDistanceFromWaypoints,
} from '@/components/dashboard/utils';
import { isCurrentTabNavigation } from '@/components/navigation';
import { Cross2Icon, MagnifyingGlassIcon, SewingPinIcon, Share1Icon } from '@/components/ui/icons';
import { Button, TextInput, Toggle, ToggleGroup } from '@/components/ui/radix-ui';
import { formatNumber } from '@/i18n/format';
import type { Place } from '@/lib/api';

type Kind = LibraryEntry['kind'];
type Props = {
  data: ReturnType<typeof useDashboardLibraryData>;
  onRetry: () => void;
  activeKind: Kind;
  selectedId: string | null;
  filter: LibraryFilter;
  onFilterChange: (filter: LibraryFilter) => void;
  searchRef: RefObject<HTMLInputElement | null>;
  onSelect: (kind: Kind, id: string) => void;
  onAdd?: (place: Place) => void;
  onDeleted: (kind: Kind, id: string) => void;
  disableSelectedDelete: boolean;
};

export default function LibraryCatalog({
  data,
  onRetry,
  activeKind,
  selectedId,
  filter,
  onFilterChange,
  searchRef,
  onSelect,
  onAdd,
  onDeleted,
  disableSelectedDelete,
}: Props) {
  const t = useTranslations('LibraryCatalog');
  const tm = useTranslations('routeModes');
  const locale = useLocale();
  const { error, isLoading, places, placesError, routes, routesError } = data;
  const [query, setQuery] = useState('');
  const [sort, setSort] = useState<LibrarySort>('updated');
  const listRef = useRef<HTMLDivElement>(null);
  const numbers = useMemo(
    () => ({
      places: duplicateNameNumbers(places, locale),
      routes: duplicateNameNumbers(routes, locale),
    }),
    [places, routes, locale],
  );
  const entries = useMemo(() => {
    const results = searchLibrary({ places, routes }, filter, query, locale, (mode) =>
      formatMode(mode, tm),
    );
    return sortLibraryEntries(results, sort, locale);
  }, [places, routes, filter, query, sort, locale, tm]);

  function changeSearch(value: string) {
    setQuery(value);
    listRef.current?.scrollTo(0, 0);
  }

  function clearSearch() {
    changeSearch('');
    searchRef.current?.focus();
  }

  function handleDeleted(kind: Kind, id: string) {
    onDeleted(kind, id);
    // After the dialog unmounts its trigger is gone. Do not override a workspace focus change.
    requestAnimationFrame(() => {
      if (document.activeElement === document.body) {
        searchRef.current?.focus({ preventScroll: true });
      }
    });
  }

  const total = places.length + routes.length;
  const searching = query.trim().length > 0;
  const activeError = filter === 'places' ? placesError : filter === 'routes' ? routesError : error;
  const resultSummary = isLoading
    ? t(total === 0 ? 'loadingLibrary' : 'updatingLibrary')
    : t('resultSummary', {
        count: entries.length,
        kind: filter,
        available: activeError == null ? 'no' : 'yes',
        searching: searching ? 'yes' : 'no',
      });

  return (
    <div className="library-panel">
      <div className="library-panel-tools">
        <label htmlFor="library-search" className="sr-only">
          {t('searchLibrary')}
        </label>
        <TextInput
          className="library-panel-search"
          id="library-search"
          ref={searchRef}
          placeholder={t('searchNamesNotesTagsOrModes')}
          type="search"
          autoComplete="off"
          value={query}
          onChange={(event) => changeSearch(event.target.value)}
        >
          <TextField.Slot>
            <MagnifyingGlassIcon />
          </TextField.Slot>
          {query && (
            <TextField.Slot side="right">
              <IconButton
                aria-label={t('clearSearch')}
                type="button"
                variant="ghost"
                onClick={clearSearch}
              >
                <Cross2Icon />
              </IconButton>
            </TextField.Slot>
          )}
        </TextInput>
        <ToggleGroup
          aria-label={t('libraryItemType')}
          className="library-filter-tabs"
          type="single"
          value={filter}
          onValueChange={(value) => {
            if (value === 'all' || value === 'places' || value === 'routes') {
              onFilterChange(value);
              listRef.current?.scrollTo(0, 0);
            }
          }}
        >
          <Toggle value="all">
            {t('all')}
            <span>{isLoading || error != null ? '—' : formatNumber(total, locale)}</span>
          </Toggle>
          <Toggle value="places">
            {t('places')}
            <span>
              {isLoading || placesError != null ? '—' : formatNumber(places.length, locale)}
            </span>
          </Toggle>
          <Toggle value="routes">
            {t('routes')}
            <span>
              {isLoading || routesError != null ? '—' : formatNumber(routes.length, locale)}
            </span>
          </Toggle>
        </ToggleGroup>
        <div className="library-panel-order">
          <p className="library-results-summary" role="status" aria-atomic="true">
            {resultSummary}
            <span className="sr-only"> · {t(sort === 'updated' ? 'recentlyUpdated' : 'name')}</span>
          </p>
          <Select.Root
            size="1"
            value={sort}
            onValueChange={(value) => {
              if (value === 'updated' || value === 'name') {
                setSort(value);
                listRef.current?.scrollTo(0, 0);
              }
            }}
          >
            <Select.Trigger
              aria-label={t('sortLibrary')}
              className="library-sort"
              variant="ghost"
            />
            <Select.Content position="popper" align="end">
              <Select.Item value="updated">{t('recentlyUpdated')}</Select.Item>
              <Select.Item value="name">{t('name')}</Select.Item>
            </Select.Content>
          </Select.Root>
        </div>
      </div>

      <div className="library-item-list" ref={listRef} aria-busy={isLoading}>
        {error != null && (
          <div className="library-load-error" role="alert">
            <div>
              <strong>
                {placesError && routesError
                  ? t('couldnTLoadYourLibrary')
                  : t('someItemsCouldnTBeUpdated')}
              </strong>
              <p>
                {error}
                {total > 0 && t('availableItemsAreStillShown')}
              </p>
            </div>
            <Button variant="soft" disabled={isLoading} type="button" onClick={onRetry}>
              {t('tryAgain')}
            </Button>
          </div>
        )}
        {isLoading && total === 0 && (
          <div className="library-skeleton" aria-hidden="true">
            <span className="library-skeleton-line" />
            <span className="library-skeleton-line" />
            <span className="library-skeleton-line" />
          </div>
        )}
        {!isLoading && activeError == null && entries.length === 0 && (
          <LibraryEmptyState filter={filter} isSearching={searching} onClearSearch={clearSearch} />
        )}
        <ul className="library-panel-rows">
          {entries.map((entry) => {
            const { kind, item } = entry;
            const selected = kind === activeKind && item.id === selectedId;
            return (
              <LibraryRow
                key={`${kind}:${item.id}`}
                entry={entry}
                duplicateNumber={numbers[kind].get(item.id)}
                selected={selected}
                disableDelete={selected && disableSelectedDelete}
                onSelect={onSelect}
                onAdd={onAdd}
                onDeleted={handleDeleted}
              />
            );
          })}
        </ul>
      </div>
    </div>
  );
}

function LibraryEmptyState({
  filter,
  isSearching,
  onClearSearch,
}: {
  filter: LibraryFilter;
  isSearching: boolean;
  onClearSearch: () => void;
}) {
  const t = useTranslations('LibraryCatalog');
  return (
    <div className="library-empty-state">
      <h2 className="library-empty-title">
        {isSearching ? t('noMatching', { kind: filter }) : t('noneYet', { kind: filter })}
      </h2>
      <p className="muted library-empty-copy">
        {isSearching
          ? t('tryAnotherNameNoteTagOrModeOrClearYour')
          : filter === 'places'
            ? t('saveALocationOnTheMapToFindItHere')
            : filter === 'routes'
              ? t('connectPointsOnTheMapAndSaveARouteTo')
              : t('saveAPlaceForASingleLocationOrBuildA')}
      </p>
      {isSearching && (
        <Button variant="soft" type="button" onClick={onClearSearch}>
          {t('clearSearch')}
        </Button>
      )}
    </div>
  );
}

function LibraryRow({
  entry,
  duplicateNumber,
  selected,
  disableDelete,
  onSelect,
  onAdd,
  onDeleted,
}: Pick<Props, 'onSelect' | 'onAdd' | 'onDeleted'> & {
  entry: LibraryEntry;
  duplicateNumber?: number;
  selected: boolean;
  disableDelete: boolean;
}) {
  const t = useTranslations('LibraryCatalog');
  const tm = useTranslations('routeModes');
  const picker = useTranslations('FavoriteWaypointPicker');
  const locale = useLocale();
  const { kind, item } = entry;
  const type = kind === 'places' ? t('place') : t('route');
  const suffix = duplicateNumber == null ? '' : `#${formatNumber(duplicateNumber, locale)}`;
  const name = suffix ? `${item.name} ${suffix}` : item.name;
  const metadata = useMemo(() => {
    if (kind === 'places') return `${formatCoord(item.latitude)}, ${formatCoord(item.longitude)}`;
    const distance = formatRouteDistanceFromWaypoints(
      item.currentRevision?.waypoints ?? [],
      locale,
    );
    return `${distance} · ${formatMode(item.mode, tm)}`;
  }, [kind, item, locale, tm]);
  const actionName = `${name} · ${type} · ${metadata}`;

  return (
    <li className="library-item-row" data-kind={kind} data-selected={selected}>
      <Link
        className="library-item-main"
        aria-current={selected ? 'true' : undefined}
        href={`/dashboard/map?kind=${kind}&selected=${encodeURIComponent(item.id)}`}
        prefetch={false}
        onClick={(event) => {
          if (!isCurrentTabNavigation(event)) return;
          event.preventDefault();
          onSelect(kind, item.id);
        }}
      >
        <span className="library-item-icon">
          {kind === 'places' ? <SewingPinIcon /> : <Share1Icon />}
        </span>
        <span className="library-item-text">
          <span className="library-item-title-row">
            <strong title={name}>{item.name}</strong>
            {suffix && <span className="library-item-number">{suffix}</span>}
            <span className="library-item-kind">{type}</span>
            {kind === 'routes' && item.isPublic && (
              <span className="library-public">{t('public')}</span>
            )}
          </span>
          <span className="library-item-meta">{metadata}</span>
        </span>
        <span className="sr-only">{t('openOnMap')}</span>
      </Link>
      {kind === 'places' && onAdd && (
        <Button className="library-add" variant="soft" type="button" onClick={() => onAdd(item)}>
          {picker('add')}
          <span className="sr-only"> {actionName}</span>
        </Button>
      )}
      <LibraryItemActions
        entry={entry}
        name={name}
        actionName={actionName}
        metadata={metadata}
        disableDelete={disableDelete}
        onDeleted={() => onDeleted(kind, item.id)}
      />
    </li>
  );
}
