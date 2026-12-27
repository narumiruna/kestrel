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

- [ ] 將 `org.maplibre.gl:android-sdk` 暫換為 `org.maplibre.gl:android-sdk-opengl:13.8.0`，固定相同版本與 ABI。核對 Gradle 解析結果、AAR 及裝置實際載入的渲染器；每個 APK 僅含一種 MapLibre 渲染器，不引入第二套地圖服務。
- [ ] 驗證 `MapView` 重建、相機目標、旋轉、快速切頁、縮圖取消與失敗重試。先跑 `MapCameraStateTest`、`SnapshotSlotTest`、`ThumbnailFrameTest`，另準備原生畫面驗證。保留 #451 的預取、快取與縮圖策略。
- [ ] **實測分析（H1、H4）**：比較 `10000` 與 `00000` 的地圖、連續縮放和縮圖開關情境。列出 GPU、PSS、幀時間、黑屏與驅動錯誤；未驗證的 GPU 型號不推論為同樣結果。

#### A2 — 移除未使用的圖示

- [ ] 重新列出 main、測試及預覽的圖示引用，區分 core 和 extended。以基準觀察的 23 個 extended 引用為核對起點，而非固定數量。以同款授權向量資源或 Kotlin `ImageVector` 取代，保留授權、尺寸、色調、RTL 鏡像與無障礙說明。
- [ ] 在沒有 extended 引用後移除依賴，檢查傳遞依賴及 APK 的實際 class 清單。驗證所有涉及的按鈕、設定、播放器、選單和預覽；圖示不得變成空白或遺失。不得提交二進位圖片。
- [ ] **實測分析（H1、H4）**：比較 `01000` 與 `00000` 的冷啟動及切頁 PSS、Code PSS、DEX 與啟動時間。A4 完成且 H3 就緒後，再比較 `01010` 與 `00010`，分辨已開啟 R8 時是否仍有增益。

#### A3 — 按需載入 Favorites 航點

- [ ] 加入 Room 清單摘要查詢，保留 `libraryItemId`、種類、名稱、排序欄位、位置或路線設定、`currentRevisionId` 和點數。檢查 SQL 與查詢計畫，不讓清單訂閱展開 `@Relation` 的全部航點；保留完整單筆查詢給預覽、操作與編輯。
- [ ] 針對可見路線分批讀取所需的 `sequence`、經緯度，用現有距離算法計算摘要。縮圖關閉時只保留距離，不保留幾何清單。限制並行及快取容量，依項目與 revision 失效，處理同 revision 資料異動、刪除、快速滑動和延遲結果。不可把首次距離計算變成每列常駐訂閱或每次重組重查整庫。
- [ ] 串接 Favorites、地圖目標選擇器和展開的啟動設定。用 Room 記憶體資料庫、`FavoritesSearchTest`、`LibraryLabelsTest` 及互動測試檢查距離、排序、篩選、同名選取、同步更新、空庫和載入中狀態。用查詢記錄證明冷開的幾何讀取跟可見列數相關，不跟路線總數成正比。優先不變更 schema；若必須持久化摘要，先另行確認 migration、回填與回復方式。
- [ ] **實測分析（H1、H2）**：比較 `00100` 與 `00000` 在三種資料量、縮圖開關下的首屏時間、滑動峰值、查詢數及離開清單後的保留量。確認回到同一列不錯圖、不跳位，點擊時使用最新 revision。

#### A4 — Release 啟用 R8

- [ ] 只調整 Release 的程式碼與資源縮減，依 AGP 9.5.3 支援的 DSL 設定；不改 Debug 或既有 `verifyReleaseSigning`。檢查 MapLibre JNI、Room、Kotlin serialization、反射及資源載入的 consumer rules，僅為可重現問題補最小規則，不做整包 keep 或全域忽略警告。
- [ ] 準備同版本、同簽章的 Release 建置與驗證流程，記錄 mapping 和資源移除報告的安全保存位置。驗證未提供簽章時仍會拒絕 Release；不得發行未簽章 APK、上傳金鑰或以 Debug 數據代替。
- [ ] **實測分析（H1～H3）**：比較 `00010` 與 `00000` 的已簽章 Release，驗證 `just release` 產物與 `apksigner verify` 結果。比對冷啟動、背景 PSS、升級後的舊資料、地圖、Room、序列化、登入、同步、遠端控制和 mock 恢復。缺乏隔離測試帳號時明列未驗證功能。

#### A5 — 降低主地圖圖磚細節

- [ ] 在 `core/map/KestrelMap.kt` 的每次原生地圖初始化套用 `setTileLodZoomShift(-1.0)`。不改相機 zoom、視口、原始座標、縮圖算法、來源或 attribution。確認在目前 256 px raster 樣式下實際請求的圖磚層級有變化；無效果也要記錄。
- [ ] **實測分析（H1、H4）**：比較 `00001` 與 `00000`、`10001` 與 `10000`。固定城市、郊區、道路與跨日期變更線案例及近中遠視角；對照 GPU、PSS、圖磚數、標籤、道路、標記位置、路線擬合與縮放閃爍。僅用離線測試圖磚或合規的一般瀏覽，不大量抓取公開地圖。不能把理論圖磚減量視為實測結果。

### 3. 同機實測與組合比較

- [ ] 產生五位元矩陣。已簽章 Release 共 32 組（含 `00000` 和 `11111`），核對無重複或缺項。Debug 的 A4 固定為 0，不重複計入 Release。每組記錄基準、五項變更版本、實際解析結果、APK SHA-256、資格與實測狀態。原型可用獨立修補和本機建置流程組合，不建立 32 套正式 build types。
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
- [ ] 執行 `just android-ui`，確認基準圖片對應本輪基準。若本機參考圖過時，記錄基準失敗，另用相同工具鏈和乾淨的基準渲染比較；不覆寫使用者參考圖。Compose 預覽不能替代原生地圖驗證。
- [ ] 彙整每個 ID 和組合的實作版本、對照組、實測結果、限制、採用或排除理由及回復方法。把 Debug、已簽章 Release、模擬器及實機證據分欄。對結果明確區分「已實作」「已實測」「已採用」。
- [ ] 只為實際採用的變更同步更新 `docs/android-app-guide.md`、受影響的建置說明和 `.changenote/` 的 `kestrel: patch` 說明。檢查最終 diff 不含臨時開關、測試資料、二進位圖片或祕密。僅有研究結果時不建立占位變更說明。

## Execution evidence

- 2026-12-27：#451 已合併。基準 `0c02fea4dffe25c5539b4f426b4b277ba85095b1`，tree `46639895c9d3e8aeece1f2635b69bf23bce6454b`。相較 #451 head，Android 版號升至 0.12.2 (24)，app/ 內容相同；重新建置，不沿用舊 APK。Java 26.0.2、compile SDK 37.1、target 36、min 29、AGP 9.5.3、MapLibre 13.8.0。工作分支 `narumi/perf/android-memory-experiments`。

### 能力表（未操作手機）

| 路徑 | 已核對 | 尚缺 |
|---|---|---|
| Debug | 基準 APK SHA-256 `e0e6f0b895bab26bd19e10f4019cfc296e495e5cfdacd168081ac9a6b679cbe1`，128859112 bytes、DEX 76753632 bytes | moto g34 5G Android 15 上的 APK 雜湊不同。H1 前不安裝、不算基準樣本。 |
| 程序 | 唯讀查詢可取得 meminfo、RSS、熱狀態、exit-info 及 GPU 表；當下無該 PID 的 GPU 列。Perfetto 列出 android.surfaceflinger.frametimeline | GPU 缺列記 N/A；原生 Surface 歸屬及幀時間須另驗證（H1）。 |
| Release | 四個簽章變數皆未設定；verifyReleaseSigning 按預期拒絕 | H3 前不能核對實際簽章與升級相容性。 |
| 資料與畫質 | 僅用合成資料。Debug、Release 預定透過隔離帳號同步同一批資料、按 ID 和 revision 比對 | H2 前不動帳號或裝置資料；H4 前不採用畫質變更。 |

基準的 `just android-ui` 已有 35/36 差異。將此次乾淨基準的 36 張 render 暫存於 repo 外，以 Gradle init script 只替換 validateDebugScreenshotTest 的 referenceImageDir，重跑 36/36 一致。未更新使用者參考圖。

- `scripts/android_memory/`：6 項主機測試通過。另對已安裝的舊版做 2 點唯讀探測，GPU 缺列為 null、無 Snapshotter 為 0；不計入比較。固定的 empty / small / large 共 0 / 25 / 300 筆、0 / 40 / 100000 航點；SHA-256 鎖在 test_memory.py。資料製備已完成，跨版本載入一致性與實機基準 blocked（H1、H2、H3）。

## Rollback / Recovery

發生資料遺失風險、簽章不符、非預期 mock、崩潰、持續黑屏或無法回復相機時，立即停止該組測試並保留匿名證據。分別撤回 A1 套件、A2 圖示替換、A3 查詢、A4 縮減設定或 A5 細節參數，重建先前通過的組合後重測。不得以解除安裝、重設資料或降低簽章要求排除故障。實機恢復舊版、資料及原設定須另有授權，先核對相同簽章、可升級路徑與備份，再核對收藏數、偏好及服務狀態。若已發布，使用符合版本規則的修正版，不強制降版。

## Completion Checklist

- [ ] 核對 A1～A5 都有可重建的獨立實作、測試和實機比較，不把未採用解讀成未實作。
- [ ] 核對 32 組清單及實際覆蓋數，逐一列出缺樣、失敗與重測；有未完成的必要比較時保持計畫開啟。
- [ ] 核對最終組合或保留基準的決策符合預先訂定的門檻，沒有把單一裝置、背景換頁或 APK 體積當成通用改善證據。
- [ ] 核對回歸測試、資料相容性、畫面、效能、文件和回復證據；註明外部驗證的實際完成範圍，未完成不得宣稱可發布。

## External Handoff

- **H1｜裝置擁有者** — 指定可反覆安裝的測試機與測試窗口，確認允許的安裝、畫面操作、鎖屏、縮圖切換、模擬定位及還原範圍。優先使用專用裝置；安裝可能中斷 mock，重裝或 connected instrumentation 可能清空收藏、偏好與播放狀態。主力機未確認可驗證的完整備份和明確同意前，不執行；只備份 DataStore 不包含 Room 收藏。`MapCameraRestorationTest` 另需獲准的拋棄式模擬器與 `mapCameraRestore=true`，不可繞過保護。
- **H2｜測試資料與帳號管理者** — 授權在隔離環境載入可重建資料、使用拋棄式帳號及執行必要的同步、遠端指令和恢復測試。若無授權，僅準備本機合成資料與 fake；不寫入正式環境，不在報告放入實際位置或帳號內容。
- **H3｜簽章管理者** — 在授權環境提供既有四項 `KESTREL_RELEASE_*` 的安全建置能力，或提供與指定原始碼對應的已簽章比較產物。不要在對話傳送金鑰或密碼。Debug 與 Release 簽章不符時改用隔離裝置或獨立測試環境，不卸載主力機上的 App。缺少此條件時，A4 與完整 Release 矩陣無法驗收。
- **H4｜畫面驗收者** — 以相同位置和縮放的對照畫面確認文字、道路、圖示、路線對齊與操作流暢度。主觀畫質未確認前不採用會降低品質的方案。計畫本身不授權推送、開 PR、合併、部署或發布。
