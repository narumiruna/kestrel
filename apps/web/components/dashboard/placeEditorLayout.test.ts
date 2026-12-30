import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';

const css = ['map-workspace', 'editor-bar']
  .map((file) => readFileSync(new URL(`../../app/${file}.css`, import.meta.url), 'utf8'))
  .join('\n');
const source = readFileSync(new URL('./PlaceEditor.tsx', import.meta.url), 'utf8');
const route = readFileSync(new URL('./RouteEditor.tsx', import.meta.url), 'utf8');
const bar = readFileSync(new URL('./EditorBar.tsx', import.meta.url), 'utf8');

function rule(selector: string) {
  const escaped = selector.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const matches = [...css.matchAll(new RegExp(`${escaped}\\s*\\{([^}]+)\\}`, 'g'))];
  assert.ok(matches.length > 0, `Missing rule: ${selector}`);
  return matches.map((match) => match[1]).join('\n');
}

test('Both editors keep one form and one submit action in the persistent bar', () => {
  for (const editor of [source, route]) {
    assert.match(editor, /<form\s+id=\{formId\}[^>]*onSubmit=\{submit\}/);
    assert.match(editor, /<EditorBar\s+workbar=\{workbar\}[^>]*formId=\{formId\}/);
    assert.match(editor, /data-draft-name/);
    assert.doesNotMatch(editor, /type="submit"|(?:place|route)-save-footer/);
  }
  assert.match(bar, /createPortal\([\s\S]*workbar,\s*\)/);
  assert.equal(bar.match(/type="submit"/g)?.length, 1);
  assert.match(bar, /form=\{formId\} type="submit"/);
  assert.match(rule('.editor-bar'), /display: grid/);
  assert.match(rule('.editor-bar'), /grid-template-columns: .*minmax\(0, 1fr\)/);
  assert.match(rule('.editor-bar'), /inline-size: 100%/);
  assert.match(rule('.editor-bar-status'), /overflow-wrap: anywhere/);
  assert.match(rule('.editor-bar-actions button'), /white-space: normal/);
});

test('Rail New button preserves readable foreground on hover without shifting', () => {
  const hover = rule('.single-workspace .workspace-rail .rail-new:hover:not(:disabled)');
  assert.match(hover, /background: var\(--kestrel-primary-hover\)/);
  assert.match(hover, /color: var\(--kestrel-on-primary\)/);
  assert.doesNotMatch(hover, /(?:width|height|margin|padding|transform):/);
});

test('Device preview wraps long saved names inside the dialog', () => {
  assert.match(rule('.remote-command-preview'), /min-inline-size: 0/);
  assert.match(rule('.remote-command-preview'), /overflow-wrap: anywhere/);
});

test('Saved place actions stay in their own section, outside the draft bar', () => {
  const saved = source.indexOf('className="place-saved-section"');
  const device = source.indexOf('<PlaceRemoteControlAction');
  const share = source.indexOf('<PlaceSharePanel');
  const footer = source.indexOf('<EditorBar');
  assert.ok(saved >= 0 && saved < device && device < share && share < footer);
  assert.match(rule('.place-saved-action-buttons'), /repeat\(2, minmax\(0, 1fr\)\)/);
  assert.match(source, /savedPlace == null/);
  assert.match(source, /t\('saveToUse'\)/);
});
