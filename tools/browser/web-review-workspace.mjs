// Runs inside verify-web-review-browser's isolated Chrome session and in-memory fixture.
import { writeFile } from "node:fs/promises";
import { join } from "node:path";
import { setTimeout as delay } from "node:timers/promises";

const selector = (css) => `document.querySelector(${JSON.stringify(css)})`;
const library = '[aria-controls="workspace-library"]';
const editor = '[aria-controls="workspace-editor"]';
const adding = ".editor-bar [aria-pressed]";
const undo = '[aria-label="Undo last path change"]';
const save = ".editor-bar-save";
const coordinates = ".editor-bar [aria-haspopup=dialog]";
const menuItem = (label) =>
  `[...document.querySelectorAll('[role=menuitem]')].find(e=>e.textContent.trim().startsWith(${JSON.stringify(label)}))`;

async function capture(p, output, name) {
  const shot = await p.call("Page.captureScreenshot", { format: "png" });
  await writeFile(
    join(output, `${name}.png`),
    Buffer.from(shot.data, "base64"),
  );
}

async function key(p, key) {
  for (const type of ["keyDown", "keyUp"]) {
    await p.call("Input.dispatchKeyEvent", {
      type,
      key,
      code:
        key === " "
          ? "Space"
          : key === "/"
            ? "Slash"
            : key.length === 1
              ? "Key" + key.toUpperCase()
              : key,
      text: type === "keyDown" && key === "Enter" ? "\r" : "",
      windowsVirtualKeyCode:
        { Escape: 27, Enter: 13, Tab: 9, " ": 32, "/": 191 }[key] ??
        key.toUpperCase().charCodeAt(0),
    });
  }
  await delay(100);
}

async function mouse(p, type, x, y) {
  await p.call("Input.dispatchMouseEvent", {
    type,
    x,
    y,
    button: "left",
    buttons: type === "mouseReleased" ? 0 : 1,
    clickCount: 1,
  });
}

async function clickMap(p) {
  const { x, y } = await p.evaluate(
    `(()=>{const r=document.querySelector('canvas').getBoundingClientRect();return {x:Math.round(r.x+r.width*0.3),y:Math.round(r.y+r.height*0.4)}})()`,
  );
  await p.wait(
    `document.elementFromPoint(${x},${y})?.tagName==='CANVAS'`,
    "map receives pointer input",
  );
  await mouse(p, "mousePressed", x, y);
  await mouse(p, "mouseReleased", x, y);
}

const scale = `document.querySelector('.maplibregl-ctrl-scale').textContent`;
const separated = `(()=>{
  const scales = document.querySelectorAll('.maplibregl-ctrl-scale');
  const credit = document.querySelector('.maplibregl-ctrl-attrib a[href]');
  if (scales.length !== 1 || !credit) return false;
  const a = scales[0].getBoundingClientRect(), b = credit.getBoundingClientRect();
  return a.width > 0 && a.right < b.left && b.right <= innerWidth &&
    credit.contains(document.elementFromPoint(b.x+b.width/2,b.y+b.height/2));
})()`;

export async function verifyPlaceMap(p, { check, output, latInput }) {
  await p.wait(
    `document.querySelector('.place-marker.maplibregl-marker-draggable') && ${separated}`,
    "place map ready",
  );
  await delay(450);
  const { x, y, hit, count } = await p.evaluate(`(()=>{
    const pin = document.querySelector('.place-marker.maplibregl-marker-draggable');
    const r = pin.getBoundingClientRect(), x = r.x+r.width/2, y = r.y+r.height/2;
    return {x,y,hit: document.elementFromPoint(x,y)===pin,count:document.querySelectorAll('.place-marker').length};
  })()`);
  check(
    "one pin per Place, with the draft above coincident pins",
    hit && count === 2,
  );
  await mouse(p, "mousePressed", x, y);
  for (let i = 1; i <= 8; i++) {
    await mouse(p, "mouseMoved", x + i * 9, y + i * 6);
    await delay(25);
  }
  await mouse(p, "mouseReleased", x + 72, y + 48);
  await p.wait(
    `${selector(latInput)}.value !== '25.033000' && document.querySelector('.editor-bar-status[data-status=warning]')`,
    "drag changes Place draft",
  );
  await capture(p, output, "place-drag");
  await p.click(selector(".editor-bar-actions button.secondary"));
  await p.wait(
    `${selector(latInput)}.value === '25.033000'`,
    "discard restores pin",
  );
  const initial = await p.evaluate(scale);
  await p.click(selector(".map-viewport-controls button"));
  await p.wait(`${scale}!==${JSON.stringify(initial)}`, "place zoom");
  check(
    "Place drag, discard, dynamic scale and clickable credit",
    await p.evaluate(separated),
  );
}

export async function verifyWorkspace(
  p,
  { origin, check, config, metrics, output, button, dialogButton },
) {
  const click = (css) => p.click(selector(css));
  const press = (value) => key(p, value);
  const focus = (css) => p.evaluate(`void ${selector(css)}.focus()`);
  const panel = `document.querySelector('main').dataset.panel`;
  const locationOf = (css) =>
    p.evaluate(
      `(()=>{const r=${selector(css)}.getBoundingClientRect();return [r.x,r.y,r.width,r.height]})()`,
    );
  const navigate = async (url, ready) => {
    await p.call("Page.navigate", { url: origin + url });
    await p.wait(ready, url);
  };
  for (const [kind, word] of [
    ["routes", "Routes"],
    ["places", "Places"],
  ]) {
    await navigate(
      `/dashboard/library/${kind}`,
      `location.search==='?library=${kind}' && document.querySelector('.library-filter-tabs [data-state=on]')?.textContent.includes('${word}')`,
    );
    check(
      `legacy ${kind} link filters the single workspace`,
      await p.evaluate(
        `document.querySelectorAll('.cartographer-map-layer').length===1 && !document.querySelector('.workspace-topbar')`,
      ),
    );
  }
  await click(".library-item-main");
  await p.wait(
    "location.search.includes('kind=places&selected=')",
    "open Place",
  );
  await p.click(
    `[...document.querySelectorAll('.library-filter-tabs button')].find(e=>e.textContent.includes('Routes'))`,
  );
  await p.wait(
    "document.querySelector('.library-item-row[data-kind=routes]')",
    "show Routes",
  );
  await p.evaluate("history.back()");
  await p.wait(
    "location.search==='?library=places' && document.querySelector('.cartographer-stage-routes')",
    "return to the Places link",
  );
  const placesFilter = `document.querySelector('.library-filter-tabs [data-state=on]').textContent.includes('Places')`;
  check(
    "Back restores the filter from the Library URL",
    await p.evaluate(placesFilter),
  );
  await p.evaluate("history.forward()");
  await p.wait(
    "location.search.includes('kind=places&selected=') && document.querySelector('.cartographer-stage-places')",
    "return to the Place",
  );
  check(
    "Forward without a filter keeps the current filter",
    await p.evaluate(placesFilter),
  );

  await verifyAccountReturn(p, { check, config, navigate });
  await config({ expand: true });
  await navigate(
    "/dashboard/library",
    `location.search==='?library=all' && document.querySelectorAll('.library-item-row').length===22 && document.querySelectorAll('.route-marker').length===2 && ${separated}`,
  );
  await config({ failPlaces: true });
  await click(".workspace-refresh-button");
  await p.wait(
    "document.querySelector('.library-load-error')",
    "partial load error",
  );
  await click(".library-load-error button");
  await p.wait(
    "!document.querySelector('.library-load-error') && !document.querySelector('.workspace-refresh-button').disabled",
    "retry",
  );
  check(
    "retry restores both types",
    await p.evaluate(
      "document.querySelectorAll('.library-item-row').length===22",
    ),
  );
  const reads = (await metrics()).placeReads;
  const history = await p.evaluate("history.length");
  const anchor = await locationOf(library);
  const map = await locationOf(".cartographer-map-layer");
  check(
    "no top gap, one search, and visible attribution links",
    map[1] === 0 &&
      (await p.evaluate(
        `document.querySelectorAll('#library-search').length===1 && ${separated}`,
      )),
  );
  await click(editor);
  await p.click(
    `[...document.querySelectorAll('[role=tab]')].find(e=>e.innerText.trim()==='Edit')`,
  );
  await capture(p, output, "editor");
  await click(".route-assistant button");
  await p.wait(
    "document.querySelector('.route-assistant textarea')",
    "open AI controls",
  );
  await click(".route-assistant button");
  await p.click(
    `[...document.querySelectorAll('[role=tab]')].find(e=>e.innerText.trim()==='Playback')`,
  );
  check(
    "playback settings and AI controls belong to separate modes",
    await p.evaluate(
      "!!document.querySelector('#route-speed') && !document.querySelector('.route-assistant').offsetWidth && !!document.querySelector('.route-mode-choice')",
    ),
  );
  await p.click(
    `[...document.querySelectorAll('[role=tab]')].find(e=>e.innerText.trim()==='Edit')`,
  );
  const initial = await p.evaluate(scale);
  await click(".map-viewport-controls button");
  await click(".map-viewport-controls button");
  await delay(400);
  const zoomed = await p.evaluate(scale);
  const relative = () =>
    p.evaluate(
      `(()=>{const r=document.querySelector('.route-marker').getBoundingClientRect(), m=document.querySelector('canvas').getBoundingClientRect();return [r.x-m.x-m.width/2,r.y-m.y-m.height/2]})()`,
    );
  const start = await relative();
  for (const tool of [library, library, editor]) {
    await click(tool);
    await delay(250);
    const point = await relative();
    check(
      `stable controls and camera: ${await p.evaluate(panel)}`,
      String(await locationOf(library)) === String(anchor) &&
        initial !== zoomed &&
        (await p.evaluate(scale)) === zoomed &&
        point.every((value, i) => Math.abs(value - start[i]) <= 1) &&
        (await p.evaluate(separated)),
    );
  }
  await click(".map-viewport-controls button:last-child");
  await focus(library);
  await press("Enter");
  await p.wait(
    `document.activeElement.id==='library-search'`,
    "keyboard opens search",
  );
  await p.field("#library-search", "orchard");
  await p.click(
    `[...document.querySelectorAll('.library-filter-tabs button')].find(e=>e.textContent.includes('Places'))`,
  );
  await click(".library-sort");
  await p.click(
    `[...document.querySelectorAll('[role=option]')].find(e=>e.innerText.trim()==='Name')`,
  );
  await p.wait(
    `document.querySelectorAll('.library-add').length===20`,
    "metadata matches all duplicates",
  );
  await p.wait(
    "!document.querySelector('[role=listbox]') && !document.querySelector('#workspace-library').closest('[aria-hidden=true]')",
    "sort popup closed",
  );
  await delay(200);
  const tree = (await p.call("Accessibility.getFullAXTree")).nodes;
  const names = tree
    .filter(
      (node) =>
        node.role?.value === "link" && node.name?.value?.includes("Park"),
    )
    .map((node) => node.name.value);
  check(
    `duplicate titles have distinct accessible links (${new Set(names).size}) and visible Add buttons`,
    new Set(names).size === 20 &&
      (await p.evaluate(
        `Array.from(document.querySelectorAll('.library-add')).every(el=>el.offsetWidth && getComputedStyle(el).visibility==='visible' && getComputedStyle(el).opacity!=='0')`,
      )),
  );
  await p.click(`document.querySelectorAll('.library-add')[15]`);
  await p.wait(
    `document.querySelectorAll('.route-marker').length===3 && document.querySelector('.route-marker-end.selected')`,
    "append one selected waypoint",
  );
  const scroll = await p.evaluate(
    `document.querySelector('.library-item-list').scrollTop`,
  );
  check(
    "scrolling the results cannot shift the tools or bar",
    String(await locationOf(library)) === String(anchor) &&
      (await p.evaluate(
        "document.querySelector('.workspace-workbar').getBoundingClientRect().bottom===innerHeight && document.querySelector('#library-search').getBoundingClientRect().top>0",
      )),
  );
  await capture(p, output, "library");
  await click(editor);
  await click(library);
  await p.wait(
    `document.activeElement===document.querySelectorAll('.library-add')[15]`,
    "restore row focus",
  );
  check(
    "list retains query, sort, filter, scroll, draft and history without fetching",
    scroll > 0 &&
      (await metrics()).placeReads === reads &&
      (await metrics()).routeWrites === 0 &&
      (await p.evaluate(
        `history.length===${history} && document.querySelector('#library-search').value==='orchard' && document.querySelector('.library-sort').innerText.includes('Name') && document.querySelector('.library-filter-tabs [data-state=on]').textContent.includes('Places') && document.querySelector('.library-item-list').scrollTop===${scroll} && !!document.querySelector('.route-marker-end.selected')`,
      )),
  );
  await click(".library-item-main");
  await p.wait(
    "document.querySelector('[role=alertdialog]')",
    "guard selecting a different item",
  );
  await p.click(dialogButton("Keep editing"));
  await p.wait(
    "document.activeElement.classList.contains('library-item-main')",
    "cancel returns to the linked item",
  );
  await click(adding);
  await focus(library);
  await press(" ");
  await p.wait(
    `${panel}==='closed' && ${selector(adding)}.ariaPressed==='true'`,
    "adding survives collapse",
  );
  await click(coordinates);
  await p.wait(
    `document.activeElement.id==='waypoint-latitude'`,
    "initial latitude focus",
  );
  for (let i = 0; i < 9; i++) {
    await press("Tab");
    if (
      !(await p.evaluate(`!!document.activeElement.closest('[role=dialog]')`))
    )
      throw Error("Tab escaped coordinates");
  }
  await focus("[role=dialog] button");
  await press("n");
  await press("/");
  await capture(p, output, "coordinates");
  await press("Escape");
  await p.wait(
    `document.activeElement===${selector(coordinates)}`,
    "coordinate trigger focus",
  );
  check(
    "dialog owns Tab, N, search and first Escape",
    await p.evaluate(
      `${panel}==='closed' && !document.querySelector('[role=alertdialog]') && ${selector(adding)}.ariaPressed==='true'`,
    ),
  );
  await clickMap(p);
  await p.wait(
    `document.querySelectorAll('.route-marker').length===4`,
    "collapsed map appends",
  );
  await click(undo);
  await p.wait(
    `document.querySelectorAll('.route-marker').length===3`,
    "collapsed Undo",
  );
  await press("Escape");
  await p.wait(`${selector(adding)}.ariaPressed==='false'`, "escape ends add");
  await capture(p, output, "closed");
  await press("/");
  await p.wait(
    "document.activeElement.id==='library-search'",
    "slash shows the only search box",
  );
  await p.field("#library-search", "");
  for (const [letter, label] of [
    ["r", "Routes"],
    ["p", "Places"],
    ["l", "All"],
  ]) {
    await focus(library);
    await press("g");
    await press(letter);
    await p.wait(
      `document.querySelector('.library-filter-tabs [data-state=on]').innerText.includes('${label}')`,
      "keyboard filter " + label,
    );
  }
  check(
    "list shortcuts do not switch the draft",
    await p.evaluate(
      "document.querySelectorAll('.route-marker').length===3 && !document.querySelector('[role=alertdialog]')",
    ),
  );
  await click(".library-item-row[data-kind=places] .library-more-menu-trigger");
  await p.click(menuItem("Delete"));
  await p.wait(
    "document.querySelector('[role=alertdialog]')",
    "delete other Place",
  );
  await p.click(dialogButton("Delete place"));
  await p.wait(
    "document.querySelectorAll('.library-item-row').length===21 && !document.querySelector('[role=alertdialog]')",
    "removed other Place",
  );
  await click(library);
  await config({ failRoute: true });
  await click(save);
  await p.wait(
    `document.querySelector('.editor-bar-status[role=alert]')`,
    "failed save visible",
  );
  check(
    "failed Save retains draft without opening a panel",
    await p.evaluate(
      `${panel}==='closed' && document.querySelectorAll('.route-marker').length===3`,
    ),
  );
  await config({ holdRouteSave: true });
  await click(save);
  await p.wait(`${selector(save)}.disabled`, "pending save");
  await p.evaluate(`${selector(save)}.click()`);
  await click(editor);
  await p.field("#route-name", "Edited during save");
  await config({ release: true });
  await p.wait(`!${selector(save)}.disabled`, "save rebases later edits");
  check(
    "only one retry; later draft edits survive the response",
    (await metrics()).routeWrites === 2 &&
      (await p.evaluate(
        `document.querySelector('#route-name').value==='Edited during save'`,
      )),
  );
  await click(editor);
  await press("n");
  await p.wait(
    `document.querySelector('[role=alertdialog]')`,
    "dirty new draft confirmation",
  );
  await p.click(dialogButton("Discard changes"));
  await p.wait(
    `document.activeElement.id==='route-name' && !document.activeElement.value`,
    "new route name focused",
  );
  await delay(350);
  check(
    "focus stays on the draft after confirmation closes",
    await p.evaluate("document.activeElement.id==='route-name'"),
  );
  await capture(p, output, "new-route");
  await click(".rail-new");
  await p.click(menuItem("New place"));
  await p.wait(
    `document.activeElement.hasAttribute('data-draft-name') && location.search.includes('kind=places&new=1')`,
    "new Place name focused",
  );
  check(
    "new drafts open at the top with name focus",
    await p.evaluate(
      `document.activeElement.getBoundingClientRect().top<170 && document.querySelector('.index-card-body').scrollTop===0`,
    ),
  );
  await navigate(
    "/dashboard/places",
    "location.search==='?library=places' && document.querySelector('.library-item-row[data-kind=places]')",
  );
  await click(".library-item-main");
  await p.wait(
    "document.querySelector('.place-marker.maplibregl-marker-draggable') && document.querySelector('.library-item-row[data-selected=true]')",
    "saved Place selected",
  );
  await click(
    ".library-item-row[data-selected=true] .library-more-menu-trigger",
  );
  await p.click(menuItem("Delete"));
  await p.wait(
    "document.querySelector('[role=alertdialog]')",
    "delete active Place",
  );
  await p.click(dialogButton("Delete place"));
  await p.wait(
    "!document.querySelector('.place-marker.maplibregl-marker-draggable') && !document.querySelector('.editor-bar')",
    "remove active draft marker",
  );
  check(
    "deleting selected Place leaves neither ghost marker nor save action",
    await p.evaluate(
      "document.querySelectorAll('.place-marker').length===19 && !document.querySelector('.editor-bar-save')",
    ),
  );
  await navigate(
    "/dashboard/map?kind=routes&new=1",
    `document.activeElement.id==='route-name'`,
  );
  await p.wait(`!${selector(adding)}.disabled`, "map ready to add");
  await click(adding);
  await clickMap(p);
  await p.wait(`!${selector(undo)}.disabled`, "new route first point");
  await click(undo);
  await press("Escape");
  check(
    "Escape works after Undo disables its focused button",
    await p.evaluate(
      `${selector(undo)}.disabled && ${selector(adding)}.ariaPressed==='false'`,
    ),
  );
}

async function verifyAccountReturn(p, { check, config, navigate }) {
  const click = (css) => p.click(selector(css));
  const route = "66666666-6666-4666-8666-666666666666";
  const context = `selected=${route}&library=routes`;
  const panel = 'document.querySelector(".cartographer-stage")?.dataset.panel';
  const accountReady = `document.querySelector('.account-security-back[href*="${route}"]')`;
  const editorReady = `${panel}==='editor' && document.querySelector('#route-name')?.value==='Return route'`;
  await navigate(`/dashboard/account?${context}&panel=editor`, accountReady);
  check(
    "Account has direct Library and Editor links for the same selection",
    await p.evaluate(
      `document.querySelector('a.rail-panel[href="/dashboard/map?${context}"]') &&
       !!document.querySelector('a.rail-panel[href="/dashboard/map?${context}&panel=editor"]')`,
    ),
  );
  await config({ failRoutes: true, extraRoute: true });
  await click(".account-security-back");
  await p.wait("document.querySelector('.library-load-error button')", "route load failure");
  check("a failed return keeps Retry visible", await p.evaluate(`${panel}==='library'`));
  await click(".library-load-error button");
  await p.wait(editorReady, "restore second route");
  check("Retry opens the requested route, not the first route", await p.evaluate(editorReady));

  await click(".map-style-trigger");
  await click(".map-focus-menu-item");
  await p.wait(`${panel}==='closed'`, "Focus map");
  await click(".rail-account");
  await p.wait(accountReady, "Account from closed Editor");
  await click(".rail-account");
  await p.wait(`${panel}==='closed'`, "restore closed panel");
  await click(".map-style-trigger");
  await click(".map-focus-menu-item");
  await p.wait(editorReady, "Show panels restores Editor");
  check("Show panels restores the same Editor after Account", await p.evaluate(editorReady));

  await click(".rail-account");
  await p.wait(accountReady, "Account before removal");
  await config({ extraRoute: false });
  await click(".account-security-back");
  await p.wait(
    `document.querySelector('.library-item-row[data-kind=routes]') && !document.querySelector('.workspace-refresh-button').disabled`,
    "load without the selected route",
  );
  check(
    "a missing item returns to Library without selecting another record",
    await p.evaluate(
      `${panel}==='library' && !document.querySelector('.library-item-row[data-selected=true], #route-name')`,
    ),
  );
}

export async function verifySharing(p, { check, button }) {
  await p.click(
    selector(".library-item-row[data-kind=places] .library-more-menu-trigger"),
  );
  await p.click(menuItem("Share"));
  await p.wait(button("Create public link"), "share settings");
  for (const [action, next] of [
    ["Create public link", "Disable link"],
    ["Disable link", "Re-enable link"],
    ["Re-enable link", "Disable link"],
  ]) {
    await p.click(button(action));
    await p.wait(button(next), next);
  }
  await p.click(button("Copy URL"));
  await p.wait(
    `document.querySelector('[role=dialog]').textContent.includes('Share URL copied') || document.querySelector('[role=dialog]').textContent.includes('Copy failed')`,
    "copy feedback",
  );
  check(
    "sharing round trip and public read link",
    await p.evaluate(
      `document.querySelector('[role=dialog] a')?.getAttribute('href')==='/share/fixture'`,
    ),
  );
  await key(p, "Escape");
  await p.wait(`!document.querySelector('[role=dialog]')`, "close sharing");
}
