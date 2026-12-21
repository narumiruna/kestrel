# Kestrel Android：以地圖為主的三分頁體驗

Created: 2026-12-21
Updated: 2026-12-21

## Goal

讓使用者在地圖上選點、預覽、播放與取代模擬，在收藏快速找到地點或路線，在設定用短名稱查值、打開面板了解效果。切到其他分頁時，仍能看見並控制正在執行的模擬。落實已選定的 16 項設計，不把未選方案做成 App 開關。

## Context

決策來源為使用者貼回的完整清單，優先於原型評分。以下即為可獨立使用的規格，不依賴暫存伺服器、瀏覽器選擇或示例資料。基準為 Kestrel `37e1460`；下列 Kotlin 路徑以 `app/src/main/java/dev/narumi/kestrel/` 為根。

| 範圍 | 確認的設計 | 現況與差異 |
|---|---|---|
| 主畫面 | A1 地圖優先；B1 晴空藍；C1 地圖在左；D1 底部迷你播放器 | `MainActivity.kt` 已依地圖、收藏、設定排列，但 `PlaybackStatusBar` 在其他分頁內容上方。`ui/theme/Theme.kt` 已提供固定藍色及深淺主題。保留順序，調整層次及播放器位置。 |
| 收藏 | E1 縮圖清單；F2 類型優先；G1 整列預覽 | `FavoritesToolbar.kt` 常駐搜尋欄；`FavoritesScreen.kt` 以獨立按鈕預覽、編輯。改成單一縮圖清單，常駐類型與排序，按需搜尋；列與更多選單分工。 |
| 設定 | H1 依任務分組；I3 短名稱＋數值；J1 底部面板；K1 逐筆寫明結果；L1 常用組合；M1 各自顯示狀態 | `OptionsScreen.kt` 包含語言在內共七項，現分成這部裝置、連線服務兩區。改成三個任務群組。選擇 I3，而非以問題或完整說明取代所有標題；風險和操作結果仍須在決定前可見。 |
| 地圖流程 | N3 分開輸入來源；O1 摘要開面板；P3 雙圖核對 | `MapScreen.kt` 的 `GoToSheet` 同時顯示輸入欄和收藏；預覽設定原位展開，播放時另有控制卡；`ConfirmReplaceMockDialog` 只列文字。改成分來源、共用一個設定入口、確認時補兩張圖。 |

## Non-Goals

- 原範圍限 Android 介面、相關測試、翻譯、文件及發布說明。PR #429 的跨平台主色測試發現差異後，經同意僅同步 Web 的淺色與深色主色，並驗證系統及手動選色。不變更其他 Web 樣式、Backend、Room schema、DataStore 格式、雲端協定、定位演算法或權限要求。
- 不新增第四個分頁、第二個地圖後端、批量圖磚下載、位置歷史或背景預載。不要移植原型的示例帳號、30 倍速、區域限制、比較工具或問卷。
- 不把選擇方案視為執行、部署、裝置操作或結清既有工作流程計畫的授權。

## Architecture

- `MainActivity` 持有導覽、跨頁操作與回覆；`LocationService.runtimeState` 決定 Idle、Single、Route 及暫停狀態。`RuntimeState.Route` 有 `playbackId`，沒有收藏名稱或每秒進度。只顯示有可靠來源的資料，不以位置反查同名收藏、不用 UI 計時器推測狀態。
- `feature/map` 分開保存草稿、已確認的執行狀態與待回覆操作。選收藏、地圖連結或座標只產生預覽。確認取代才送出一次既有操作；不得 `stop()` 後立即重新啟動。啟動時指定的收藏地點仍按既有規則自動模擬，與手動點收藏不同。
- `core/library` 以 `libraryItemId` 和航點 `sequence` 識別內容；`feature/favorites` 只擁有呈現與暫存篩選。E1 和 P3 共用唯讀縮圖，不為每列建立互動式 `MapView`。沿用 MapLibre Native 及 `core/map/MapStyle.kt` 的圖源和署名規則。
- `feature/options` 負責設定面板、草稿與操作回饋。保留既有 Preferences、登入、同步、衝突處理及遠端授權的來源與提交時機。不要把敏感輸入放進可還原的畫面狀態、測試輸出或日誌。

## Plan

### 1. 執行前基準與共用前置工作

- [x] 取得實作授權後，先依儲存庫規則將本計畫登錄在 `docs/plans/android-map-first-workflows-plan.md`，保留此檔追蹤進度；核對兩處的 Goal、Plan、Completion Checklist 與 16 個 ID 相符，不改寫或結清既有計畫。
- [x] 建立基準紀錄：確認 Java 26、Android SDK、`justfile`、現有測試及本機截圖參考的可用性；記下起始 commit、失敗項與原因。先用非破壞性檢查區分基準問題和新回歸。沒有參考圖時按 X1 處理，不用更新圖檔讓差異消失。
- [x] 建立共用測試資料：空清單、同名但不同 ID 的點與路線、亂序航點、1,000 航點、長名稱、同步中與失敗、播放中與暫停。以對照表標出各案例預期的可見動作、儲存次數及服務指令次數；後續階段共用。
- [x] 驗證 E1／P3 的靜態地圖可行性：先核對鎖定版 MapLibre Native 13.8.0 的快照能力、圖源使用限制、署名、離線及取消方式。用本機測試圖源或替身驗證點位與路線取景、不共用錯圖、離屏取消和有限記憶體。允許時只要求可見項目；若無合規途徑，記錄證據並按 X2 處理，不能把永久佔位圖算成完成。其他分頁與文字流程可並行。
- [x] 盤點 D1、A1、P3 的資料來源。列出地點座標、路線航點、路長、速度、模式、暫停、名稱及進度哪些可安全取得；驗證沒有可靠名稱時可用「路線 · 12 個航點」等明確描述。進度必須來自可對應本次播放的資料，否則省略無依據的百分比並記錄差異，不擴大服務契約。

### 2. 全域體驗與地圖骨架（A1、B1、C1、D1）

- [x] 調整 `ui/theme` 與共用元件，B1 採白底、藍色主要動作、柔和圓角、淺色選取底與細分隔線。沿用 Material 3 語意色與系統深色模式，不硬鎖淺色。以深淺兩組樣本驗證一般文字對比至少 4.5:1、重要圖示及選取狀態至少 3:1，不能只靠顏色辨識。
- [x] 保留 C1 的 `HOME → FAVORITES → SETTINGS` 順序及文字標籤。小螢幕地圖在左，寬螢幕沿用自適應導覽。加入切頁、草稿保留、返回鍵先關閉暫時面板再回地圖的測試；不新增中央凸起地圖鍵或重複入口。
- [x] 精簡 A1 的 `MapWorkspace`、`MapSheet` 和 `MapPlaybackControls`：保留設定引導、選擇目標、定位、預覽或執行摘要及一個主要動作。復原、儲存、清除與隨機產生仍可找到。以準備中、空白、單點、路線、播放、暫停及取代預覽檢查主動作；緊湊模式不常駐完整設定，600 dp 起保留側面板，地圖標誌與署名不被遮住。
- [x] 將 D1 `PlaybackStatusBar` 固定在收藏與設定的內容下方、導覽列上方，不覆蓋最後一列。單點可返回地圖及停止；路線另可暫停或繼續。測試 Idle 和地圖頁無重複播放器、跨頁狀態一致、忙碌時防重送、錯誤可讀、鍵盤出現後仍能操作。

### 3. 收藏查找與管理（E1、F2、G1）

- [x] 完成前置驗證後，實作 E1／P3 共用縮圖。按幾何內容、尺寸與樣式區分結果，路線按順序取景，點位保留標記。以捲動換列、同名異址、同 ID 更新、取消後舊結果回傳及離線案例驗證；失敗仍有清楚的地點或路線摘要，無額外位置持久化。
- [x] 在 `FavoritesContent.kt`、`FavoritesScreen.kt` 呈現一列一筆的縮圖、名稱與類型摘要。驗證同名項目可由座標、路長或航點分辨，不改成大型圖卡或分離的地點／路線分頁。
- [x] 將 F2 的全部／地點／路線、排序與搜尋入口留在第一層；點放大鏡才展開輸入。驗證「路線 → 最近 → 信義」、收合／清空搜尋、不匹配時重設及結果數。保留 `sortedFor` 的手動、`lastUsedAt`、語系名稱排序與穩定 ID，禁止收合後留下看不見的篩選文字。
- [x] 更新 `FavoriteActionPresentation.kt` 和列事件：G1 點整列只預覽，更多選單獨立提供編輯、改名、符合條件的手動移動與刪除。用事件計數驗證選單不觸發預覽，預覽不送定位命令，刪除需確認且說明同步與啟動收藏影響，取消或失敗不提前修改顯示值。

### 4. 設定與選項用途（H1、I3、J1、K1、L1、M1）

- [x] 在 `OptionsScreen.kt` 依 H1 排出七個可直接到達的項目：**地圖與啟動**（開啟應用程式時、地圖連結）、**路線播放**（隨機路線、路線復原）、**偏好與連線**（語言、雲端同步、網頁遠端控制）。以順序測試確認無遺漏、重複或新增分類子頁。
- [x] 套用 I3：清單只用短名稱與真實目前值，例如「路線復原 · 5 秒」。J1 面板先說效果，再給選項，例如「意外中斷後，最多重播 5 秒」。驗證清單不改成問句或長篇說明；錯誤、未登入、啟動自動模擬和遠端授權等重要後果不能藏在省略符號後。
- [x] 以 J1 取代原位展開。每次只開一個可捲動的 Material 3 底部面板，草稿與已儲存值分離。驗證修改路線復原為 1 秒後取消仍是原值，重做並成功儲存才更新，失敗可重試。保留 1／5／15 秒與 1–60 秒自訂、下次啟動或復原才生效；返回、外部關閉、旋轉和鍵盤不會意外提交。
- [x] 在 J1 面板保留語言切換、地圖連結系統設定及測試入口。依既有 `AppLanguage.select` 和系統動作語意處理，不把測試連結當作直接啟動。以語系重建與從系統設定返回的案例，核對摘要和當前模擬未被誤改。
- [x] 在 `LocalSettingsCards.kt` 的 K1 選擇器逐筆寫「自動開始模擬此地點」或「只預覽路線，不會播放」。測試未選不得儲存、不預選第一筆、同名不同 ID、刪除後退回上次地圖；儲存本身不啟動。核對 `applyStartupItem` 的地點自動啟動與路線只預覽行為不變。
- [x] 為 L1 提供原型的短程（10 點 × 20 m）、街區（20 點 × 50 m）、長程（100 點 × 500 m）。只填入草稿，可再修改，預估長度用 `(點數 − 1) × 間距`。測試街區為 950 m，範圍仍是 2–1,000 點及 1–10,000 m。普通儲存保留上次使用值的優先權；另測「使用建議值」需明確儲存才重設，不把長程按鈕誤接成重設。
- [x] 以 M1 分開顯示雲端同步與網頁遠端控制兩列。使用替身驗證未登入、同步成功／失敗與重試、衝突、遠端開啟確認、取消、關閉失敗及登出保護；同步成功不代表已授權。保留登入方式、QR／OIDC 回返與既有狀態處理，不把兩者合併成一個開關或單一帳號卡。

### 5. 選目標、播放與取代（N3、O1、P3）

- [x] 將 `GoToSheet` 變成 N3 同一面板內的「收藏／座標」兩種來源。先顯示收藏，可篩選、搜尋、查看全部；座標沿用 `parseCoordInput` 與支援的 Maps 網址。驗證切換保留本次輸入、無效值不能預覽、有效值與外部連結只更新草稿，不會中止正在執行的模擬。
- [x] 將 O1 速度與模式濃縮成可點的一列，開啟共用面板。保留 5／10／15／20 km/h、非預設目前速度和 `Once`／`Loop`／`PingPong`。明確區分「預覽設定」及「播放設定」：前者只改草稿，後者用當前 `playbackId` 送出更新，確認前顯示服務值。測試暫停、舊 ID、失敗與保留進度，不能重新起跑或改寫原收藏。
- [x] 以 P3 雙圖核對取代純文字確認。兩個區塊分別標示「目前／取代後」，並列出座標或路線摘要、模式與速度。共用 E1 縮圖，確認按鈕不依賴載圖成功。驗證單點與路線的四種交叉組合、同名路線、相同路徑不同參數、離線及大字情境，兩區資料不得互換。
- [x] 驗證 P3 返回只關確認、取消預覽只清草稿；原播放或暫停狀態不變。若確認期間執行項目或草稿已變，先刷新比較再允許確認。雙擊只能送出一次取代、零次前置停止；失敗不得顯示假成功，按服務回覆顯示仍有效的狀態及修正方式。

### 6. 整合驗證與交付

- [x] 擴充 `app/src/test/` 的 `PlaybackStatusBarTest`、`FavoritesSearchTest`、`FavoriteActionPresentationTest`、`OptionsPresentationTest`、`MapWorkflowPresentationTest`、`MapRenderReconciliationTest` 與 `LiveRouteSettingsTest` 等相關測試。驗證操作順序、狀態、穩定 ID、回覆失敗和替身事件數；不得為通過而刪除原有安全斷言。
- [x] 更新 `app/src/androidTest/` 的 `WorkflowInteractionTest`、兩組 Favorites 互動測試及 `LiveRouteSettingsInteractionTest`。覆蓋跨頁播放 → 整列預覽 → 取消 → 雙圖確認，及設定草稿、焦點還原、鍵盤、TalkBack 語意和 48 dp 觸控區。以 `./gradlew :app:assembleDebugAndroidTest` 驗證編譯；裝置執行另見 X3，不能以編譯代替。
- [x] 用 `app/src/screenshotTest/` 及固定縮圖替身產生可重現的前後對照。至少涵蓋 320／360／412 dp 直向、短橫向、600／840 dp、深淺色及 1.0／1.3／2.0 倍字級的代表組合。檢查播放器不遮最後一列、雙圖能捲到確認、設定長字不截斷關鍵後果。證據存於儲存庫外，記錄未驗證的原生地圖行為。
- [x] 更新 `app/src/main/res/values*/` 的對應字串、複數、格式化參數和可存取標籤，涵蓋既有語系。逐一核對 `README.md`、`docs/android-app-guide.md` 的入口、位置、步驟與副作用；每個獨立且影響發布的變更附 `.changenote/*.md`，相容新功能用 `kestrel` minor，純修正用 patch。
- [x] 準備可交接的四題首次點選檢查：減少中斷後重播（路線復原）、開啟時只看收藏路線（開啟應用程式時）、讓網頁停止模擬（網頁遠端控制）、首次隨機路線每段 50 m（隨機路線）。提供不含答案的題卡及分開的答案表；先核對每個正確入口及面板的後果說明，主觀可理解性另見 X4。

## Completion Checklist

- [x] 比對 16 個決策 ID 與實作、測試和證據路徑。所有保留項目須有回歸檢查，原型示例值不得取代正式設定；無未解決的執行狀態、資料完整性或操作風險。
- [x] 在 Java 26 下逐條執行 `just android-check`、`just android-lint`、`just android-resource-lint`、`just android-test`、`just android-build`，記錄各自結果。每次呼叫至多 180 秒，逾時拆成可觀察步驟，不將未跑完視為通過。
- [x] 執行 `just android-ui`，記錄基準來源、差異與結果。若參考圖缺失或需覆寫，依 X1 保持此項未完成；不得自行執行 `just android-ui-update` 或把相同輸出直接當作驗收依據。
- [x] 核對互動測試編譯結果、外部證據目錄及 X1–X4 的適用狀態。清楚區分 JVM、截圖、原生執行與使用者理解，不把瀏覽器原型當作 Compose 已驗證。
- [x] 執行 `git diff --check`、`git status --short`、`git diff --cached --name-only`；驗證沒有圖片二進位檔被暫存、沒有產生檔或無關工作區變更。只在受影響工作完成且必要關卡通過或取得例外後，依專案規則處理計畫歸檔及保留未結交接。

## Verification evidence

- 2026-12-21：從 `main` 與 `origin/main` 同一基準 `37e1460` 建立分支，核對登錄副本逐字一致。Java 26.0.2、Android SDK、Just 可用。原始 `just android-test` 通過；`just android-ui` 產生 31 張圖，31 項皆缺本機參考，適用 X1。未產生或覆寫基準。
- A1／D1／P3：`RuntimeState.Single.point` 有座標；`Route` 有順序航點、速度、模式、暫停及播放 ID，可從航點計算路長；沒有可信名稱或每秒進度。顯示座標或路線資訊，不估算百分比或回查名稱。
- E1／P3：核對 13.8.0 AAR 的 `MapSnapshotter.Options`、`start`、`cancel`、`MapSnapshot`；`HttpIdentifier` 提供 package/version，`HttpRequestImpl` 放入 User-Agent。依 [OSM 圖磚政策](https://operations.osmfoundation.org/policies/tiles/) 僅使用畫面上需要的圖磚，沿用原生 HTTP 快取、標示來源。

### 本機實作與測試對照

已勾選的是程式碼、測試案例、文件及可在主機完成的檢查。下表的互動次數是驗收預期，不是實機觀察。JVM 與 Compose 截圖使用固定測資，Android 互動案例只編譯，尚未執行 X3。

| ID／共用案例 | 預期結果 | 儲存／定位指令 | 驗證位置 |
| --- | --- | --- | --- |
| A1、B1、C1、D1：空白、單點、播放與暫停 | 地圖優先；切頁保留草稿，其他兩頁底部可控制當前模擬。 | 切頁 0／0；暫停、繼續、停止各 1 次指令 | `MainActivity.kt`、`MapSheet.kt`、`ThemeContrastTest`、`AppNavigationTest`、`AppShellInteractionTest`、`MapPanelInteractionTest`、`PlaybackStatusBarTest`、`PlaybackOperationsTest` |
| E1、F2、G1：空清單、重名、長名稱、亂序與 1,000 點路線 | 搜尋可收合、篩選保留；縮圖依座標與順序；離屏取消，離線保留幾何。 | 預覽只更新最近使用記錄，定位 0；編輯成功 1／0 | `FavoritesLibrary`、`FavoritesContent.kt`、`ThumbnailFrameTest`、`FavoritesSearchTest`、`FavoriteActionPresentationTest`、兩組 Favorites 互動測試 |
| H1、I3、J1、K1、L1：七列、儲存失敗、同名啟動收藏、街區 | 清單顯示已儲存值，面板顯示效果。點自動開始、路線只預覽；街區 950 m。 | 取消 0／0；儲存 1／0；啟動地點 1 次定位、路線 0 | `OptionsScreen.kt`、`LocalSettingsCards.kt`、`OptionsPresentationTest`、`OptionsDraftInteractionTest`、`WorkflowInteractionTest`、`applyStartupItem` |
| M1：同步中、失敗、重試、衝突、遠端停用失敗 | 同步與授權分列，狀態不互相覆蓋；停用失敗不登出。 | 取消不送出；重試每次 1 個請求，定位 0 | `OptionsConnectionTest`、`OptionsConnectionInteractionTest`，使用替身 |
| N3、O1、P3：兩個輸入來源、非預設速度、四種新舊目標組合 | 核對雙圖及文字，目標變更需重看；草稿、進行中與已確認播放分離。 | 預覽或返回 0 次定位；確認 1 次取代、0 次預先停止 | `MapTargetInteractionTest`、`MapReplacementInteractionTest`、`MapWorkflowPresentationTest`、`MapRenderReconciliationTest`、`LiveRouteSettingsTest`、`LiveRouteSettingsInteractionTest` |

- `app/src/test/`：主機執行 297 個 JVM 測試，無失敗或跳過。新增字串 18 個語系各 22 個 key，XML 與格式參數核對一致。已更新 README、Android guide 及四則 minor 變更說明。
- X2：使用既有 MapLibre Native 快照與圖源，單邊不超過 512 px，同時最多兩張；畫面不可見或生命週期停止時取消工作。不以固定幾何替身宣稱真實圖磚已驗證。X3 仍需隔離裝置授權。
- X4：[任務卡](../../android-first-click-tasks.md)和[觀察表](../../android-first-click-observer.md)已分開，可與清單入口及面板效果核對；未進行受試者觀察。

### 主機驗證與未完成項目

- 地圖與迷你播放器共用 `PlaybackOperations`，不以切頁重啟逾時計時。JVM 測試涵蓋取代後切頁、暫停、還原、忽略前一筆回覆、只清除已確認且未被編輯的草稿。比較畫面針對暫停路線說明取消不會恢復播放。
- 已核對 16 個 ID 和上表的實作及回歸案例。未移植原型播放倍率或測試帳號。圖磚請求可能顯示地圖區域，已在 Android guide 說明。
- Java 26：逐條執行 `just android-check`、`just android-lint`、`just android-resource-lint`、`just android-test`、`just android-build`、`./gradlew :app:assembleDebugAndroidTest` 均通過。Android Lint 為 0 errors、108 warnings、2 hints。後者 APK 編譯不代表裝置測試通過。
- 已在儲存庫外保留 31 張原畫面、36 張新畫面，以及前後對照與四頁總覽。檢閱 320／360／412 dp、短橫向、600／840 dp、深淺色及 1.0／1.3／2.0 倍字級範例；修正短橫向排序、面板預覽。檢查版面分配與捲動容器，保留最後一列與雙圖確認的捲動測試，實際手勢和原生地圖仍屬 X3。
- **X1 已完成（2026-12-21）**：`cdf03e9` 初次比對因缺少本機參考圖而失敗。取得明確同意後，以 `just android-ui-update` 建立 36 張本機基準，再獨立執行 `just android-ui`：36 項通過，零失敗、錯誤或跳過。基準、重新渲染結果與先前提供的 36 張預覽逐檔一致。這是新版本的回歸基準，不是與改版前截圖相同的證明。
- `git diff --check`、`git status --short`、`git diff --cached --name-only` 已核對；`app/src/screenshotTestDebug/reference/` 的 36 張圖片均由 Git 忽略，不隨提交分發。專案計畫已歸檔，原生裝置驗證與首次使用者觀察仍見 X3、X4。

### PR #429：Web 主色相容性修正

- `workspacePalette.test.ts` 在原提交重現 Web 與 Android 主色不一致。同步 `--kestrel-primary`（淺色 `#2359d2`、深色 `#adc9ff`），並移除跟隨系統深色時優先套用的舊橘色按鈕樣式。
- Node.js 22 的 366 個 Web 測試通過，含系統深色及手動主題的主色與對比檢查。以 Chrome DevTools 載入實際樣式表測試路線表單按鈕，系統淺色、深色及兩種手動覆寫均符合預期；文字對比為 6.12:1 和 7.84:1。

## External Handoff

- **X1 · 專案維護者（本機基準已核准並通過）** — Prerequisite: 本機沒有合適的 Compose 參考圖，或本次預期變更需覆寫原圖。Action: 提供可用的本機基準，或檢閱外部差異後明確同意建立／更新指定基準。Expected result: 可在本機重新執行截圖驗證。Unverified behavior: 未有基準前無法證明視覺回歸已排除。Release restriction: 不將缺失或未核准的基準當作通過，圖片不得加入 Git。
- **X2 · 地圖維護者（僅在前置驗證無法通過時）** — Prerequisite: 現有樣式、圖源使用條件或 SDK 無法安全產生兩種縮圖。Action: 確認可用的 MapLibre 靜態呈現方式與署名，或明確核准調整規格。Expected result: E1 與 P3 共用同一個合規方案。Unverified behavior: 真實底圖、離線、資源占用。Release restriction: 未解決時兩項保留未完成，不接其他地圖服務。
- **X3 · Android 測試負責人** — Prerequisite: 明確批准指定的可拋棄測試目標；安裝及 connected instrumentation 可能清除收藏、偏好與模擬狀態，不用主力手機，須保留資料時先確認備份。Action: 在已批准的隔離目標執行互動測試，核對原生 MapLibre、返回鍵、輸入法、TalkBack、通知和跨頁控制。Expected result: 提供裝置、版本與通過／失敗證據。Unverified behavior: 未執行的裝置行為及真實帳號往返。Release restriction: 未授權不操作裝置或線上帳號，不宣稱原生端已通過。
- **X4 · 產品／UX（可選）** — Prerequisite: 需要判斷首次使用者是否真的看懂短標籤。Action: 用四題題卡觀察第一個點選、誤解及是否能在提交前說出效果。Expected result: 分題記錄實際觀察，尤其是地點自動啟動與遠端授權。Unverified behavior: 沒有觀察資料時只可稱設計假設。Release restriction: 不新增主觀簽核關卡，不據此擅自改選 I1 或 I2。
