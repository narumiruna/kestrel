# Kestrel Android：套用低記憶體組合 10110

Created: 2026-12-28
Updated: 2026-12-28

## Goal

將已實測的 `10110` 整合成單一 Android 候選版本：MapLibre 使用 OpenGL ES（A1），收藏清單按需讀取航點（A3），只在 Release 啟用 R8 和資源縮減（A4）。降低地圖、冷啟動與大型 Favorites 清單的記憶體用量，不改圖磚細節、圖示、縮圖偏好、既有資料或模擬定位語意。實機驗收通過才建議採用。

## Context

- 規劃時本機 `narumi/fix/map-foreground-surface` 的 `9e4831f` 已含地圖背景返回修正 F0；與 F0 的 `app/`、`gradle/` 無差異。本機 `origin/main`（`0c02fea`）尚未含 F0，執行基準見下方記錄。F0 避免視窗還不能繪製時附加 MapView，不能把空白地圖的低讀值當成改善。
- 同簽章 Release 在 Android 15 SwiftShader 模擬器、縮圖關閉、無 mock、大庫三對中，F0 → 10110 冷啟動 PSS 取樣峰值中位數為 107.34 → 55.18 MiB，滑動為 105.22 → 50.00 MiB。配對分別省 48.59%、51.90%，**不是實機目標或保證**。缺程序 GPU、Swap PSS 與原生幀時間；背景只比較過 10010 和 10110。另有一次 10110 冷啟動 786 ms，須保留並複測。
- 在相同 OpenGL ES＋R8 下，按需讀取航點讓大庫滑動峰值五對皆較低；小庫只有一對，不能外推。基準和候選都曾在 Map 切回 Favorites 時失去尾端位置。原始滑動崩潰未重現，不能宣稱已修復。

## References

- `AGENTS.md`、`docs/MEMORY.md`、`justfile`：遵守 Java 26、每次命令或工具最多 180 秒、裝置授權及非破壞性檢查規則。
- `docs/plans/android-memory-experiments-plan.md`：使用 F0 後的簽章版本表、共用量測規格、採用規則與未通過項目。這份計畫只整合選定組合；原研究的未完成項目原地保留，不以本次整合取代。
- 對照 F0：`12f0abab977743ea8a6329a94357323bb291f70f`。原型：`6ecf728cee36306282630a3c54e24c6b694dc8ef`，位於本機 `narumi/perf/android-memory-release` 的歷史中。**比較兩棵樹，不直接 cherry-pick 原型提交**：其父版是 10111，單獨套用只會移除 A5；也不要合併整條實驗分支或用原型覆寫較新的量測工具。
- 原型移植範圍：以上述兩個完整 SHA 對照 `app/`、`gradle/libs.versions.toml` 及 `scripts/android_memory/test_summary_queries.py`。原差異共 38 個檔案，已核對來源。審查整合後的實作請以本分支下列 F0 基準為起點，不需取得私有的實驗 APK。
- `scripts/android_memory/README.md`、`fixtures.py`、`sample.py`、`paired.py`、`frames.py`（後四者同目錄）：沿用目前分支的合成資料、數字正規化及採樣規則。若目標分支缺少這些檔案，從 `9e4831f1abad97909c1bd764db90da0843df97ce` 取得對應測試依賴，不倒退到舊工具。工具不負責安裝或匯入資料。
- `docs/android-app-guide.md`、`docs/operations.md` 的 Android release signing、`.github/workflows/release.yml`、`.changenote/README.md`：維持使用者行為、簽章保護及發布說明規則，不變更發布流程。

## Non-Goals

不移除 Material Icons Extended（A2），不降低圖磚細節（A5），不加切換開關、第二套地圖服務、正式版測試入口或常駐量測。沒有 Room migration、DataStore 格式、後端、Web 或帳號協定變更。本文件不授權實作、裝置操作、外部寫入或發布。

## Architecture

以下 Kotlin 路徑相對於 `app/src/main/java/dev/narumi/kestrel/`。

- `core/library/db/LibraryDao.kt`、`LibraryItemRelations.kt` 與 `core/library/LibraryRepository.kt` 分開「清單摘要」、「可見路線預覽」和「完整單筆」。摘要仍用索引計算航點數，不代表資料庫完全不讀航點；目標是不把全庫座標載入 App。
- `feature/favorites/VisibleRoutes.kt` 依可見項目的穩定 ID 找出目前 revision，分批讀取座標計算距離。縮圖關閉仍要算距離，但不保留預覽座標。完整操作由 `FavoriteSelection.kt` 按 ID 讀取最新一筆，不以名稱、列索引或過期預覽代替。
- `gradle/libs.versions.toml` 決定唯一的 MapLibre Native 套件；`app/build.gradle.kts` 控制 Release 縮減。三項分開整合、可獨立還原，最後必須以同一個交付組合重新驗證。

## Plan

### 1. 鎖定基準和移植範圍

- [x] 核對工作樹、實際目標分支、F0 與研究工具的可用性。確認 F0 的繪製前附加、停止時取消 listener、相機與 Surface 測試均在基準；若尚未整合，先以含 F0 的明確基準建立候選，列明對 F0 的依賴，不把 F0 收益計入 10110。基準不明先停下確認。
- [x] 獲准執行後，在目前工作樹建立專用分支，先將本計畫同步至 `docs/plans/android-memory-adoption-plan.md`。儲存庫版用來源 SHA 和相對檔案路徑取代本機附件連結。記錄基準 SHA、tree、工具鏈、版本、簽章和各驗收環境可用性；未取得裝置或帳號時繼續第 2、3 節的獨立本機工作。
- [x] 比對附件雜湊、`git apply --check` 與實際差異。若目標有新變更，逐檔移植並記錄偏離原因，保留較新功能及測試；不強行覆寫。先取得未改基準的測試、畫面與可用建置證據，與候選分開保存。

### 2. 移植三項最佳化

- [x] **A1**：將版本目錄的 MapLibre 模組換成 `org.maplibre.gl:android-sdk-opengl`，維持基準同版（原型 13.8.0）。用 Debug、Release 的 Gradle dependencyInsight 及 APK 內容確認每個 ABI 只有對應的一份 libmaplibre.so。保留 F0、相機、OSM attribution、縮圖共用渲染器與現有快取策略。
- [x] **A3 資料層**：移植 `LibraryEntry`、`LibrarySummary`、摘要與路線點投影、`RoutePreview` 和單筆讀取。核對排序、同名項目、目前 revision、點數、距離及跨日期變更線。以原型 SQL 測試確認大庫只回傳 300 筆摘要，1、3、8 個指定 revision 各只讀 1,000、3,000、8,000 筆幾何資料，Room schema 維持 v2。
- [ ] **A3 畫面**：接通 Favorites、Map 目標選擇器與展開中的啟動設定。可見 revision 去重、每批最多 32 筆，離屏、切頁或停止時取消過期工作；縮圖關閉時預覽只保留距離，開啟時只保留可見幾何。覆蓋同 revision 更新、刪除、載入中、空庫、搜尋、篩選、手動排序、預覽和管理對話框，確認不錯圖、不殘留舊距離、不重查全庫。 **裝置驗證 blocked（H1）；已整合並編譯，見下方證據。**
- [ ] **A3 操作**：驗證連點、切至座標輸入、關閉選擇器和非同步讀取失敗時，只有最後仍有效的選取能套用；已刪除項目顯示本地化訊息，不變更既有預覽或啟動 mock。核對所有語系的 `favorite_unavailable`。 **裝置驗證 blocked（H1）；已整合並編譯，見下方證據。**
- [ ] **清單位置**：對照 `MainActivity.kt` 的 SaveableStateProvider 與 `FavoritesContent.kt` 的載入流程，以相同篩選、排序、第一個可見 ID 與偏移重現切頁返回。先做回歸測試，不以重複名稱判定。若候選造成跳位，修正後重測；若為共有問題，記錄獨立證據，未解決前不把原 A3 位置驗收標為通過，不擴大為導覽重設計。 **裝置驗證 blocked（H1）；已整合並編譯，見下方證據。**
- [x] **A4**：只在 release 設定 `isMinifyEnabled = true`、`isShrinkResources = true`。保留預設優化規則和 `verifyReleaseSigning`。檢查 JNI、Room、序列化和資源載入；只對可重現失敗補精準規則，禁止全域 keep、忽略警告或更改簽章。

### 3. 本機驗證與候選建置

- [x] 移植 `RoutePreviewTest`、`test_summary_queries.py`、`LibrarySummariesTest`、`FavoritesPreviewInteractionTest`，補齊第 2 節的取消、最新 revision、清單位置和縮圖測試。先跑相關 JVM 測試與 `uv run --no-project python -B -m unittest discover -s scripts/android_memory`；核對搜尋、相機、縮圖、幾何與查詢計畫無回歸。
- [ ] 以 Java 26 分次執行 `just android-check`、`just android-lint`、`just android-resource-lint`、`just android-test`、`just android-build`、`./gradlew :app:assembleDebugAndroidTest`、`just android-ui`。編譯 instrumentation 不等於已執行。若再現既有 35/36 參考圖差異，保留失敗結果並用相同工具鏈的乾淨基準在儲存庫外重比，不改參考圖、不自行豁免。 **既有參考圖檢查未通過；另與乾淨基準比對相同。**
- [x] 驗證缺少簽章設定時仍拒絕 Release。在既有本機簽章授權範圍內，以 `just release` 從同一基準分別建置第 4 節的五個版本。依 `docs/operations.md` 用 apksigner 驗證同簽章、同版本及 ABI，逐一記錄來源、實際套件及 APK SHA-256。確認 00000 未縮減，其餘四版有 R8 標記、匹配的 mapping ID 和資源報告；把 mapping 與該次 APK 成對私存。若授權或必要工具不可用，簽章與後續 Release 測試 **blocked（H3）**，不可用 Debug 代替。
- [x] 比對最終來源與原型差異，確認無 A2、A5、實驗開關或額外權限。為第 4 節準備相同基準的對照、空／小／大庫摘要、裝置與版本核對表及匿名記錄格式；不把舊 APK 當成新交付版本的驗收證據。

### 4. 功能與實機採用門檻

- [ ] **Blocked（H1）**：在獲准的拋棄式 Debug 模擬器執行 Room、收藏互動、LibraryLabelsTest 及受 `mapCameraRestore=true` 保護的 MapCameraRestorationTest。以 Room 查詢記錄驗證只讀可見航點、離頁取消、同 ID 更新及快速選取；兩次背景返回後均須有有效 Surface、正確相機且無非預期 mock。
- [ ] **Blocked（H1、H2；需 H3 產物）**：在隔離實機以同簽章 Release 驗證升級、冷啟動、地圖平移縮放、旋轉、縮圖開關、收藏到底及切回、預覽、比較替換、啟動設定、離線恢復。分別記錄首列時間、滑動峰值和離頁保留量，核對收藏與偏好、資料完整性和退出原因。核實實際載入的渲染器，空白地圖不得計為低用量。
- [ ] **Blocked（H1、H2；需 H3 產物）**：以隔離測試資料檢查 R8 後的 Room、DataStore、序列化、登入、同步、遠端控制與播放恢復。分開驗證固定點、Once、Loop、PingPong、暫停、恢復及通知；依 `LocationService.runtimeState` 核對結果，不在真實帳號或使用中的手機執行。
- [ ] **Blocked（H1、H2；需 H3 產物）**：依下列規格做實機 A/B；核對 10110 對 F0 的背景與返回、冷啟動離群值及低可用記憶體下滑動的穩定性。保存所有失敗、缺樣和重測，不把模擬器、Debug 或不同裝置的數字合併。
- [ ] **Blocked（H1、H4）**：準備同一視角與操作的匿名對照證據，核對道路文字、標記、路線、縮圖、相機和可操作性。記錄外部檢視結論及未覆蓋的 GPU／Android 版本，不用 Compose 截圖取代原生地圖驗收。

#### 實機比較規格

| 對照 | 用途 | 主要指標 |
|---|---|---|
| 00000 → 10110 | 最終組合對 F0，直接量測，不相加 | 大庫滑動及冷啟動 PSS，地圖程序 GPU |
| 00110 → 10110 | 只改 A1 | 可見地圖的程序 GPU 峰值 |
| 10010 → 10110 | 只改 A3 | 大庫滑動 PSS 峰值、離頁與背景保留量 |
| 00000 → 00010 | 只改 A4 | 冷啟動 PSS 峰值、啟動時間 |

- 同一實機、OS、ABI、電源、網路、圖磚快取和資料。空庫、小庫（20 地點、5 路線、40 點）、大庫（200 地點、100 路線、10 萬點）分組，核對 `fixtures.describe`。縮圖開關、閒置與播放分組。按原規格冷啟動 5/30 秒、滑動 22 次、切頁五輪、Home 10/90 秒、返回 5/30 秒；另測滑到底及首屏，避免把清單出現後才開始的讀值當成首次載入峰值。
- 每組交替 A/B、B/A 至少三對；方向不一或落在噪音內補至五對。以 `paired.py` 比較有效樣本。分開報告 PSS、GPU、RSS、Swap PSS，不相加。主要指標的配對節省中位數須 ≥ 基準中位數 5%、超過基準兩倍 MAD（中位數絕對偏差），且至少 2/3 或 4/5 同向。保留缺樣為 N/A；原生 p95 幀時間須有實際 Surface 覆蓋，呈現間隔不能代替。
- 其他情境的 PSS 或 GPU 不得可重現地增加超過 5%，啟動時間或原生 p95 幀時間不得惡化超過 10%。缺必要計數器、未解決的跳位、崩潰、ANR、錯圖、黑屏、資料或播放錯誤均阻擋採用。低記憶體終止要對照壓力重測。不得因測不到而降低門檻。

### 5. 收尾

- [ ] 彙整實際交付版本的測試、風險、各項採用決策與回復依據。分開報告「已整合」「已實機驗證」「可採用」。未通過時保留基準，不自行改採其他組合或宣稱整體完成。
- [x] 在 `docs/android-app-guide.md` 說明收藏摘要與縮圖行為，在 `docs/operations.md` 說明如何保存 R8 mapping 及還原堆疊。每項獨立發布影響附 `.changenote/*.md` 的 `kestrel: patch`，不覆用 F0 的說明、不承諾固定百分比。核對文件、指令與最終 diff；不提交圖片、APK、mapping、測試庫、原始紀錄或憑證。

## Execution evidence

### 2026-12-28：基準

- `narumiruna/kestrel` 的 `main` 已到 `3493c7a04e4266584a5ecc230d3c18386ad66da4`，只更新發布中繼資料，未含 F0。從乾淨的 `9e4831f` 建立專用分支 `narumi/perf/android-memory-adoption` 並在新分支重放 F0 和量測工具。原分支不變。新基準 `f1eb981ff3d755766d27a13b3ee2d0253c39e14c`，tree `bbd88978a4f6f25e16d7666a51a0eb20c84f6a6b`；App、工具和原研究計畫與 `9e4831f` 相同。已核對繪製前附加、停止取消、兩次相機恢復及有效 Surface 斷言。
- 來源差異 SHA-256 `485a6569f6e124639cdf6555a3f23603bdee8dea5c6621babe4a6aa62062ef90` 與 F0 → 10110 逐位元組一致，`git apply --check` 通過。所有本輪版本以 0.12.3（25）、Java 26.0.2、AGP 9.5.3、MapLibre 13.8.0 建置。已核對 Release 簽署者符合已發佈身分且不同於 Debug。H1、H2、H4 未取得此次測試條件；未操作手機或模擬器。
- 基準通過 android-check、android-lint、android-resource-lint、android-build、310 項 JVM、15 項主機測試及 instrumentation 編譯。`just android-ui` 使用既有本機參考圖時 35/36 有差異。將此次基準的 render 保存於儲存庫外，與先前乾淨基準相同，另以 Gradle init script 只指向此次基準重比，36/36 通過。未更新本機參考圖。已另建置簽章 00000（103.876 MiB）。

### 2026-12-28：已整合，尚未通過裝置驗收

- 三項分成可獨立還原的提交。A4 保留現有預設規則、消費端規則及簽章檢查，缺少設定時仍拒絕 Release。A1 的 Debug 與 Release 均只解析 OpenGL ES 13.8.0，未引入第二個渲染器。A3 比原型多了離開畫面或切換來源時取消選取、非主執行緒的完整項目轉換，以及清單載入期間的獨立捲動狀態。沒有回移較舊的研究工具。
- 主機 SQL 測試驗證 300 筆摘要與 100,000 點的計數，以及 1、3、8 個指定 revision 的投影和索引。Debug、Release 的 Room 產生碼均維持 v2 和相同 identity hash；摘要不建立 WaypointEntity 或 RouteWithContent。新增的 JVM 測試涵蓋 67 個不重複 revision 分批 32/32/3、切換可見集合時取消舊查詢、無縮圖只留距離、延遲選取及已刪除項目。18 份語系資源均有錯誤訊息。
- 先在改 A3 之前編譯同名列的捲動回歸案例，後續候選也編譯通過。當頁籤恢復後先顯示較短的載入清單時，不讓它量測已保存的捲動狀態。新測試核對第一列 ID 和偏移；尚未在裝置證實原因或結果。另補切換座標、關閉選擇器、讀取失敗後重試及最新 revision 的互動測試。Room、互動與相機測試只編譯，不能以此勾選裝置相關驗收。
- `331c20c99743` 通過 android-check、android-lint、android-resource-lint、android-build、316 項 JVM、16 項主機測試及 assembleDebugAndroidTest。原 `just android-ui` 的失敗集合與基準相同（35/36），以此次 F0 產生的參考圖另驗 36/36 通過，輸出逐檔相同。既有參考圖差異仍未豁免或覆寫。
- 實際簽章產物如下。00000 為 D8，其餘四版為 R8；00110 是從同一 A4 提交套用 A3 的本機 Vulkan 對照。各版用 `just release`，只重導 buildDirectory 至私有位置。已比對五版憑證、套件、權限、版本、APK SHA-256、四個 ABI 的 MapLibre 原生檔與相應 AAR、DEX 標記及 R8 報告。四份 mapping ID 皆與 DEX 匹配，已用 SDK retrace 分別還原合成堆疊。已檢查 JNI、Room、序列化相關產物，不代表實機路徑已通過。

| 位元 | 本機來源 | APK bytes | DEX 解壓 bytes | 簽章 APK SHA-256 |
|---|---|---:|---:|---|
| `00000` | `f1eb981ff3d7` | 108922179 | 56841672 | `0dba53f2354e23b92bdd279c8b18d5cdcabe264bf6447aaedc7e57cb4c44ca61` |
| `00010` | `ee1f44f98ca0` | 55997009 | 4512984 | `3f4dc71abdafae5f2b7acade8f0ba63ce09c46f37fdfc0d8596a09b90fd8884a` |
| `00110` | `de408adcd835` | 56015297 | 4534508 | `9e4f988c544d21ea08d46c219a83259a97c24a37908a1531f1d221eb1b6f8d60` |
| `10010` | `c9060c9f0909` | 48009221 | 4523920 | `8738c15b7c25d102b4aa6dd5c7125d2f574ee51561fe19f03ae1ad84bc6a96f8` |
| `10110` | `331c20c99743` | 48043893 | 4545404 | `724d1da1cb64eabd887c1c6dea08df5ed9d205ace5d089e28e2d2a88ba83d4c3` |

- 最終組合 APK 比 F0 小 55.89%，只代表安裝檔體積。未將過去的模擬器記憶體數字當成本次新版實測。已確認 F0 地圖生命週期、原圖示、圖磚細節、權限及資料格式未變。本次只有 Android 變更、測試、操作說明與四份獨立的 patch 發布說明；未修改原研究計畫。
- 本機私有交接目錄：依來源與雜湊保存簽章 APK 和對應報告，含 index.tsv、fixtures.json、runs.tsv 欄位及 preflight.md，已複驗 34 個檔案的 SHA256SUMS。沒有保存帳號、裝置序號、簽章金鑰或實際收藏。對外發布前另需確認正式產物同次建置的私有 mapping 留存方式。
- **決策：保留 F0 為採用基準。** 尚缺 H1 的拋棄式裝置授權、H1/H2 的隔離 Release 實機與資料、H4 畫面及必要效能證據。未取得前不採用、不發布、不封存本計畫。

## Rollback / Recovery

任一必要門檻失敗即停止採用，保留可重現的基準與匿名證據。按原因分別還原 A4 的 Release 設定、A3 的資料與畫面變更或 A1 的套件，保留 F0、原圖磚細節和縮圖偏好。重新建置、核對簽章及資料，再跑受影響的功能與記憶體對照。子組合不是已驗證的 10110；變更目標須先確認。若已發布，只能另行授權以同簽章、更高 versionCode 的修正版處理，不降版、不清除資料、不解除安裝。

## Completion Checklist

- [x] 核對最終差異只有 F0 基準上的 A1、A3、A4 及必要的測試、文件與發布說明；保留原研究與所有未完成項目。
- [ ] 核對精確提交的本機檢查、簽章、R8 mapping、裝置功能結果和實機配對資料可追溯；基準問題、缺樣和未通過項目均有明確處置。
- [ ] 核對採用門檻與 H1～H4 外部證據。必要證據不足時保持計畫開啟；全部通過後才依儲存庫規則封存本計畫的儲存庫副本，保留本機計畫與附件。

## External Handoff

- **H1｜裝置擁有者** — 指定可反覆安裝同簽章 Release 的獨立測試手機及可執行 connected instrumentation 的拋棄式 Debug 模擬器，分別授權安裝、偏好、背景與 mock 測試。安裝或 instrumentation 可能中斷播放或清除收藏與偏好。原手機的 Debug 與 Release 簽章不同；先前的新 AVD 測試不等於此次授權。
- **H2｜資料與帳號管理者** — 核准隔離合成庫載入與同簽章升級路徑、拋棄式帳號、測試伺服器及同步／遠端指令範圍。未提供前，僅完成不依賴它們的本機測試與準備，不使用正式資料。
- **H3｜簽章與發布維護者** — 沿用已授權的本機建置及驗證範圍；僅在權限失效時由擁有者恢復本機簽章環境，不在對話傳送祕密。正式發布前須確認能私下保存與正式 APK 完全配對的 R8 mapping；不能用本機測試版 mapping 代替。不得公開上傳。
- **H4｜畫面驗收者** — 依相同視角的對照確認地圖可讀性、切頁、滑動及縮圖品質。未確認前不宣稱硬體相容或可發布。推送、開 PR、合併與發布依各自授權另行處理。
