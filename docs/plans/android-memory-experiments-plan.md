# Kestrel Android：實作並實測五種記憶體最佳化方案

Created: 2026-12-27
Updated: 2026-12-27

## Goal

降低開啟地圖、滑動 Favorites 與背景播放時的記憶體峰值和持續用量。A1～A5 每項都要有獨立、可建置的實作和實測結果，不能只依賴套件大小或預估。保留地圖可讀性、收藏功能、相機位置及 mock 播放。最後交付可重現的比較結果與通過驗證的組合；未採用的原型保留版本與原因，不在正式 App 留下五個開關。

## Context

- 起點是 [PR #451](https://github.com/narumiruna/kestrel/pull/451) 的 `cf8b68fcb200f92b01c0f0ed34f5a12fbbfd6722`。它已在畫面停止時銷毀 MapView、停用預取和跨縮放圖磚快取、重用縮圖渲染器，並按 ID 查詢顯示名稱。縮圖預設關閉。這些不是本輪新增收益。
- moto g34 5G、Android 15、縮圖關閉、未播放 mock。在 `ab11465` 的 Debug APK 上，同一程序從前景地圖的 202.5 MiB PSS、115.3 MiB GPU，變成鎖屏 90 秒後的 126.7 MiB PSS、13.6 MiB GPU。後續取樣還涉及系統換頁。這不是版本對照，不能用來計算本輪收益。原本的滑動問題必須在新基準重測。
- PSS 是依共享比例分攤的程序記憶體；GPU、RSS、Swap PSS 與 PSS 分欄呈現，不相加。APK、DEX、單次配置量另列，不當成常駐 RAM。Android 可回收未修改的檔案映射頁面。

## References

- `AGENTS.md`、`docs/MEMORY.md`、`justfile`：依照作業授權、Java 26、測試、Git 和資料保護規則。`docs/plans/archived/android-memory-plan.md` 只作為前次量測方法的參考，不修改舊計畫。
- `gradle/libs.versions.toml`、`app/build.gradle.kts`、`app/proguard-rules.pro`、`docs/operations.md` 的 Android release signing：確認實際版本、依賴與簽章限制。不要拿以前留存的 Release APK 當基準。
- 以下 Kotlin 相對路徑以 `app/src/main/java/dev/narumi/kestrel/` 為根。`core/map/KestrelMap.kt`、`core/map/MapStyle.kt`、`core/map/ThumbnailSnapshot.kt`、`ui/components/MapThumbnail.kt`：保留 MapLibre 生命週期、OSM 標示與取消語意。`ui/components/KestrelIcons.kt`：沿用現有圖示入口。
- `core/library/db/LibraryDao.kt`、`core/library/db/LibraryItemRelations.kt`、`core/library/db/WaypointEntity.kt`、`core/library/LibraryRepository.kt`、`feature/favorites/FavoritesScreen.kt`、`feature/map/MapScreen.kt`、`feature/options/OptionsScreen.kt`：追蹤完整資料的訂閱者與當前 revision。`core/location/LocationService.kt`：以 `runtimeState` 判斷播放狀態。
- [MapLibre 13.8.0 渲染器說明](https://github.com/maplibre/maplibre-native/blob/android-v13.8.0/platform/android/CHANGELOG.md#L236-L241) 與 [圖磚細節 API](https://github.com/maplibre/maplibre-native/blob/android-v13.8.0/platform/android/MapLibreAndroid/src/main/java/org/maplibre/android/maps/MapLibreMap.java#L439-L456)：確認可切換的套件和參數；圖磚數量比例不是 GPU 節省比例。
- [Android 記憶體管理](https://developer.android.com/topic/performance/memory-overview)、[APK Analyzer](https://developer.android.com/studio/command-line/apkanalyzer)、[R8](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization)：用於解讀計數器、檢查 DEX 與設定 Release 最佳化。

## Architecture

採用五份可獨立套用的本機變更，共用一個量測流程。實驗編號依序為 A1、A2、A3、A4、A5；`0` 是基準，`1` 是候選。例如 `10001` 只改渲染器和圖磚細節。以實驗清單和建置產物識別版本，不新增正式設定、環境變數或常駐 profiling 服務。

| ID | 0：基準 | 1：實作 | 主要判斷依據 |
|---|---|---|---|
| A1 | MapLibre Vulkan | 同版 MapLibre OpenGL ES | 地圖與縮圖的程序 GPU 峰值、PSS、畫面與幀時間 |
| A2 | Material Icons Extended | 只打包實際需要的向量圖示 | 冷啟動 PSS、Code PSS、DEX；區分 Debug 和 Release |
| A3 | 清單載入所有航點 | 清單摘要，按需讀取幾何資料 | 大型收藏首屏、滑動 PSS、配置量和查詢數 |
| A4 | 未縮減的已簽章 Release | R8 程式碼最佳化與資源縮減 | 同簽章 Release 的啟動、PSS、功能相容性 |
| A5 | `tileLodZoomShift = 0` | 主地圖使用 `setTileLodZoomShift(-1.0)` | 同視角 GPU 峰值、文字與道路可讀性 |

## Plan

### 1. 固定基準與安全邊界

- [x] 執行前重查 #451、工作樹與相關指引。記錄單一基準 SHA、原始碼樹、SDK、JDK、AGP 及 MapLibre 版本。若基準有新的 Android 變更，重新建置所有對照，不混用舊數據。
- [x] 在獲准實作後，依儲存庫規則先將這份計畫記入 `docs/plans/android-memory-experiments-plan.md`，保持相同編號與狀態，不拆走未完成項目。使用獨立工作分支，不直接更新 #451。
- [x] 先驗證可取得哪些資料：Debug 與 Release 是否可建置、簽章是否相容、能否取得程序 GPU 與原生 Surface 的幀時間、如何在 Release 重放相同收藏。輸出能力表；缺少 H1～H4 時標記相應實測為 blocked，不阻止五項原型開發、主機測試和建置檢查。
- [ ] 定義可重建的合成資料：空庫、20 個地點與 5 條短路線的小庫、200 個地點與 100 條各 1,000 航點路線的大庫。固定種子、ID、同名項目、排序時間、跨日期變更線與重複點。公開生成規則、筆數及摘要雜湊，不複製真實收藏。驗證資料透過授權的測試途徑載入後，Debug 與 Release 的邏輯資料一致。
- [x] 建立唯讀量測工具及輸出格式，先用合成輸入驗證 PID 改變、缺樣、GPU 欄位不存在、程序消失與單位轉換。每次輸出只保留版本、情境、時間、記憶體、幀時間、執行緒數和錯誤分類；不保存位置、帳號、憑證、請求內容或其他 App 資訊。
- [ ] **實機基準分析（受 H1、H2 限制）**：先取得 `00000` 的重複樣本及噪音範圍。用相同滑動步驟檢查有無低記憶體終止、崩潰或渲染器累積；如未重現，記錄「基準未重現」，不宣稱已修復。

### 2. 五個獨立實作與單項驗證

各項均從同一基準開始。先完成原型、對應測試和可重建的差異，再分析實測。實機安裝與操作屬 H1；簽章、測試資料和目視驗收分別見 H2～H4。未取得外部條件時，保留該項實測為 blocked，不以模擬器、APK 大小或推估替代。

#### A1 — 比較 MapLibre 渲染器

- [x] 將 `org.maplibre.gl:android-sdk` 暫換為 `org.maplibre.gl:android-sdk-opengl:13.8.0`，固定相同版本與 ABI。核對 Gradle 解析結果、AAR 及裝置實際載入的渲染器；每個 APK 僅含一種 MapLibre 渲染器，不引入第二套地圖服務。
- [ ] 驗證 `MapView` 重建、相機目標、旋轉、快速切頁、縮圖取消與失敗重試。先跑 `MapCameraStateTest`、`SnapshotSlotTest`、`ThumbnailFrameTest`，另準備原生畫面驗證。保留 #451 的預取、快取與縮圖策略。
- [ ] **實測分析（H1、H4）**：比較 `10000` 與 `00000` 的地圖、連續縮放和縮圖開關情境。列出 GPU、PSS、幀時間、黑屏與驅動錯誤；未驗證的 GPU 型號不推論為同樣結果。

#### A2 — 移除未使用的圖示

- [x] 重新列出 main、測試及預覽的圖示引用，區分 core 和 extended。以基準觀察的 23 個 extended 引用為核對起點，而非固定數量。以同款授權向量資源或 Kotlin `ImageVector` 取代，保留授權、尺寸、色調、RTL 鏡像與無障礙說明。
- [ ] 在沒有 extended 引用後移除依賴，檢查傳遞依賴及 APK 的實際 class 清單。驗證所有涉及的按鈕、設定、播放器、選單和預覽；圖示不得變成空白或遺失。不得提交二進位圖片。
- [ ] **實測分析（H1、H4）**：比較 `01000` 與 `00000` 的冷啟動及切頁 PSS、Code PSS、DEX 與啟動時間。A4 完成且 H3 就緒後，再比較 `01010` 與 `00010`，分辨已開啟 R8 時是否仍有增益。

#### A3 — 按需載入 Favorites 航點

- [x] 加入 Room 清單摘要查詢，保留 `libraryItemId`、種類、名稱、排序欄位、位置或路線設定、`currentRevisionId` 和點數。檢查 SQL 與查詢計畫，不讓清單訂閱展開 `@Relation` 的全部航點；保留完整單筆查詢給預覽、操作與編輯。
- [ ] 針對可見路線分批讀取所需的 `sequence`、經緯度，用現有距離算法計算摘要。縮圖關閉時只保留距離，不保留幾何清單。限制並行及快取容量，依項目與 revision 失效，處理同 revision 資料異動、刪除、快速滑動和延遲結果。不可把首次距離計算變成每列常駐訂閱或每次重組重查整庫。
- [ ] 串接 Favorites、地圖目標選擇器和展開的啟動設定。用 Room 記憶體資料庫、`FavoritesSearchTest`、`LibraryLabelsTest` 及互動測試檢查距離、排序、篩選、同名選取、同步更新、空庫和載入中狀態。用查詢記錄證明冷開的幾何讀取跟可見列數相關，不跟路線總數成正比。優先不變更 schema；若必須持久化摘要，先另行確認 migration、回填與回復方式。
- [ ] **實測分析（H1、H2）**：比較 `00100` 與 `00000` 在三種資料量、縮圖開關下的首屏時間、滑動峰值、查詢數及離開清單後的保留量。確認回到同一列不錯圖、不跳位，點擊時使用最新 revision。

#### A4 — Release 啟用 R8

- [x] 只調整 Release 的程式碼與資源縮減，依 AGP 9.5.3 支援的 DSL 設定；不改 Debug 或既有 `verifyReleaseSigning`。檢查 MapLibre JNI、Room、Kotlin serialization、反射及資源載入的 consumer rules，僅為可重現問題補最小規則，不做整包 keep 或全域忽略警告。
- [x] 準備同版本、同簽章的 Release 建置與驗證流程，記錄 mapping 和資源移除報告的安全保存位置。驗證未提供簽章時仍會拒絕 Release；不得發行未簽章 APK、上傳金鑰或以 Debug 數據代替。
- [ ] **實測分析（H1～H3）**：比較 `00010` 與 `00000` 的已簽章 Release，驗證 `just release` 產物與 `apksigner verify` 結果。比對冷啟動、背景 PSS、升級後的舊資料、地圖、Room、序列化、登入、同步、遠端控制和 mock 恢復。缺乏隔離測試帳號時明列未驗證功能。

#### A5 — 降低主地圖圖磚細節

- [ ] 在 `core/map/KestrelMap.kt` 的每次原生地圖初始化套用 `setTileLodZoomShift(-1.0)`。不改相機 zoom、視口、原始座標、縮圖算法、來源或 attribution。確認在目前 256 px raster 樣式下實際請求的圖磚層級有變化；無效果也要記錄。
- [ ] **實測分析（H1、H4）**：比較 `00001` 與 `00000`、`10001` 與 `10000`。固定城市、郊區、道路與跨日期變更線案例及近中遠視角；對照 GPU、PSS、圖磚數、標籤、道路、標記位置、路線擬合與縮放閃爍。僅用離線測試圖磚或合規的一般瀏覽，不大量抓取公開地圖。不能把理論圖磚減量視為實測結果。

### 背景返回守門：F0

00000 在真機背景返回後出現空白地圖，記憶體低讀值不可採用。先隔離這項共用生命週期問題，保留前述五個原型與原始矩陣，避免將修正算作任何單項收益。

- [x] 排除誤讀：00000 從背景 90 秒及 7 秒返回，中央區域各只剩一色且應用程式的 SurfaceView 圖層為 0。短測中 MapView 與 Vulkan 子 View 仍有 720 × 967 尺寸。切頁再回 Map 可重建畫面和圖層。
- [x] 在獨立分支驗證把原生子 View 附加延到視窗可以繪製，保留同步銷毀、快速停止清理及相機語意，不更換渲染器或改動資料。重測短、長背景，檢查顯示表面、相機、程序及資料完整性。
- [x] 若 F0 可行，所有涉及背景返回的比較用相同 F0 對照並重建實際交付版本，不混入空白地圖樣本。保留未通過項目和 H4 驗收。此處只交付 F0 本機修正版，A1～A5 最終重建另見第 3 節。

### 3. 同機實測與組合比較

- [x] 產生五位元矩陣。已簽章 Release 共 32 組（含 `00000` 和 `11111`），核對無重複或缺項。Debug 的 A4 固定為 0，不重複計入 Release。每組記錄基準、五項變更版本、實際解析結果、APK SHA-256、資格與實測狀態。原型可用獨立修補和本機建置流程組合，不建立 32 套正式 build types。
- [ ] **組合初篩（H1～H4）**：先處理單項及 A1×A5、A2×A4 對照，再涵蓋其餘組合。每組至少一輪地圖、滑動、背景和返回。遇到崩潰、資料風險或不相容簽章即停該組，記錄證據與原因；已知不安全的組合不得強行安裝。未實測的組合不能標成已測。
- [ ] **重複驗證（H1～H4）**：基準、五個單項、兩個交互作用組和最佳候選至少各做三輪有效配對。交替 A/B、B/A 順序；差異落在噪音內或方向不一致時增至五輪。若無法分辨，標記「證據不足」，不以一次最低值定案。
- [ ] **最終驗證（H1～H4）**：移除未採用改動及量測專用程式後，對實際交付的候選重新建置並與相同基準完整重測。以實際組合結果比較，不把各項節省量相加。

#### 共用量測規格

每輪一筆摘要，另保留時間序列。摘要至少包含 `run_id`、實驗編號、基準與候選 SHA、APK 雜湊、建置類型、裝置型號、情境、資料規模、縮圖與播放狀態、採樣數、PSS 峰值、背景 PSS、GPU 峰值、啟動時間、p95 幀時間、退出原因和有效性。結果以 MiB、ms、次數為單位；不得在報告公開裝置序號。

1. 同一部實機、OS、ABI、更新率、亮度、電源、溫度範圍、背景負載與網路條件。記錄 `MemAvailable`、熱狀態與圖磚快取狀態。區分冷程序啟動和暖快取；禁用清除 App 資料製造冷啟動。每次先驗證安裝雜湊及 PID。
2. 每輪固定情境：冷啟動後第 5、30 秒；固定視角的平移與縮放；Favorites 先重放原先兩次上滑，再上下各 10 次；切換 Map、Favorites、Settings 五輪；背景第 10、90 秒及回前景第 5、30 秒。縮圖關閉和開啟分開測。額外測試啟動選擇器、替換比較、離線失敗及恢復。
3. 閒置和 mock 必須分組。完整驗證另跑固定點與長路線播放、暫停、恢復、背景、返回前景，核對 Once、Loop、PingPong 的位置、方向、進度及通知。不得中斷使用者的既有 mock。測試跨程序恢復時，依現有規則判斷暫停狀態，不另改服務語意。
4. 使用同一採樣方式：每秒取輕量的 PID、RSS、程序 GPU、`Snapshotter` 數，固定檢查點以 `dumpsys meminfo --local` 記 PSS、Swap PSS、Code、Java 與 Native Heap。記錄時間戳及採樣開銷；若觀測會改變幀時間，另跑無重型採樣的幀測試。用 `dumpsys activity exit-info` 區分 `LOW_MEMORY`、崩潰、ANR 和安裝造成的重啟。缺失計數器記 `N/A`，不是零。原生地圖幀時間優先取 Perfetto FrameTimeline；不能只看 Compose 的幀數。
5. 每個命令、工具呼叫及量測段不超過 180 秒，長情境拆段並保存檢查點，不靠一個長程序等待整個矩陣。輸出匿名的逐輪資料、配對差異、峰值、中位數、範圍、p95 幀時間、錯誤及缺樣原因。圖檔、trace、APK 和簽章資料不得加入 Git。

#### 採用規則（實驗前固定，非已達成的目標）

- 主要指標：A1、A5 看地圖程序 GPU 峰值；A2、A4 看冷啟動 PSS；A3 看大型 Favorites 滑動 PSS 峰值。資料量、縮圖模式、播放狀態與建置類型分組。每輪取相同位置的穩態值及採樣峰值，再比較配對結果的中位數。
- 預設判準：主要指標下降幅度至少為基準的 5%，且超過基準重複值的兩倍中位數絕對偏差（MAD）；至少三輪中的兩輪或五輪中的四輪同向。主要量測缺失不可視為通過。只縮小 APK 時列為體積改善，不宣稱節省 RAM。
- 守門條件：其他場景 PSS 或 GPU 的可重現增加不得超過 5%，啟動時間及 p95 幀時間不得惡化超過 10%。新增的崩潰、ANR、錯圖、黑屏、資料或播放錯誤均阻擋採用。發生低記憶體終止要對照當時系統壓力並重測，不刪掉失敗樣本。
- A1、A5 需通過原生畫面與可讀性檢查。若較低細節導致無法辨識街名或道路，即使記憶體下降也保留原畫質。若沒有合格組合，交付結果和可重建原型，保留基準行為。

### 4. 整合與交付證據

- [ ] 每個原型先跑受影響的 JVM 測試和 Debug 建置。最終候選以 Java 26 分段執行 `just android-check`、`just android-lint`、`just android-resource-lint`、`just android-test`、`just android-build` 及 `./gradlew :app:assembleDebugAndroidTest`；編譯與實際執行 instrumentation 分開記錄。
- [x] 執行 `just android-ui`，確認基準圖片對應本輪基準。若本機參考圖過時，記錄基準失敗，另用相同工具鏈和乾淨的基準渲染比較；不覆寫使用者參考圖。Compose 預覽不能替代原生地圖驗證。
- [ ] 彙整每個 ID 和組合的實作版本、對照組、實測結果、限制、採用或排除理由及回復方法。把 Debug、已簽章 Release、模擬器及實機證據分欄。對結果明確區分「已實作」「已實測」「已採用」。
- [ ] 只為實際採用的變更同步更新 `docs/android-app-guide.md`、受影響的建置說明和 `.changenote/` 的 `kestrel: patch` 說明。檢查最終 diff 不含臨時開關、測試資料、二進位圖片或祕密。僅有研究結果時不建立占位變更說明。

## Execution evidence

- 2026-12-27：#451 已合併。基準 `0c02fea4dffe25c5539b4f426b4b277ba85095b1`，tree `46639895c9d3e8aeece1f2635b69bf23bce6454b`。相較 #451 head，Android 版號升至 0.12.2 (24)，app/ 內容相同；重新建置，不沿用舊 APK。Java 26.0.2、compile SDK 37.1、target 36、min 29、AGP 9.5.3、MapLibre 13.8.0。工作分支 `narumi/perf/android-memory-experiments`。

### 能力表（基準與安裝前後核對）

| 路徑 | 已核對 | 尚缺 |
|---|---|---|
| Debug | 基準 APK SHA-256 `e0e6f0b895bab26bd19e10f4019cfc296e495e5cfdacd168081ac9a6b679cbe1`，128859112 bytes、DEX 76753632 bytes | moto g34 5G Android 15 現有 0.12.1 (23) 與基準 0.12.2 (24) 雜湊不同；apksigner 已驗證兩者皆為單一簽署者且完整憑證 SHA-256 相符。已覆蓋安裝 00000，核對手機上 APK 雜湊相符。安裝前的資料不算基準樣本。 |
| 程序 | 唯讀查詢可取得 meminfo、RSS、熱狀態、exit-info 及 GPU 表；當下無該 PID 的 GPU 列。Perfetto 列出 android.surfaceflinger.frametimeline | GPU 缺列記 N/A；原生 Surface 歸屬及幀時間須另驗證（H1）。 |
| Release | 初次未設定簽章時 verifyReleaseSigning 按預期拒絕。取得 H3 授權後，已在本機驗證 32 組 Release。 | 簽署者不同於 Debug；升級與實測須使用隔離裝置。 |
| 資料與畫質 | 主機測試用合成資料；已授權的 Debug 實測唯讀使用手機既有收藏。Debug、Release 預定透過隔離帳號同步同一批合成資料、按 ID 和 revision 比對 | H2 前不操作帳號或載入測試資料；H4 前不採用畫質變更。 |

基準的 `just android-ui` 已有 35/36 差異。將此次乾淨基準的 36 張 render 暫存於 repo 外，以 Gradle init script 只替換 validateDebugScreenshotTest 的 referenceImageDir，重跑 36/36 一致。未更新使用者參考圖。

- `scripts/android_memory/`：6 項主機測試通過。另對已安裝的舊版做 2 點唯讀探測，GPU 缺列為 null、無 Snapshotter 為 0；不計入比較。固定的 empty / small / large 共 0 / 25 / 300 筆、0 / 40 / 100000 航點；SHA-256 鎖在 test_memory.py。資料製備已完成，跨版本載入一致性與合成庫實機基準 blocked（H1、H2）。
- 2026-12-27 補驗：原工具用 SQLite `CAST AS REAL` 讀回合成地點後，small、large 因整數表示法不同而誤判雜湊改變。修正 `fixtures.describe` 後三組均維持原 SHA-256，另測 JSON 整數及實際座標變更；15 項主機測試通過。此處只驗證數字正規化，不代表已通過 Room 或雲端匯入驗證。

### 五項原型與驗證結果

五條本機分支 `narumi/perf/memory-a1` 至 `memory-a5` 均直接從 `29597ffffdf57dc32e700a8393e47329471e1cc2` 建立。此共同提交只比基準多計畫和主機工具，無 App 變更。實驗分支不作正式預設；回到 `narumi/perf/android-memory-experiments` 後重建的 Debug 雜湊與基準相同。量測一律用研究主分支上最新版的主機工具，不用各 APK 分支的舊版工具。主機工具說明見 `scripts/android_memory/README.md`。

| ID | 本機 commit | 已核對 | 尚未驗證，未採用 |
|---|---|---|---|
| A1 | `a29da3500752c7109747b09afd174f13b9c9f585` | 13.8.0、四個 ABI 各一份 libmaplibre.so。dependencyInsight 只選 OpenGL 版；arm64 從 AndroidVulkanRendererBackend 換成 eglMakeCurrent、glCreateProgram。相機與縮圖 JVM 測試通過。 | H1、H4：本機已測兩種渲染器與靜止地圖；尚缺更多裝置、平移縮放、縮圖、原生幀時間及畫質。 |
| A2 | `1c942f3f5383f6749f1166aa5c325d88b5e03387` | AndroidX 1.7.8 路徑轉為 Kotlin 向量，23 個 main、1 個僅 screenshot，含 Apache 2.0 授權。尺寸、方向、非空測試通過；debugRuntimeClasspath 無 extended。圖示類別 11400 → 294，DEX 73.20 → 43.30 MiB。 | H1、H4：已核對 R8 的體積差異，尚缺實機按鈕、RTL 驗收及 R8 後記憶體對照。 |
| A3 | `717b08bef6fe1e5d6a72f8df66c1299bab19a7ef` | Room schema 維持 v2。三處列表只收摘要；可見 revision 每批最多 32 個，滑出或停止時取消；關閉縮圖只輸出距離，選取以 ID 重讀單筆。 | H1、H2：Room 和延遲點擊互動測試只編譯；尚無真機查詢記錄、分配量、大庫滑動峰值或同步結果。 |
| A4 | `146585f5c7062d3d28d093258496d80323e72d93` | 僅 Release 啟用 minify 及 resource shrinking。MapLibre JNI 反射、Room 建構子及 serialization 的 consumer rules 已檢查，app 未找到動態 getIdentifier 或 Class.forName，未加 keep 或抑制。 | 已完成 F0 的 16 組 R8 簽章建置。H1、H2：升級、記憶體與功能驗證尚缺。 |
| A5 | `7eb66533ef1edbdedddc21423f48cecba25e3aa2` | 每次初始化主地圖都設 -1.0。相機恢復 instrumentation 新增讀回參數的斷言，未改樣式及縮圖。 | H1、H4：尚未驗證 256 px raster 的請求層級、實際畫質和多視角效能。 |

- A1 基準與 OpenGL AAR 的 SHA-256 分別為 `d6705cb8759117e0ba49cdf1ccbfcbb8810b2f55fa110e11ceb57f742b27beb4` 和 `847e0bc7149254965064440f617c5a9c317dbd899870c8a77fb628ef3190d041`。核對方式：`./gradlew :app:dependencyInsight --configuration debugRuntimeClasspath --dependency org.maplibre.gl:android-sdk`，另檢查 APK 內各 ABI 的檔名及原生符號。
- A3：在該分支根目錄執行 `uv run --no-project python -B -m unittest discover -s scripts/android_memory`（7 項）。其中 test_summary_queries.py 直接取兩段 DAO SQL，在主機 SQLite 記憶體庫執行。摘要回傳 300 列，計數使用 revision_sequence covering index，仍需計數全部 100000 點，但不回傳座標。指定 1、3、8 個 revision 的單次查詢各取 1000、3000、8000 列，依序排列。這不是 Android 程序的記憶體量測。Room 產生碼確認摘要關聯只取 PlaceEntity 和 RouteEntity。
- A4：重建時依 `docs/operations.md` 的簽章流程在授權環境為同版號各組執行 `just release`、`apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk`，核對憑證和 APK SHA-256。下一次建置前將 `app/build/outputs/mapping/release/` 的 mapping.txt、usage.txt 及實際產生的資源報告存入 repo 外權限 0700 的專用目錄，按原始碼 SHA 和 APK 雜湊隔離；缺少的報告標缺失。不存金鑰、憑證內容或 trace 到 Git。00010、01010、11111 已確認未簽章時 guard 仍拒絕。
- 11111（`f399644dc2907e3139a327c56f9b05c8ba9d243f`）是整合驗證分支而非最終採用版本。通過 Java 26 的 android-check、android-lint、android-resource-lint、android-test（313）、android-build、assembleDebugAndroidTest。以基準 render 重比 00000、01000、00100、01010、11111 各 36/36 一致；原本的 android-ui 本機參考圖差異仍在。主機量測工具後續另加冷啟動偵測、退出紀錄去重、配對分析與測試（研究分支共 10 項）。
- **狀態**：共用 F0 後的實機 Debug 16/16 組完成下述範圍的初篩、模擬器 0 組、簽章 Release 建置與靜態核對 32/32、Release 裝置實測 0/32。壓力、原生畫面及採用判斷仍受 H1、H2、H4 限制。A1～A5 均未改為正式預設。只有獨立的地圖背景返回修正附 `.changenote/android-map-resume.md`。

### 2026-12-27 實機 Debug：現有收藏、縮圖關閉、無 mock

- 每次同簽章覆蓋安裝並核對 SHA-256、冷啟動狀態和 PID。從新程序出現起量 30 秒地圖，接著每輪量 30 秒 Favorites（上滑 2 次，再上下各 10 次）。沿用快取。每輪均核對五張表內容、偏好及相機。冷啟動前 1～2 秒的 GPU 缺列須保留為缺樣，不算完整 GPU 測試。
- A3 配對（00000 → 00100，實際順序交替）：滑動 PSS 峰值 MiB，156.10 → 129.35、168.72 → 172.53、180.78 → 166.88、178.91 → 177.47、170.92 → 181.76。五組共 220 次滑動，未重現崩潰。配對降幅中位數 1.44 MiB（0.84%），基準 MAD 8.00 MiB，3/5 同方向，不通過。僅限現有收藏，非 H2 大庫測試。
- 第 13 輪 00000 在背景 10/90 秒 PSS 為 161.38/161.68 MiB。回前景 30 秒 GPU 18.99 MiB 時地圖實際是空白，排除返回數據。另做 7 秒背景也重現。兩次切頁後恢復，未見資料改變。第 11～12 輪是 F0 之前的圖示與基準探測，不混入後續的配對。

### F0：同機修復驗證與 Debug 初篩

- `narumi/fix/map-foreground-surface` 的 `12f0abab977743ea8a6329a94357323bb291f70f`（F0）延到視窗即將繪製才附加 MapView，停止時取消未執行的附加並同步銷毀。未更動背景釋放、圖磚、相機或 mock 規則。7 秒及 90 秒背景返回都有地圖。第 14 輪為提交前同雜湊的短期驗證，原始 candidate 欄位為空，不計入配對。Android instrumentation 增加兩輪重建及 Surface 有效性檢查；只編譯，未執行。使用指南原已說明背景釋放與返回恢復。
- 以下各列都以 F0 為對照。`narumi/perf/android-memory-retest` 留存 15 個候選版本，**分支最新提交不代表推薦組合**。表列 commit 可直接重建，各自通過 Debug 建置、310 個基礎 JVM 測試（含 A2 另加 1、A3 另加 2）及 instrumentation 編譯。版本以 APK SHA-256 識別。原始 JSON 的 F0 代表此處的 00000，其他 F 前綴代表套用修正。cold、scroll、background、return 的 base 欄為專案起點 0c02fea；配對對照使用下列 F0 實測輪次。
- 第 15～40、64～67 輪：30 次冷啟動、30 段各 22 次滑動，計 660 次；其中 26 輪另做 5 次 Map → Favorites → Settings 循環、回 Map、Home 90 秒及返回 30 秒。第 17～20 輪只測前景。26 次返回均有 SurfaceView 圖層且地圖中央不再單色。此檢查只排除已重現的空白畫面，不代表 H4 畫質驗收。沒有驗證滑動實際到達的列。
- 第 41～63 輪另測已顯示的靜止地圖 30 秒。以上 53 輪共 5745 個時間點，PID 沒有在取樣段內改變，熱狀態為 0，最低 MemAvailable 628.48 MiB，Snapshotter 數為 0。冷啟動最初 1～2 個時間點共缺 59 個 GPU 值，30 段皆保留 valid=false，不計為完整 GPU 樣本。PSS 在第 0、5、30 秒均有讀值，僅診斷這些檢查點；GPU 欄只列第 5～30 秒的取樣峰值。滑動、背景、返回及獨立地圖段無缺樣。每輪重新安裝，沿用既有快取，沒有固定其他程序負載或網路。
- 下表每組只列第一次跑完上述前景與背景流程的讀值，不據此直接選最低者。單位 MiB；冷啟動與滑動列 PSS 取樣峰值，背景及返回列指定秒數的 PSS。初篩只改一個因素的 8 組對照中，A1 的 8 組地圖 GPU 都較低，A2 的 8 組冷啟動 PSS 都較低。這些不是同一條件的 8 次重複。

| F0＋位元 | 輪次 | commit 前綴 | 冷啟動 | GPU 5～30 s | 滑動 | 背景 90 s | 返回 30 s | Debug APK SHA-256 |
|---|---:|---|---:|---:|---:|---:|---:|---|
| `00000` | 15 | `12f0abab9777` | 213.80 | 124.76 | 160.37 | 126.13 | 189.76 | `6785bd31c9a91d827b48ca4fc3d12dd412dcf236ab7a49a4acbea96842afbdc4` |
| `00001` | 23 | `91d09db576a1` | 214.13 | 124.76 | 172.93 | 130.36 | 187.26 | `f3b80969983e293dbbd66c33f636358fff2cd4c7412189a96d9f226b5e57cbd0` |
| `00100` | 25 | `93de95ece728` | 213.18 | 124.76 | 148.58 | 124.86 | 177.48 | `6847f5888d1858ea013c97c2dd0b4d1fc70d2d0e1ae8e4deb4c45f542f48f420` |
| `00101` | 28 | `2499295b2424` | 210.87 | 124.76 | 180.14 | 137.64 | 184.08 | `90db07b9b05199febb5f1ee7fa83468d3ffbfd7b3a8dbd8c02a6a2eea6b198c9` |
| `01000` | 16 | `97d169413185` | 182.67 | 124.76 | 144.50 | 137.46 | 174.36 | `e13d9dd050f2eb2529bad90cb0a983acb330c3b77c8824f902bb341464910814` |
| `01001` | 29 | `cc1abfd90c0e` | 179.66 | 124.76 | 142.44 | 118.59 | 153.69 | `061ddd707963eb7acb095b18c307dfd52d0584a9f55c3c65bcfd6d42dd1cc115` |
| `01100` | 30 | `cac895a06375` | 181.26 | 124.76 | 151.17 | 140.12 | 193.41 | `ea4701bc998bc07a5dfa4fe3b162448a93472c1c65896fbdaf4af651da79f86b` |
| `01101` | 31 | `0b1bb1b33446` | 180.25 | 124.76 | 153.96 | 123.63 | 179.55 | `cb3fa5aaba8c0f3f5a8aafb3443928821cee1224fc668a9290fbb7834cd5fbcb` |
| `10000` | 21 | `dbbfe0a03500` | 190.88 | 51.36 | 167.62 | 164.78 | 199.72 | `63a341bdc51e065bf913354b321c8e2107a65346e3774341c40fd15c5ce35bb3` |
| `10001` | 24 | `f6db7bb26664` | 189.42 | 51.05 | 173.36 | 126.79 | 153.74 | `62e12f8e30830236e161177813427fad2427ce8168be239daf890ef80eee9b2b` |
| `10100` | 32 | `41a33ee9c92a` | 192.90 | 52.27 | 146.78 | 112.65 | 148.92 | `2e083e0b365599c46d6816c7a45f6a7a011a3efa5ab1153c4770a8883e776dcc` |
| `10101` | 33 | `39877317de80` | 195.63 | 50.43 | 172.97 | 158.48 | 189.65 | `a541f047d286a6655ad3ddb96a6e4f294888f177038c48631889ca3563ad818e` |
| `11000` | 26 | `9b3dabc85511` | 158.58 | 51.80 | 139.98 | 128.46 | 163.96 | `1da67d8bf4c127a6daffc4b2314ae882324bc911ef9641f962b9e5128b719d5a` |
| `11001` | 34 | `e41f3a41a23c` | 166.45 | 50.73 | 119.50 | 111.68 | 143.21 | `f7a2cb31442635ff7c38eff16eda6ef2116d61df00e45543751972b609087b61` |
| `11100` | 35 | `a1811b51b42d` | 159.06 | 51.51 | 139.95 | 119.81 | 155.68 | `35ca4b19d57f6dc925e63052a880bd6df2d470c7a0ce880d708a76cf4a428be0` |
| `11101` | 36 | `f52de142b2b7` | 158.58 | 50.64 | 145.97 | 133.05 | 165.46 | `875724dc591bdd55e5ed20d62e9f32e84de6764ee9ebc53703de0739454603e3` |

### 配對結果及決策

配對記為「基準輪次 / 候選輪次」，實際次序依輪次遞增，交替先測兩者。節省為每對基準減候選的中位數，百分比除以基準中位數，並非兩欄中位數直接相減。各建置分組，不合併 PSS、RSS、GPU 或 Swap PSS。

1. **A1、A5**：先以導覽、SurfaceView 和地圖區域色數確認顯示，再每秒量程序 GPU 30 秒。每段 31/31 個讀值。五輪依序用 45、46、55、56、63 為 F0，共用同輪對照。A1（44、47、54、57、62）實際為 MapLibreGLSurfaceView；GPU 峰值中位數從 124.76 降到 51.70 MiB（5/5，降 58.56%）。A5（43、48、53、58、61）搭配 Vulkan 五輪都為 124.76。A1＋A5（42、49、52、59、60）為 50.66；相對單用 A1 配對只省 0.93 MiB（1.81%），不達 5%。保留原細節。未直接檢查請求層級。
2. **A2**：15/16、18/17、19/20。冷啟動 PSS 檢查點峰值中位數 210.66 → 176.65 MiB，配對省 32.35（15.36%，3/3，基準 MAD 1.78），第 5 秒 Code PSS 配對省 31.55。滑動峰值配對省 15.88（9.76%，3/3）。啟動時間配對增加 56 ms。背景僅一對，90 秒 PSS 從 126.13 到 137.46，須再確認。未證實 Release 效果。
3. **A3**：修正前五對見上文。F0 初篩 8 組中只有 4 組滑動峰值較低。現有庫證據不足，未推論大型庫。**A4** 只影響 Release，沒有裝置樣本。
4. **A1＋A2**（`9b3dabc85511f402f5902cbd273444e3601adbd3`）優先進入後續驗證，未採用為預設。獨立地圖配對 45/41、46/50、55/51，GPU 峰值中位數 124.76 → 51.77 MiB，配對省 72.99（58.50%，3/3）。以下其他情境配對 27/26、37/38、40/39，因背景方向不一致，增測 64/65、67/66。完整保留第 67 輪偏低的基準。單位 MiB，時間用 ms。

| 指標 | 基準中位數 | 候選中位數 | 配對節省中位數 | 基準 MAD | 較低 |
|---|---:|---:|---:|---:|---:|
| 冷啟動 PSS 檢查點峰值 | 216.06 | 162.15 | 53.32（24.68%） | 5.33 | 5/5 |
| 第 5 秒 Code PSS | 101.80 | 57.34 | 42.19 | 1.01 | 5/5 |
| 空閒地圖第 30 秒 PSS | 203.54 | 148.59 | 56.12 | 2.11 | 4/5 |
| 冷啟動 RSS 取樣峰值 | 255.73 | 206.39 | 50.45 | 1.80 | 5/5 |
| 第 5 秒 Swap PSS | 0.98 | 1.10 | −0.09 | 0.24 | 2/5 |
| Favorites 滑動 PSS 取樣峰值 | 182.07 | 140.61 | 41.46（22.77%） | 2.38 | 4/5 |
| 背景第 90 秒 PSS | 126.26 | 131.22 | 5.99（4.74%） | 8.18 | 3/5 |
| 返回第 30 秒 PSS | 173.46 | 167.75 | 30.20 | 6.94 | 4/5 |
| 返回期間 GPU 取樣峰值 | 120.68 | 46.84 | 73.91 | 0.08 | 5/5 |
| 冷啟動 TotalTime（ms） | 1874 | 1921 | −43 | 32 | 2/5 |

- 冷啟動 PSS 配對節省範圍 21.43～62.09，滑動 −10.55～54.45。背景 90 秒配對節省 5.99、−23.20、17.18、19.74、−7.53；未超過兩倍 MAD，兩對增加超過 5%，不能排除回歸。啟動時間配對中位數增加 2.29%，其中一對增加 297 ms。原生幀時間 p95 缺失，沒有通過完整守門條件。
- 本機私有結果保留 165 段原始序列和 43 筆啟動時間，另有 segments.tsv、comparisons.json 和 SHA256SUMS；未上傳。包含第 13 輪空白地圖的無效返回，不重新標記原始計數器。修正前後 43 段合計 946 次滑動，基準和候選均未重現滑動崩潰，**不宣稱已修復原始滑動問題**。最後以 F0 收尾，已核對手機 APK 與重建 APK 一致、五張收藏表及偏好與備份相同、相機未變，沒有啟動 mock。
- 未完成：隔離庫和帳號、縮圖開啟與播放、平移縮放、失敗恢復、原生幀時間、畫質及簽章 Release 裝置實測。F0 以外的版本僅供比較。H1、H2、H4 與最終驗證保持開啟，不發布實驗版本。

### 補測：Favorites 切回 Map

- [x] 在 F0 及 A1＋A2 的同一視角，重建並核對候選 APK。候選 `9b3dabc` 通過 android-check、android-lint、android-resource-lint、311 項 JVM 測試、Debug 建置、instrumentation 編譯和 10 項主機測試。用同工具鏈乾淨基準重比 Compose 畫面 36/36 一致；未取代 H4 或原本有差異的本機參考圖。
- [x] 先核對原生圖層來源。F0 的 Perfetto FrameTimeline 探測沒有對應地圖 BLAST 圖層的實際 buffer 幀；其中一次確認帶有 SurfaceView 名稱的是交易。不要用 Compose 或交易事件充當地圖幀時間。
- [x] 用同一手機和未移動的相機，交替配對重開 App，先暖機，再各切回 Map 五次。只讀每次新建的 Kestrel SurfaceView BLAST 圖層的 SurfaceFlinger 實際呈現時間。每對比較兩版各自合併五次切回的相鄰呈現間隔 p95（nearest rank）；不跨切頁計算，不捨棄長間隔，另報最長間隔及樣本數。三對方向不一致或落於噪音內則補到五對。只作切頁診斷，不當成平移、縮放或 GPU 渲染耗時。自動更新率不改設定。
- [x] 核對穩定後地圖中央區的像素差異，只在記憶體內比對，不留影像。結束時檢查 F0、收藏、相機與偏好。H4 仍需在隔離環境驗收。

2026-12-27，moto g34 5G、Android 15、Debug、縮圖關閉、沒有 mock。只比較 F0 與 A1＋A2。每對兩版各做同簽章覆蓋安裝並冷開，順序為候選先、基準先、候選先。每次先返回一次做 Perfetto 暖機：六次都能取得 App 事件，皆無精確符合原生地圖圖層的實際 buffer 幀。暖機和量測分開，沒有儲存 trace。另五次各停留 Favorites 約 1 秒，回 Map 約 3.5 秒後讀取新圖層。期間不跑 meminfo。

| 配對 | F0 間隔數 | A1＋A2 間隔數 | F0 p95（ms） | A1＋A2 p95（ms） | F0 最長（ms） | A1＋A2 最長（ms） |
|---|---:|---:|---:|---:|---:|---:|
| 1 | 190 | 273 | 11.659 | 11.470 | 188.891 | 22.231 |
| 2 | 247 | 273 | 11.589 | 11.442 | 199.966 | 22.231 |
| 3 | 243 | 274 | 11.638 | 11.455 | 189.258 | 22.245 |

- 以 `scripts/android_memory/frames.py` 讀取每次新建的同一 BLAST 圖層，拒絕時間倒序、未呈現、樣本不足和可能覆蓋的環形緩衝區。F0 合計 680 個間隔，候選 820 個。p95 配對少 0.184 ms（1.58%，3/3，基準 MAD 0.020 ms）。F0 15/15 次切回各有一段超過 100 ms，候選 0/15。這是畫面呈現間隔，不含第一幀前的等待時間。兩版的出幀數不同，靜止地圖可能不用持續更新；不能據此斷言省下同等載入時間、判定卡頓原因或通過完整幀時間驗收。
- 地圖中央同一個 440 × 560 區域，切頁前後各版內 RGB 相同；每對跨版 RGB 單通道平均絕對差 0.037（0～255），沒有像素任一通道差值超過 20。沒有保留截圖。只涵蓋這個視角。另在 F0 的 JVM 測試源集暫時加入候選兩個向量原始檔，以別名匯入 AndroidX 1.7.8 原圖示；23 個正式及 1 個預覽圖示的尺寸、viewport、鏡像、路徑節點、填色及描邊等檢查 24/24 通過。這是額外比對，並非候選的 311 項測試之一。
- 三對均核對 APK 雜湊、相機、五張收藏表和偏好，最後確認安裝的是 F0。只保存匿名時間間隔、統計及雜湊至本機私有目錄。這次 Debug 補測當時未設定簽章，後續授權的 Release 建置另列於下方。

### 既有安裝的滑動探測（非 00000、非 A/B）

2026-12-27，moto g34 5G、Android 15、0.12.1 Debug（23），APK SHA-256 `5c918b0c275152edcec0fcd767d3a9104d6a6662aab3c75dac47e94257c10ddb`。熱啟動進入 Favorites，沿用原設定及庫，不抽取或改寫收藏。每輪先上滑兩次，再上滑與下滑各十次。各 30 秒、每秒取樣，PSS 每五秒一次。單位為 MiB。

| 輪次 | PSS 起始 / 取樣峰值 / 結束 | GPU 峰值 | RSS 峰值 | 最低 MemAvailable |
|---|---|---:|---:|---:|
| 1 | 103.08 / 115.23 / 115.23 | 38.03 | 147.98 | 693.21 |
| 2 | 112.48 / 115.74 / 115.67 | 38.29 | 148.86 | 702.18 |
| 3 | 115.67 / 116.95 / 113.11 | 38.29 | 151.14 | 699.13 |

共 66 次滑動，三輪各自 PID 均未變，均未重現崩潰。93 個樣本無缺失、Snapshotter 數皆為 0，PSS 取樣峰值中位數 115.74 MiB。未驗證每次滑動的列位置、原生幀時間或其他記憶體壓力下的行為。三輪是同一安裝的連續操作，不是三次獨立冷啟動，不能計算候選收益。

### 矩陣：32 組可合成，16 組不同的 Debug 建置

此表是加入 F0 **之前**的原型，沿用上述基準及五個獨立提交。不是簽章產物表。加入 F0 的 Release 提交與雜湊另見下一節，Release 裝置樣本均為 0（H1、H2）；「—」表示無此建置記錄或 A4 不影響 Debug。A1=1 對應 OpenGL，否則 Vulkan；A2=1 為 core 加必要向量（APK 中 294 個 AndroidX icon classes），否則 extended（11400）。Debug 每列均已編譯 instrumentation，JVM 無失敗或跳過。表內位元為字串，保留前導零。

| 位元 | 合成 Git tree | 本機 commit 前綴 | Debug JVM | APK / DEX bytes | Debug APK SHA-256 |
|---|---|---|---:|---:|---|
| `00000` | `303f203a9f1ccea7e4d7351ea6a7ff44cd3cca13` | `29597ffffdf5` | 310 | 128859112 / 76753632 | `e0e6f0b895bab26bd19e10f4019cfc296e495e5cfdacd168081ac9a6b679cbe1` |
| `00001` | `35a08fa590765b779810909831b5d55cdf3d1b32` | `7eb66533ef1e` | 310 | 128859112 / 76753696 | `ef1e97540121908cec5ef5d9d8c4bcd5f977c6f2dd22c0527d2e73715d681f7c` |
| `00010` | `25f7f826f071dc2290d1769f51994170da4a7599` | `146585f5c706` | — | — | — |
| `00011` | `33905fc4fb92c11fa86189841ee0b4e1e3ed15ff` | — | — | — | — |
| `00100` | `56e0115fa881a754e07ac6c7449227078f9e6fe4` | `717b08bef6fe` | 312 | 128910164 / 76807228 | `e81f2ea98d04c3510cd38f567ec48a95c9883859a4c4e1f876006597c47503a3` |
| `00101` | `511c040ffe356d855f154f9d66a464c106ccc52b` | `a790e1e92e30` | 312 | 128910164 / 76807292 | `da7b0dcca26b4fac3fc95a71214756938aa819adca4c8b5e2b6aa798b4a59305` |
| `00110` | `4732f29756c2a53e8e2092f9ab065d41c2680ba6` | — | — | — | — |
| `00111` | `660ee0a2fd9887d8ddfe6b79c741f7bea9ebebd7` | — | — | — | — |
| `01000` | `f5006efaafb1b32e52a8a4f385e01e1c427ae37f` | `1c942f3f5383` | 311 | 97504119 / 45398932 | `7c4a876d4aa8f983f6d4833174cbab0d0099d04256b49fe3b2def12990f1dc4a` |
| `01001` | `3858248766320c7ef2c4feda9b386582cd4fab28` | `f39cf08d7241` | 311 | 97504119 / 45398996 | `70a712c34033b8405dc2c5d6a61c36c062487ae13fd031ad4262205326457ba9` |
| `01010` | `9e7cc1182c247e5d18555b4cdd2d42302fca12c6` | `cc7d191f143d` | — | — | — |
| `01011` | `bf76617e4b138cb7d521e199fdd8379b769e76b0` | — | — | — | — |
| `01100` | `ab1e026e7c735b4fd2c45e5aa6a0b5f8018bbf2c` | `266934607810` | 313 | 97571555 / 45452500 | `bb538e9d3bb66a9cdeee1f918527fa1507d5365dcab30b9e30fb678ad6628797` |
| `01101` | `704dadea951679a226480bf97728c492dabcc124` | `2ab7106215e7` | 313 | 97571555 / 45452564 | `8ee0f2fe4da0a79a44a84d0c4d2752c3bee6f3358ce0a03f65c6fc14037034f4` |
| `01110` | `303510a5f90112567cef74069c256df98f66d19f` | — | — | — | — |
| `01111` | `853ecb3ca52f14ff774f4d46c8d0e8fe15e8aad6` | — | — | — | — |
| `10000` | `c552ea23744ad160e6443605a37cae577a2b7b09` | `a29da3500752` | 310 | 120904096 / 76779716 | `ebd369bd2d74d21486f76e9ab46b7e4c8be5f10e14758295d69bc26012bfa577` |
| `10001` | `e401998464c632f6b625845448125bfe8b66d486` | `0f011c719756` | 310 | 120904096 / 76779780 | `1d8976b8099cb73e0de99301647ed047fcf25a1f8d7b0d828a7dce1932a7e803` |
| `10010` | `c2105e4e64e6a70b0abee17b29bd398ba9af5386` | — | — | — | — |
| `10011` | `8f60d8a59b5531350c047ba42d8c18ad65479a31` | — | — | — | — |
| `10100` | `df6bc3f5bf18593d583f2d9b1bc9689d867ffed7` | `f04fe7583301` | 312 | 120955148 / 76833312 | `f9b4be48abad7904db95e78b1c26b6fcc0dfec1a9e8d216c830d1dcda9d49903` |
| `10101` | `32afd0157b91f7083f38847a296af421f0923551` | `d4c1bdfaac13` | 312 | 120955148 / 76833376 | `20aee6f97c6de0367f2bdeefd513c16a205592fe321a0f1d1d34980b9eda0b3a` |
| `10110` | `4312421a35e1665cd4d63d580db689fa9f80c309` | — | — | — | — |
| `10111` | `30af4e4c791f86c143a27cb7c65f79e87a69d3ce` | — | — | — | — |
| `11000` | `a6c05fe0b8da844ce380ac0c5373fa8680a52f1a` | `6a3070dea626` | 311 | 89549099 / 45424772 | `c0c7709fc3d1d12a2705fba3ea3862da17163ba24a18727b384c2bf5acfc6a84` |
| `11001` | `5541880608a4d0defc5bc2d060037667923d888a` | `1a323c425e01` | 311 | 89549099 / 45424836 | `fd9ad8b516c145a42a996ab55bbb9ffcb17371bf84997ef32649fac203b97914` |
| `11010` | `be7ef7e7b589ae46f7acf2fd1794262b0a0f1a86` | — | — | — | — |
| `11011` | `65cba53f54b1d1459d510d4754fa0b9d33e9cdc2` | — | — | — | — |
| `11100` | `951dee1d1d3b0141b75084ed5c8a8296a314409e` | `05dc7438e083` | 313 | 89600151 / 45478340 | `5237dee0642aa658aed7e54e41ce4c4d81e6f3930e61eda15aaf3e868c9ade75` |
| `11101` | `18b12b1000ce7ebaea06a0eb421934eeb7c354ac` | `7b523112a774` | 313 | 89600151 / 45478404 | `83db2ba5ebd774e1ef365cd2f44d2c3c8f899da554c20ea32c0c3ce1d518beaf` |
| `11110` | `befc10e965db1bd0f68be5ff7ce1c923224c7515` | — | — | — | — |
| `11111` | `06f938522ac895893190bc3f452cba687c831a35` | `f399644dc290` | — | — | — |

重建時先確認工作樹乾淨。從共用提交按 A1 到 A5 順序只合入為 1 的提交。主機驗證用各自獨立的暫存 Git index，以 `git read-tree` 載入共用提交，對每項 `git diff <共同提交> <單項提交>` 的輸出執行 `git apply --cached --3way`，以 `git write-tree` 核對 32 個唯一 tree。未建立其他工作樹。已有本機 commit 的組合可直接核對 `git rev-parse <commit>^{tree}`。在相應版本上執行 `./gradlew :app:testDebugUnitTest :app:packageDebug --rerun :app:assembleDebug :app:assembleDebugAndroidTest`。強制重做 package 避免增量 ZIP 殘留空間影響體積。以當次 APK 雜湊為準，重建後須重新核對，不假定跨環境位元相同。

### F0：本機簽章 Release 32/32，裝置測試 0/32

2026-12-27 獲准使用本機既有簽章，僅限建置與驗證。未操作手機、上傳、推送或發布。以下是加入 F0 的實際建置，不是前表的修正前原型。每組皆為 `dev.narumi.kestrel` 0.12.2（24），min SDK 29、target SDK 36、非 debuggable。這些比較產物不是可發行版本。

- A4=0 使用上方 F0 Debug 初篩表相同的 16 個原始碼版本。A4=1 保存在本機分支 `narumi/perf/android-memory-release` 的 16 個提交中。每個 A4 配對的完整 Git 差異都只有 `app/build.gradle.kts` 中與原 A4 一致的 minify 和 resource shrinking 設定。依位元選取 commit，不以分支最後一筆代表推薦版本。
- 先在沒有簽章變數的環境解析 Release 相依套件及 Compose mapping 依賴；初次離線缺少 navigationevent-android 1.1.0、compose-group-mapping 2.5.0，補齊後重跑。使用 Java 26 和 `just release`，透過 just 的 gradle 變數加入 `--offline --no-configuration-cache --no-build-cache --no-scan --no-daemon` 和本機 Gradle init script。該 script 只將各專案的 buildDirectory 指到獨立私有目錄並檢查路徑，不改簽章或最佳化規則。原有 Release APK 的 SHA-256 未改變。
- 每組均通過 `verifyReleaseSigning`、`apksigner verify --verbose --print-certs` 和 APK ZIP 完整性檢查。再驗證保存的 32 件產物：皆為單一相同 v2 簽署者，符合本機 Release 憑證及 `assetlinks.json`，不同於 Debug。以 `aapt2 dump badging` 確認版本及 SDK。四個 ABI 的 libmaplibre.so 與各自的 13.8.0 AAR 一致；A1=1 為 OpenGL ES，否則 Vulkan。APK 內 AndroidX 圖示版本 1.7.8，只有 A2=0 含 extended 版本標記。
- 16 組 R8 的 DEX 均有 R8 標記，pg-map-id 與同次 mapping.txt 配對；另 16 組為 D8。每個 R8 組的 DEX 和 resources.arsc 都比對照小。32 組均在 DEX 找到 MainActivity、LocationService、KestrelDatabase_Impl 及 MapLibre NativeMapView，R8 對照表中這四個類別均保留原名。這不是 JNI、反射、Room 或序列化的執行期測試。
- 本機私有目錄以 `<commit>/<APK SHA-256>/` 隔離 app-release.apk、manifest.json 和各 R8 組的 mapping.txt、usage.txt、resources.txt、configuration.txt、seeds.txt。另有 index.tsv（完整 commit、Git tree 與產物路徑）和已複驗的 SHA256SUMS。這些檔案都不進 Git。
- 未縮減 F0 為 103.876 MiB，單開 R8 為 53.403 MiB，OpenGL ES＋R8 為 45.785 MiB。OpenGL ES＋精簡圖示＋R8 為 45.789 MiB，比 F0 縮小 55.92%，但比 OpenGL ES＋R8 多 3555 bytes。A2 在未啟用 R8 的八對中各減少約 21 MiB；啟用 R8 後則介於增加 3555 bytes 和減少 12833 bytes 之間。**不能把 APK 或 DEX 縮減視為節省同等 RAM。**
- 後續優先實測 00000 / 00010、00010 / 01010、00010 / 10010 及 10010 / 11010，分離 R8、渲染器與圖示的影響。仍須執行其餘矩陣和原定驗收。未取得獨立裝置與測試資料授權前，不將 Release 安裝到使用中的 Debug 手機。

| F0＋位元 | 本機 commit 前綴 | APK bytes | DEX 解壓 bytes | DEX 數 | 簽章 Release APK SHA-256 |
|---|---|---:|---:|---:|---|
| `00000` | `12f0abab9777` | 108922179 | 56841672 | 4 | `1d6e17d54f9f73766ddcc0d4958dbc8590a346f2a5759686b8d0e098c541d08d` |
| `00001` | `91d09db576a1` | 108922179 | 56841700 | 4 | `82bceef640cb640c587867c0c27713ab7c944917e25a5bd847f48bd81a05f851` |
| `00010` | `e8bc88c75982` | 55997009 | 4512984 | 1 | `b1fb660027591e8ba4cb45586a4530783e165ba84d41cbd20500f1b2b33c5c0c` |
| `00011` | `d2cf14bcd062` | 55997009 | 4513120 | 1 | `369a10aed918c9418f84d1d86cd25b6d65ca59d4d4f13a3cdffadf5a02ef6506` |
| `00100` | `93de95ece728` | 108956847 | 56877904 | 4 | `32b9b1a08578a42910efb1d679c278de46b7700aa16eaba76bb635f4a653e980` |
| `00101` | `2499295b2424` | 108956847 | 56878076 | 4 | `c2b4a9d06a8a27b342427b37758aee163fce736405124724b1d53d773ba03509` |
| `00110` | `5a19389a47c5` | 56015297 | 4533856 | 1 | `f87863a0ebf7a1b3b09bd95a54822db362ed95e5d40f5de57d1345c19a9de10c` |
| `00111` | `c4c855c70cdf` | 56015297 | 4533992 | 1 | `02a8c538c03654a1d5998c03228291b745235bca0f29a91e68d16be83d61c670` |
| `01000` | `97d169413185` | 86807272 | 34731240 | 3 | `d58396d17c6cff42e4dd7ab790e80f9f72b6ec1e1954b3bda38d62ac36954c95` |
| `01001` | `cc1abfd90c0e` | 86807272 | 34731256 | 3 | `7650df2569442b7e6c8f59b6b108f01d274f5400069f3599ed6e1ff836bc8c9d` |
| `01010` | `61fa0b151942` | 55984176 | 4508056 | 1 | `8f4569f61229aa47af2e3265140e10531a75b3435ac8350a50175d63e632d651` |
| `01011` | `8e63222f9d43` | 55984176 | 4508192 | 1 | `6f041052779a7a6fb3d32df2538e510d4ba7e7b0d03b8f752b0e452e3098d849` |
| `01100` | `cac895a06375` | 86841940 | 34766036 | 3 | `94d24f50a15c4dd7243ae15535b324f3cd8fee65d2816a595601de2a991172c7` |
| `01101` | `0b1bb1b33446` | 86841940 | 34766048 | 3 | `f1716b77392037bcff1ff51de9674d5b0dc66c34cf86089e1557962efbf3727e` |
| `01110` | `6da3bfad7d42` | 56018848 | 4528760 | 1 | `4c76763662324ea5f96260b3fb33f1099361c87424106c2370c279919cc2408e` |
| `01111` | `7dad0941ff43` | 56018848 | 4528896 | 1 | `d37a4cb2f8e4df7c09d606cdfb0b055d7ce41b5fea7940a17e78dd3bd0e903b1` |
| `10000` | `dbbfe0a03500` | 100950775 | 56862988 | 4 | `7405ab8f0053f2a1795a99abe32fdf04692c83204ee5f1bce50539a38e0e3cfe` |
| `10001` | `f6db7bb26664` | 100950775 | 56863016 | 4 | `74fd69b7eb563adb6dd700e8a2ff66d2abc858f9d3acd972a96a4e195bab455a` |
| `10010` | `f85e7ba747ee` | 48009221 | 4523920 | 1 | `e72e9fe0ec36de1cec89f9d1e3c7f6d131f05f06b563f68ab0f3f537f6ee827c` |
| `10011` | `ca438a957549` | 48009221 | 4524056 | 1 | `2532a0db83bc7e6097f32fc5c038ec8e871a9844d282fbdbce32630aff1d1814` |
| `10100` | `41a33ee9c92a` | 100985443 | 56900312 | 4 | `658639cc10128cb960f01b85c6281e1160f946f2f33c5f1d7155aeebc3367dff` |
| `10101` | `39877317de80` | 100985443 | 56900596 | 4 | `c0fed0d77bb5db2c8005495b25445ddbd3292993ce613bf79bc0e1027a5d6c65` |
| `10110` | `6ecf728cee36` | 48043893 | 4544708 | 1 | `f003e3f84f17a27aec125ab02b5f4070c9fc87dbb088302cfddbf82c3b96aabf` |
| `10111` | `44e3463afb36` | 48043893 | 4544844 | 1 | `2e02ad723e40d8755b859f901a45fafe3f0dd07b0cb9b8ff1978aa374ec6b5c6` |
| `11000` | `9b3dabc85511` | 78852256 | 34753160 | 3 | `c1be78907530dbe35417e3557205096defa185d4bd1825956d49edfa9523109d` |
| `11001` | `e41f3a41a23c` | 78852256 | 34753172 | 3 | `1cfe9dd051d357c3a8bc711bdf385ecfd4e7596c60a30fc8ac3ee23111b9c440` |
| `11010` | `3de8f3dc73ca` | 48012776 | 4519032 | 1 | `8e033aceb817825047295cd096bd4584cd6864f3e6cee402d9fd2b7d665061fa` |
| `11011` | `cc398acf20da` | 48012776 | 4519172 | 1 | `7bc23fcd64dce7ffdda630fe5a9862341867f01dc34625324544ae19ec7f9dda` |
| `11100` | `a1811b51b42d` | 78886924 | 34787956 | 3 | `16ba27b9014f5c1b9a729b7fd27411ab0ce2c17ba6045111365e5afc70a184b8` |
| `11101` | `f52de142b2b7` | 78886924 | 34787968 | 3 | `d4a117682204dece7db3fa9e07e99563a4966d070b655d0c2a53e34187680529` |
| `11110` | `e310cdd40473` | 48031064 | 4539636 | 1 | `b91ee322b3c7d7616320afd1533fee9443769c485dba2aa0fb2edaed0d709a5a` |
| `11111` | `a0f6256110be` | 48031064 | 4539776 | 1 | `635f8ba75961d4d64f0c0eaaa552322226647bd85214c7a77bcbebbdecbe7979` |

## Rollback / Recovery

發生資料遺失風險、簽章不符、非預期 mock、崩潰、持續黑屏或無法回復相機時，立即停止該組測試並保留匿名證據。分別撤回 A1 套件、A2 圖示替換、A3 查詢、A4 縮減設定或 A5 細節參數，重建先前通過的組合後重測。不得以解除安裝、重設資料或降低簽章要求排除故障。實機恢復舊版、資料及原設定須另有授權，先核對相同簽章、可升級路徑與備份，再核對收藏數、偏好及服務狀態。若已發布，使用符合版本規則的修正版，不強制降版。

## Completion Checklist

- [ ] 核對 A1～A5 都有可重建的獨立實作、測試和實機比較，不把未採用解讀成未實作。
- [x] 核對 32 組清單及實際覆蓋數，逐一列出缺樣、失敗與重測；有未完成的必要比較時保持計畫開啟。
- [ ] 核對最終組合或保留基準的決策符合預先訂定的門檻，沒有把單一裝置、背景換頁或 APK 體積當成通用改善證據。
- [ ] 核對回歸測試、資料相容性、畫面、效能、文件和回復證據；註明外部驗證的實際完成範圍，未完成不得宣稱可發布。

## External Handoff

- **H1 進度（2026-12-27）**：已同意在連接的 moto g34 5G 上反覆覆蓋安裝同簽章 Debug、操作畫面及量測。未授權清除、解除安裝、降版、mock、connected instrumentation 或復原資料。擁有者已授權備份收藏和偏好到本機，不上傳。已驗證私有目錄中的 Room 主檔、WAL、SHM 和 DataStore 與裝置前後 SHA-256 一致；在暫存副本上核對 SQLite integrity_check、foreign_key_check 和版本，並檢查偏好檔結構。16 組 Debug APK 均已核對簽署者與表列雜湊。未見執行中的 LocationService；啟動模式 Last、遠端控制及縮圖關閉。已完成 00000 覆蓋安裝；安裝前後五張收藏內容表與偏好一致。擁有者已啟用充電保持喚醒。實測使用現有庫、不操作 mock、不更改縮圖偏好。
- **H1｜裝置擁有者** — 指定可反覆安裝的測試機與測試窗口，確認允許的安裝、畫面操作、鎖屏、縮圖切換、模擬定位及還原範圍。優先使用專用裝置；安裝可能中斷 mock，重裝或 connected instrumentation 可能清空收藏、偏好與播放狀態。主力機未確認可驗證的完整備份和明確同意前，不執行；只備份 DataStore 不包含 Room 收藏。`MapCameraRestorationTest` 另需獲准的拋棄式模擬器與 `mapCameraRestore=true`，不可繞過保護。
- **H2｜測試資料與帳號管理者** — 授權在隔離環境載入可重建資料、使用拋棄式帳號及執行必要的同步、遠端指令和恢復測試。若無授權，僅準備本機合成資料與 fake；不寫入正式環境，不在報告放入實際位置或帳號內容。
- **H3｜已完成本機簽章（2026-12-27）** — 擁有者授權使用既有 Release keystore 與 Keychain，限本機建置及驗證。已保存並核對 32 組，未授權安裝、上傳或發布。不可在對話傳送金鑰或密碼。Debug 與 Release 簽章不同，實測須另經 H1、H2 在隔離環境進行。
- **H4｜畫面驗收者** — 以相同位置和縮放的對照畫面確認文字、道路、圖示、路線對齊與操作流暢度。主觀畫質未確認前不採用會降低品質的方案。計畫本身不授權推送、開 PR、合併、部署或發布。
