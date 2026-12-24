# Kestrel Web：A8 單側工具箱 + B1 整合清單

Created: 2026-12-24
Updated: 2026-12-24

## Goal

讓使用者在同一張地圖上找地點、編輯路線及管理收藏。移除地圖工作區的頂欄與右側欄，以固定左側工具列切換「資料庫／編輯器」，底部保留當前操作。**切換面板不等於切換項目**：隱藏面板不能重設地圖、停止加點或丟掉草稿。

行為摘要（非 patch）：

```diff
- 地圖與資料庫分頁；地圖另有項目清單、右側編輯器和頂欄。
+ 地圖常駐；左側只有一份可搜尋的資料庫，與編輯器共用同寬面板。
- 找已存地點需進入另一個選取流程，側欄隱藏後不易掌握正在編輯的內容。
+ 按名稱開啟項目，按「加入」只追加途經點。底部顯示名稱、狀態、復原與儲存。
```

## Context

- 使用者已選 A8 + B1。以 1440 × 900、淺色、桌面 Chrome 為唯一視覺驗收目標。B1 全窗原型為 `http://127.0.0.1:4397/#B1`（臨時本機預覽）；左列 68 px、面板 318 px、底列 61 px、展開時地圖 1054 × 839 px，作為比例參考。沒有預覽服務也能依本文驗收。原型中的假資料、模擬帳號及多份草稿不代表正式版功能。
- 基準 `9beccd4`。`web/app/dashboard/map/page.tsx` 目前分開控制兩側收合，`activeKind` 同時影響地圖與清單。`selectMapKind` 會重設草稿，不能拿來切換資料庫篩選。`useDashboardLibraryData` 每次掛載會建立 loader；直接嵌入完整 `LibraryCatalog` 會帶入第二份資料與頁首。
- `RouteEditor` 使用頁面持有的 `routeDraftState`，`PlaceEditor` 自己持有欄位、驗證與儲存狀態。`WorkspaceHeader` 也用在 Account。`RouteMapEditor` 的 resize 流程可能重新 fit；`CartographerPlaceMap` 會同時建立已選地點與草稿圖釘。原型重現的跳動是驗收情境，不預設正式版的原因相同。

## Non-Goals

- 不做 B2 常駐途經點摘要、B3 展寬管理、第二份右欄、浮動雙窗、另一個資料庫分頁或額外「地圖」模式。保留編輯器內原有的途經點清單。
- 不重設 Account、登入、公開分享頁或手機版設計；不得因桌面調整移除現有窄版的必要操作。此次不增加其他視窗、主題或裝置的驗收矩陣。
- 不新增 API、資料表、地圖引擎、跨項目草稿庫或自動儲存。不更改分享、遠端控制、AI 服務、驗證或同步協定。不執行部署、外部寫入或實機測試。

## Architecture

```mermaid
flowchart LR
    Old[既有 Library 網址] -->|相容入口| Page[Map 頁面：選取、草稿保護與工作模式]
    Rail[新增：固定左側工具列] -->|只改面板| Page
    Page --> Slot[改為單一左側面板]
    Slot -->|擇一顯示| List[整合資料庫]
    Slot -->|擇一顯示| Editor[地點或路線編輯器]
    Page --> Map[常駐 MapLibre]
    Page --> Bar[新增：底部操作列]
    Data[既有 useDashboardLibraryData 單一實例] --> Page
    List -->|選取或加入| Page
    Bar -->|沿用原表單與路徑動作| Editor
```

- 面板狀態為 `library | editor | closed`，與 `activeKind`、選取 ID、`view | edit | playback`、`isAdding` 分離。預設開資料庫；重按同一工具收起。點另一工具原位換面板，不先收起。不因開關面板重建地圖、表單或載入資料。
- 資料庫的 `all | places | routes`、搜尋、`updated | name`、捲動和焦點按當前工作區保留；預設最近更新。用 `(kind, id)` 識別項目，用 `draftId` 追蹤途經點。搜尋字串、座標及草稿不放進 URL、日誌或跨帳號儲存。
- 位置表單和路線表單各自維持原來的提交、驗證、錯誤及 rebase 邏輯；底列透過表單關聯或同一組命令操作，不再建立一份草稿或第二條寫入路徑。收起時保留表單狀態並排除隱藏控制項的鍵盤焦點。提交失敗時顯示錯誤，必要時展開編輯器並聚焦第一個無效欄位。
- 保留 `/dashboard/map?kind=places|routes&selected=<id>` 和 `new=1` 語意。舊 `/dashboard/library`、`/dashboard/library/places`、`/dashboard/library/routes` 對應同一工作區的全部、地點、路線篩選；`/dashboard/places`、`/dashboard/routes` 仍可到達。篩選不是當前編輯類型。工作區內開關面板不新增瀏覽歷史；從舊連結進入後仍能返回來源。保留有效的項目連結與新分頁開啟能力。

## Plan

### 1. 建立基準與狀態契約

- [x] 正式實作獲授權後，依 `AGENTS.md` 先將本計畫內容同步至 `docs/plans/web-single-panel-library-plan.md`（完成後移至 `archived/`），確認沒有覆寫其他計畫；以本檔追蹤進度，專案版同步相同證據，不分拆範圍。
- [x] 按 `web/README.md` 的本機 fixture 流程擷取現況，記錄路由、焦點、搜尋返回、兩種草稿、選取和相機行為；用同一組假資料保留修改前畫面，區分既有問題與原型專有現象。
- [x] 盤點 `navigationGuard.ts`、`DraftHistoryProvider`、`historyNavigation.ts`、舊連結和瀏覽器腳本。先以測試列出直接進入、站內點選、取消、確認、上一頁與下一頁的落點；確認舊網址是入口而非另掛一套 Map，才進行第 3 階段路由切換。第 2 階段版面與第 4 階段圖釘調整可獨立進行。
- [x] 為面板轉換、資料庫篩選與實際選取分離建立回歸案例。證據：資料庫 → 編輯器 → 收起 → 原面板不觸發 `resetDraftState`、`cancel-add`、資料重抓或導覽；換項目仍走既有保護。

### 2. 建立 A8 單側工作區

- [x] 調整 `Stage.tsx`、Map 頁與 `web/app/{map-workspace,workspace-ux}.css`：地圖從工作區頂端開始，左側固定品牌、新增、資料庫、編輯器，底端有更新狀態、重試、帳號設定及登出。確認沒有頂欄空白、第二份導覽或右欄；Account 的 `WorkspaceHeader` 照常可用。
- [x] 將兩個收合狀態改為單一面板。資料庫與編輯器同寬，工具開關有名稱、`aria-expanded`、`aria-controls` 及可見焦點。以滑鼠原位連點與 Enter／Space 驗證開關中心偏移 0 px；Tab 不進入隱藏內容。整合現有地圖專注控制，不新增等價開關。
- [x] 將路線及地點的主要操作接到底列。確認收起時仍能看到項目名稱、未儲存／儲存中／錯誤狀態，合法時可儲存；路線編輯時可地圖加點、輸入座標、復原。保留路徑重做、捨棄與驗證能力；不把路徑復原擴大為所有欄位的歷史。用延遲回應驗證防重送、失敗保留草稿、成功只合併送出時的版本。
- [x] 明確區分面板切換和破壞性操作。驗證地點名稱、座標、備註、標籤和路線選點在面板隱藏後仍在；換項目、建立新項目、重新整理資料、離開帳號、瀏覽器導覽等會丟失草稿時依原保護處理，取消後焦點回到原操作，確認僅執行一次。更新原本指向 `.kc-user-button`、`.notebook-entry` 的焦點恢復邏輯。

### 3. 將 Library 整合進 B1 清單

- [x] 沿用 `useDashboardLibraryData`、`librarySearch.ts` 和 `librarySort.ts`，整合 `MapLibraryPanel`、`LibraryCatalog.tsx` 的必要功能。驗證名稱、備註、標籤、在地化路線模式、三類篩選、結果數、最近更新／名稱排序、同名不同 ID，以及無結果、部分失敗、重試與過期回應。面板切換不增加請求。
- [x] 分離列內的「開啟」「加入」「⋯」。名稱用穩定 ID 開啟；路線編輯時每個已存地點常駐可聚焦的「加入」，沿用 `addRouteWaypoint` 追加一次並選中末點。驗證不切換項目、不自動儲存、可復原；同名項目能從可見資訊及無障礙名稱區分。移除 B1 重複的 `FavoriteWaypointPicker` 選取步驟與無效 `⌘K` 提示。
- [x] 透過 `LibraryItemActions.tsx` 等既有邏輯提供詳情、分享連結建立／複製／停用／重新啟用及刪除確認。分享只指向已儲存版本。用 fixture 驗證取消不寫入、失敗可重試、刪除當前項目不留幽靈圖釘、刪除其他項目不覆蓋草稿，待處理請求不會讓已刪除項目重現。
- [x] 接通舊 Library 路由、`WorkspaceTabs`、快捷鍵和直接連結。驗證舊入口各自帶入正確篩選，`/` 開資料庫並聚焦搜尋，`G L/P/R` 切換資料庫篩選而不重設草稿。從編輯器返回時恢復查詢、排序、捲動與原項目焦點；目標被刪除時落到相鄰項目或搜尋框。返回及前進不循環、不跳過草稿保護。

### 4. 修正地圖、編輯器與鍵盤互動

- [x] 修正 `CartographerPlaceMap.syncPlaceMarkers`：有效草稿取代同 ID 的已儲存圖釘，不蓋掉其他同名地點。拖曳後只有該地點草稿變更；捨棄後回到原位置。保留 MapLibre 對 marker 絕對定位的控制。
- [x] 將 `ScaleBar.tsx` 的靜態比例尺替換為兩種地圖各一個 MapLibre `ScaleControl`。左下放比例尺，右下保留圖資署名；放大、縮小及面板收合後檢查比例尺數值或寬度、署名連結點擊與控制項矩形，確認不重疊、不重複掛載。
- [x] 在 `RouteMapEditor.tsx`、`routeCameraAction.ts` 與地點地圖區分「容器尺寸改變」和「明確要求定位／顯示全程」。只因面板變動時 `resize` 不自動 fit；保留首次載入、資料切換、明確視角要求及 style 載入中待處理動作。以同一地點放大兩次，量測切換前後的比例尺、選取 ID 與相對地圖中心偏移。等寬換面板圖釘偏差不超過 1 CSS px；收合允許畫布中心平移，非 A9 的螢幕鎖定。
- [x] 簡化 `RouteEditor.tsx`，依檢視、編輯、播放顯示必要操作，AI 設定只在相關入口展開。驗證原有途經點管理、速度、暫停、反轉、閉合、播放設定、分享及裝置入口仍可到達。地圖不可用時停用地圖控制，保留清單加點、座標與手動管理；不繞過 AI 預覽失效和遠端操作限制。
- [x] 統一 `useKeyboardShortcuts.ts`、Map 頁的 Escape 處理與 `ui/radix-ui.tsx` 焦點交接。驗證座標對話框開啟時聚焦緯度，Tab 不外逸，`N`、`/` 不穿透選單或對話框，Esc 只關最上層並還原焦點。無浮層時 Esc 可結束連續加點，包括剛復原至按鈕停用之後。
- [x] 統一新增選單、`N` 及 `new=1` 的草稿入口。從收合或已捲動狀態新增 Route／Place 後顯示編輯器、捲至頂端並聚焦名稱，不被選單關閉或資料回應搶走；一般開啟既有項目不強制彈出面板。

### 5. 回歸驗證與交付

- [x] 調整 `libraryAccessibility.test.ts`、`placeEditorLayout.test.ts`、`routeCameraAction.test.ts` 及相關狀態測試。用新結構驗證原有語意、穩定 ID、表單與相機契約，不以刪除斷言消除失敗。保留舊有分享、載入順序、草稿、路徑與歷史測試。
- [x] 更新 `scripts/web-review-browser.fixture.mjs` 及 `scripts/verify-web-review-browser.mjs` 的資料、選擇器與導覽期望，保留既有非工作區案例。加入 B1 搜尋 → 追加 → 編輯器 → 收起加點 → 復原／儲存、重複名稱、失敗重試及鍵盤案例。以 Chrome DevTools 的事件、無障礙樹及幾何數值驗證，不只比對原始碼。
- [x] 同步 `web/messages/*.json`、快捷鍵說明、`docs/web-cloud-guide.md` 和 `web/README.md`。移除兩個獨立工作區及舊選單的失效指引。實作時依獨立發布影響補 `.changenote/*.md`：相容新功能用 `kestrel: minor`，獨立修正用 `kestrel: patch`。撰寫計畫時不建立發布說明，實作時才建立。

## Completion Checklist

- [x] 在根目錄依序執行 `just i18n-check`、`just web-check`、`just web-test`、`just web-typecheck`、`just web-build`，各自記錄結果；後四項等同分段執行 `just web-verify`。每次工具執行不超過 180 秒；用既有鎖定依賴，缺少環境時依專案規則先安全準備。
- [x] 用 `web/README.md` 的隔離流程驗證 production build：每輪重啟 `node scripts/web-review-browser.fixture.mjs`（4330），於 `web/` 執行 `KESTREL_API_BASE_URL=http://127.0.0.1:4330 ../node_modules/.bin/next start --hostname 127.0.0.1 --port 4331`。先判斷 WSL，再用獨立 Chrome profile 與 CDP 9335，於根目錄執行 `node scripts/verify-web-review-browser.mjs`。只使用本機 fixture、攔截外部請求；期望新舊案例均通過，測完停止自啟程序。
- [x] 保存同資料、同尺寸的修改前後截圖與檢查紀錄於儲存庫外。逐項附上八項證據：已存圖釘拖曳、動態比例尺、對話框焦點、新草稿焦點、編輯器密度、資料庫返回狀態、常駐加入、署名不重疊。另附四項連續性證據：相機不重設、收起仍可加點及儲存、無重複頂欄、唯一搜尋入口與固定開關。
- [x] 執行 `git diff --check` 與 `git status --short`，確認無無關變更、圖片、建置產物或真實資料。確認文件、翻譯和發布說明對應實作，記錄未驗證範圍；所有必要項目通過後才按專案規則封存專案版計畫。

### 驗證紀錄

- 基準 9beccd4：確認計畫副本一致；production build 與原有 CDP 25 項通過。1440 × 900 淺色 fixture：Library 進入 Map，取消返回保留兩類草稿與焦點；路線畫布寬 766 px，縮放前後比例尺都顯示 1 km；2 筆地點出現 3 個 marker。截圖保存在儲存庫外（before-library、before-editor、before-zoom、before-place）。

- 導覽與地圖：workspace、historyNavigation、navigationGuard 測試涵蓋舊連結、切換及取消／確認；CDP 完成同頁 query、Back、Forward、登出保護與同 session 更新。1440 × 900 下只有一份搜尋與地圖，畫布由 (386, 0) 開始，1054 × 839。2 筆重疊地點的拖曳命中草稿、捨棄復位；路線比例尺放大兩次從 200 m 變為 50 m，換面板／收合維持 50 m、相對中心偏差 ≤ 1 px，兩張地圖的署名連結均能命中。校正了全域 hover 導致工具按鈕上移 1 px 的問題。
- 已補 Web 狀態、相機、無障礙與表單測試；18 種語言更新工具名稱、快捷鍵和座標欄位。使用說明與應用範圍已更新；一個相容功能及兩項獨立修正各有對應的發布說明。

- 連續性：Chrome DevTools 在 1440 × 900 淺色 production build 上通過 49 項檢查，兩個分頁皆無 runtime exception。鍵盤與滑鼠切換不增加載入或歷史，長清單捲動後工具列位置不變、底列仍貼齊視窗。20 筆同名項目的無障礙連結可區分。搜尋標籤、切換排序與篩選、加入、復原、收合後加點與儲存均保留目標草稿。單元測試涵蓋名稱、備註、路線模式、無結果、不同 ID、重試和過期讀取。
- 寫入與導覽：測過取消切換／重新整理／登出、失敗保留、延遲儲存防重送與送出後編輯、部分載入失敗重試、分享連結建立／複製回饋／停用／重啟、刪除取消及重試。刪除其他項目後路線仍能復原及儲存；刪除所選地點不留可拖曳圖釘或儲存按鈕。所有請求皆為本機合成資料。
- 編輯器與鍵盤：編輯與播放顯示不同控制；AI 設定位於建議路徑內，保留分享、裝置及途經點管理。模擬 WebGL 不可用時，地圖動作停用，座標、手動清單與已存地點加入可用。座標對話框聚焦緯度並限制 Tab，N 和 / 不穿透；Esc 先還原觸發焦點，再停止加點。新增選單、N、new=1 均聚焦最上方名稱，確認對話框關閉後不搶回焦點。
- 驗收：依序執行 `just i18n-check`（18 種語言）、`just web-check`（通過，43 則非阻斷警告）、`just web-test`（383 通過）、`just web-typecheck`、`just web-build` 及本機 CDP 腳本。Java 26 的 `just android-check` 通過。工作樹與 `git diff --check` 已檢查，僅含相關文字變更。對照截圖（library、editor、zoom、place）和 CDP 的長清單、收合、座標、拖曳及新增畫面置於儲存庫外，測試程序已停止。未驗證手機版、正式圖資或外部服務。

## External Handoff

- **專案維護者** — 若日後要發布，另依專案流程授權。交付時附本機檢查紀錄、對照截圖位置及已知限制。合成圖資不能證明正式圖磚服務、真實分享、AI 或實體 Android 指令可用；本次不要求外部操作作為本機計畫的完成條件。
