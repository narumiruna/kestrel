import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';

const catalog = readFileSync(new URL('./LibraryCatalog.tsx', import.meta.url), 'utf8');
const actions = readFileSync(new URL('./LibraryItemActions.tsx', import.meta.url), 'utf8');
const row = catalog.slice(catalog.indexOf('function LibraryRow('));
const link = row.match(/<Link\s+[\s\S]*?<\/Link>/)?.[0] ?? '';

// Source guards for the shared row template; CDP verifies the rendered accessibility tree.
test('place and route links use visible name, type and details without a label override', () => {
  assert.match(link, /className="library-item-main"/);
  assert.doesNotMatch(link, /aria-label(?:ledby)?\s*=/);
  assert.ok(link.includes('{item.name}'));
  assert.ok(link.includes('className="library-item-number">{suffix}'));
  assert.ok(link.includes('className="library-item-kind">{type}'));
  assert.ok(link.includes('className="library-item-meta">{metadata}'));
  assert.ok(link.includes("{t('openOnMap')}"));
  assert.ok(row.includes("kind === 'places' ? t('place') : t('route')"));
  assert.ok(row.includes(`\${formatCoord(item.latitude)}, \${formatCoord(item.longitude)}`));
  assert.match(
    row,
    /formatRouteDistanceFromWaypoints\(\s*item.currentRevision\?\.waypoints \?\? \[\],\s*locale/,
  );
  assert.ok(row.includes('formatMode(item.mode, tm)'));
});

test('only plain current-tab clicks select, using the same kind and ID as the real link', () => {
  assert.ok(link.includes(`/dashboard/map?kind=\${kind}&selected=\${encodeURIComponent(item.id)}`));
  assert.match(
    link,
    /if \(!isCurrentTabNavigation\(event\)\) return;\s*event.preventDefault\(\);\s*onSelect\(kind, item.id\)/,
  );
  assert.match(link, /aria-current=\{selected/);
  assert.ok(catalog.includes('kind === activeKind && item.id === selectedId'));
  assert.ok(catalog.includes(`key={\`\${kind}:\${item.id}\`}`));
  assert.ok(catalog.includes('duplicateNumber={numbers[kind].get(item.id)}'));
});

test('Add and More are separate, distinguishable buttons, not nested link actions', () => {
  assert.doesNotMatch(link, /<Button|<LibraryItemActions/);
  assert.ok(row.includes(`\`\${name} · \${type} · \${metadata}\``));
  assert.match(
    row,
    /kind === 'places' && onAdd && \(\s*<Button[\s\S]*?onClick=\{\(\) => onAdd\(item\)\}/,
  );
  assert.ok(row.includes("{picker('add')}"));
  assert.ok(row.includes('className="sr-only"> {actionName}'));
  assert.ok(row.includes('actionName={actionName}'));
  assert.ok(actions.includes("aria-label={t('moreActions', { name: actionName })}"));
  assert.ok(actions.includes('restoreFocusElement={moreButtonRef.current}'));
});

test('delete is confirmed and guarded only for a protected active item', () => {
  assert.ok(catalog.includes('disableDelete={selected && disableSelectedDelete}'));
  assert.ok(actions.includes('disabled={disableDelete || isMutating}'));
  assert.match(
    actions,
    /<ConfirmDialog[\s\S]*?disabled=\{disableDelete\}[\s\S]*?onConfirm=\{deleteItem\}/,
  );
  assert.match(actions, /if \(disableDelete \|\| isMutating \|\| deleting.current\) return;/);
  assert.ok(row.includes('onDeleted={() => onDeleted(kind, item.id)}'));
});

test('the embedded panel uses the shared loader and announces result and sort changes', () => {
  assert.doesNotMatch(catalog, /useDashboardLibraryData\(\)|DashboardShell|<header|⌘K/);
  assert.ok(catalog.includes("useState<LibrarySort>('updated')"));
  assert.ok(catalog.includes('htmlFor="library-search"'));
  assert.ok(catalog.includes('ref={searchRef}'));
  assert.match(catalog, /role="status" aria-atomic="true">\s*\{resultSummary\}/);
  assert.ok(catalog.includes("aria-label={t('sortLibrary')}"));
  assert.ok(catalog.includes('count: entries.length'));
  assert.ok(catalog.includes('onFilterChange(value)'));
});
