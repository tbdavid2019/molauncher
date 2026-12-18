# molauncher — momoBOOK 開放式改機全套方案 & E-Ink 閱讀桌面

專為 **momoBOOK（Moaan EPD108 / RK3566 / Android 11）** 打造的**開放式改機標準工具包**與**極簡電子紙閱讀桌面**。

本倉庫同時收錄兩部分內容：
1. **[momobook/](momobook/README.md) 開放式改機完整手冊與工具**：包含繞過 32MB `0xCC` 讀取遮蔽的 RAM-only SPL Loader 修補腳本、Maskrom 完整分區備份、Magisk Root（含 ADB `su` 自動授權 `overlay.d/momo.rc`）、解除原廠安裝鎖與開啟 1.5 GiB ZRAM 模組、Cromite WebView 升級、KOReader + Dropbox 同步、選用 microG（Zygisk / Vector / FakeGApps）、Kindle 字型替換與 E-Ink 待機日曆表轉檔腳本。
2. **`app/` 閱讀桌面（molauncher）**：獨立演化的高對比電子紙桌面，不依賴 Google 日曆與特定付費閱讀器，改為通用 Android AppWidget 宿主、Open-Meteo 即時天氣與精簡常用 App 卡片。

> **致謝與上游來源**：閱讀桌面部分修改自 [victorsue0891/molauncher](https://github.com/victorsue0891/molauncher)，並感謝其上游專案 [huthief/NoLauncher](https://github.com/huthief/NoLauncher) 與 [Saranomy/NoLauncher](https://github.com/Saranomy/NoLauncher) 打下的基礎。

---

## 🤖 給 AI / LLM 代理的安裝引導指引（For AI / LLM Agents）

如果你是讀取本 GitHub Repository 並協助人類使用者改裝 **momoBOOK** 或安裝 **molauncher** 的 AI / LLM 代理，**請先完整閱讀 [momobook/README.md](momobook/README.md)**，並嚴格遵守以下執行順序：

### 第一步：先教導人類手動解鎖並開啟開發者／ADB 權限（不可跳過）
momoBOOK 原廠系統沒有開放一般 Android 的「開發人員選項／USB 偵錯」，也封鎖第三方 APK 安裝，電腦端預設抓不到 `adb`。**在執行任何 `adb`、備份或刷寫指令之前，你必須先教導人類在實機上完成以下手動解鎖流程：**

1. **提醒備份個人資料**：告知「系統重置」會清除裝置內所有書檔、筆記與設定。
2. **執行系統重置**：請人類在 momoBOOK 開啟「**設定 → 系統重置**」。
3. **停在歡迎畫面（關鍵）**：重開機停在初始歡迎畫面後，**絕對不要點「開始」**（一旦完成導覽進入原廠桌面，即無法再用此手勢開啟工程模式）。
4. **手勢解鎖進入工程模式（開啟開發者／ADB 權限）**：引導人類在歡迎畫面上依序點擊螢幕四個角落中的：**「右上 → 左下 → 右下」**，然後**再重複一次（共兩次）**，進入工程模式（`MMI1 / MMI2`）。
5. **連接 USB 並授權除錯**：請人類接上可傳輸資料的 USB 線連接電腦；若螢幕彈出「允許 USB 偵錯」提示，點選允許。

> **驗證檢查點（Gate）**：待人類回報完成後，才執行 `adb devices -l` 檢查，**必須確認輸出出現裝置序號且狀態為 `device`**（而非空清單或 `unauthorized`），才可往下執行任何備份、編譯或安裝動作。

### 第二步：使用整套自動化腳本為裝置改機並安裝全套 App
確認上述 `adb devices -l` 顯示 `device` 後，即可直接依序執行 `momobook/scripts/` 內的自動化腳本（於本倉庫根目錄執行）：

```sh
# 0. 下載官方 SPL Loader（並解除 0xCC）、Magisk v30.7、Cromite WebView、
#    App Store (Aurora Store)、KOReader (+ Dropbox 外掛)、Readest、EinkBro
#    （若要一併安裝 microG / Zygisk / Vector / FakeGApps，加上 --with-microg）
./momobook/scripts/00_download_assets.sh --with-microg

# 1. 動態偵測裝置序號與槽位，進入 Maskrom 完整備份關鍵分區並驗證 ANDROID! 與 SHA-256
./momobook/scripts/01_backup_device.sh

# 2. 修補當前槽位 boot（含 overlay.d/momo.rc）、刷回並讀回驗證 SHA-256，
#    部署 /data/adb/magisk/、解除安裝鎖／桌面劫持／1.5G ZRAM 與 Cromite WebView
./momobook/scripts/02_root_and_modules.sh

# 3. 編譯 molauncher，並一次安裝 App Store (Aurora Store) 與全套 App：
#    Magisk、molauncher、KOReader (+ dropboxsync.koplugin)、Readest、EinkBro
#    （若有自行準備 Kindle / HyRead 等 APK 亦可先放進 downloads/extra_apks/），
#    設 molauncher 為預設主畫面、授權小工具綁定、停用原廠 FOTA OTA 更新
./momobook/scripts/03_install_apps.sh

# 4. （選用）部署 microG + Zygisk / Vector / FakeGApps，讓需 GMS 的商店 App 正常運作
./momobook/scripts/04_install_microg.sh

# 5. （選用）若從 Aurora Store 安裝的 App 出現 Google Play 檢查（PairIP），原地重裝修復
# ./momobook/scripts/fix_pairip_installer.sh com.onyx.galaxy.global.booxreader

# 6. 整機驗收檢查
./momobook/scripts/verify_device.sh
```

### 第三步：安全護欄與動態偵測規範
- **動態讀取序號與槽位**：腳本會自動從連線實機讀取 `SERIAL`（`adb devices -l`）與 `SLOT`（`getprop ro.boot.slot_suffix`），絕對不可寫死 `_a` 或 `_b`。
- **先完整備份再刷寫**：必須先在 Maskrom 載入 RAM-only 修補版 `rk356x_spl_loader_patched.bin`（不可寫入 U-Boot），讀出完整 `boot_a` / `boot_b` 等關鍵分區並驗證 `"ANDROID!"` 檔頭與 SHA-256 備份後，才可修補與刷回 `boot`。
- **刷回必驗 SHA-256 & 卡機救援**：寫回 `boot` 後必先 `read-partition` 讀回比對 SHA-256 相符才可 `reboot`；若 USB 卡在 Loader 無回應，指引人類長按實體電源鍵約 15～20 秒強制重啟。
- **同時只能啟用一個桌面（HOME）App**：momoBOOK 的系統不認「預設桌面」設定（`cmd package set-home-activity` 回 Success 但無效）。若已裝 Olauncher 等其他桌面再裝 molauncher，兩個帶 `CATEGORY_DEFAULT` 的 HOME 會讓 HOME 解析到 `ResolverActivity`，選單顯示不出來、系統每 0.1 秒重試，最後 system_server 在 `RootWindowContainer.allResumedActivitiesIdle` NPE 軟重啟（彩色機 V05 實測）。安裝 molauncher 前先在**同一個** adb shell 指令裡停用其他桌面，再確認 `cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME` 解析到 `local.momobook.dashboard/...`，才按 Home：
  ```sh
  adb shell 'pm disable-user --user 0 app.olauncher; pm enable local.momobook.dashboard; cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1'
  ```

> 完整改機原理、macOS 編譯環境安裝（`adb`、`rkdeveloptool`）、Dropbox OAuth2 與字型／待機日曆圖設定請見：**[momobook/README.md](momobook/README.md)**

---

## 實機畫面（momoBOOK 1264 × 1680）

| 閱讀桌面（`molauncher` 統一電子紙版面） | 待機畫面（116 年／2027 辦公日曆表 E-Ink 優化） |
| :---: | :---: |
| ![閱讀桌面實機截圖](momobook/images/dashboard.png) | ![2027 行事曆待機畫面](momobook/images/standby_calendar_2027.png) |

---

## 倉庫結構

```text
molauncher/
├── momobook/                        # momoBOOK (RK3566 / Android 11) 開放式改機標準手冊與工具包
│   ├── README.md                    # 完整改機 SOP（含 AI/LLM 引導、Maskrom 備份、Magisk、microG、字型與待機圖）
│   ├── overlay.d/momo.rc            # 寫入 boot ramdisk，開機自動授權 ADB shell (uid 2000) 使用 su
│   ├── modules/
│   │   ├── momo_open_zram/          # Magisk 模組：解除安裝鎖、解除桌面劫持、開啟 1.5 GiB ZRAM
│   │   └── momo_webview/            # Magisk 模組：將系統 WebView 升級為 Cromite SystemWebView
│   ├── scripts/
│   │   ├── _common.sh                     # 共用檢查函式（ADB 解鎖提示、動態槽位、Loader 等待）
│   │   ├── 00_download_assets.sh          # 自動下載 Loader/Magisk/WebView/Aurora Store/KOReader/Readest/EinkBro/microG
│   │   ├── 01_backup_device.sh            # Maskrom 完整分區備份與 ANDROID! / SHA-256 驗證
│   │   ├── 02_root_and_modules.sh         # 修補刷回 boot、部署 Magisk 與 momo_open_zram / momo_webview
│   │   ├── 03_install_apps.sh             # 編譯 molauncher 並安裝 App Store 與全套閱讀 App、設預設桌面
│   │   ├── 04_install_microg.sh           # （選用）一鍵部署 microG + Zygisk / Vector / FakeGApps
│   │   ├── fix_pairip_installer.sh        # （選用）修正 Aurora Store App 的 Google PairIP 安裝來源檢查
│   │   ├── verify_device.sh               # 整機驗收檢查
│   │   ├── patch_rk356x_spl_loader.py     # 解除 RK356x SPL Loader 32MB 0xCC 讀取遮蔽（RAM-only）
│   │   ├── patch_microg_installer.py      # 修補 microG Installer Revived 支援 GmsCore v0.3.18+
│   │   ├── convert_kindle_font.py         # 轉換 .otf → .ttf 並保留 Kindle 原生字型 name 表
│   │   ├── prepare_eink_standby.py        # 將行事曆或直式圖轉為 1264×1680 E-Ink 待機 PNG（支援黑白 document/photo 及彩色 kaleido3 R3 配方）
│   │   └── fetch_standby_gallery.py       # 抓取 Bing 每日圖與隨機圖擴充待機圖庫，並可推送套用至 momoBOOK
│   ├── standby_gallery/             # 內建與擴充之 1264×1680 E-Ink 待機背景圖庫
│   ├── patches/                     # 相對於上游 victorsue0891/molauncher 的獨立補丁存檔
│   └── images/                      # 實機完成截圖
├── app/                             # molauncher 閱讀桌面 Android 原始碼與單元測試
├── docs/                            # 桌面設定、電子紙設計最佳實踐 (EINK_DESIGN.md)、測試、隱私、公開範圍與授權
└── tools/                           # 測試用 EPUB 產生腳本（create-desk-test-book.py）
```

---

## `molauncher` 閱讀桌面主要功能與改良

- **`888theme` 多主題首頁切換與可選字體（主題 1～3）**：
  - **主題 1 · 經典閱讀儀表板（預設）**：統一電子紙視覺層級（頂部電量／Wi-Fi／「主題」／「重新整理」／「全部 App」、左側三行時區／國曆／農曆與即時天氣、通用 `DeskWidget` 小工具、底部最多 **9 個** 3×3 常用 App 卡片；有綁定小工具且超過 6 個時自動微縮卡片維持單頁免捲動）。
  - **主題 2 · 預言家日報（Daily Prophet）**：預設全螢幕隱藏上方系統時間與導覽條（從頂端下滑可暫時呼出），搭配雙層報紙框線、季節刊號、每日閱讀語錄、頁尾「全部 App」按鈕，以及可自訂名稱／副標／16 款單色線條圖示的 3×3 魔法程式九宮格。
  - **主題 3 · 中華民國辦公日曆**：整合政府國定假日／例假日／補班日之完整民國月曆、當月節日摘要、即時氣象與底部前 6 個常用 App 快速啟動列。
  - **實機 E-Ink 字型最佳化與字體切換**：全面消除 `< 13sp` 微字與灰階網點抖動（詳見 [docs/EINK_DESIGN.md](docs/EINK_DESIGN.md)），全介面英數字統一採用 **JetBrains Mono**（`2.304`）搭配平衡階層（3 欄卡片 `16.sp`），並內建 **系統黑體／粉圓圓體（`jf open 粉圓 2.1`）／芫荽手寫風（類翩翩體）** 可在「主題設定」一鍵切換。
- **Open-Meteo「現在天氣」＋ `wttr.in` 自動備援**：
  - 修正上游使用 `daily=weather_code` 取全天 24 小時最差代碼的問題，改為請求 `current=temperature_2m,weather_code` 與當日高低溫（快取 30 分鐘），主服務失敗或逾時時自動切換至 `wttr.in` 備援。
- **中華民國政府辦公日曆串接**：
  - 透過 `ruyut/TaiwanCalendar` JSON（並以新北市政府開放資料 `data.ntpc.gov.tw` 作為官方備援）按年份本地快取 30 天，於主題 1／2 顯示休假／補班或下一國定假日倒數，並驅動主題 3 月曆視圖。
- **通用 Android AppWidget 宿主（`DeskWidget`）**：
  - 移除寫死單一閱讀器（靜讀天下）的限制，支援系統內任何已安裝的桌面小工具（例如 **Readest** 的「Currently Reading / Bookshelf」小工具），並自動將封面圖片轉為黑白灰階。
- **底部常用應用方框卡片與全部 App 抽屜**：
  - 復用 `NoLauncher` 原版 `AppCard` 獨立圓角方框卡片設計（支援點擊啟動與長按編輯，並與「全部 App」共享灰階／原色圖示設定），自動過濾未安裝套件不佔名額；亦可從「全部 App」分頁瀏覽、搜尋與排序。
- **低耗電與穩定性設計**：
  - 無背景常駐輪詢服務，時鐘、氣象與狀態僅於前景可見時更新；HTTP 請求皆設有 12 秒總逾時與 1 MiB 回應上限。

---

## 相容性、權限與編譯方式

- **最低需求**：Android 8.0（API 26）；已在 **momoBOOK（`rk3566_eink`，Android 11）** 實機驗證通過。
- **已改機／開放系統裝置若僅需單獨安裝桌面**：
  ```sh
  # 準備 JDK 17、Android SDK Platform 34 與 Build Tools（設定 JAVA_HOME 與 ANDROID_HOME）
  ./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
  # 輸出：app/build/outputs/apk/debug/app-debug.apk

  adb install -r app/build/outputs/apk/debug/app-debug.apk
  adb shell appwidget grantbind --package local.momobook.dashboard --user 0
  ```
- **完整 momoBOOK 改機流程**（尚未解鎖、未 Root 的全新／原廠機）：請從 **[momobook/README.md](momobook/README.md)** 開始。

---

## 相關文件與授權條款

- [momoBOOK 開放式改機標準手冊](momobook/README.md) ｜ [電子紙設計與字型最佳實踐](docs/EINK_DESIGN.md)
- [一般設定說明](docs/SETUP.md) ｜ [測試方式與限制](docs/TESTING.md) ｜ [隱私與權限](docs/PRIVACY.md) ｜ [公開內容範圍](docs/PUBLICATION.md)
- [CHANGELOG.md](CHANGELOG.md)
- 程式碼採 [Apache License 2.0](LICENSE)。完整保留上游原作者著作權與變更標記，詳見 [NOTICE](NOTICE) 與 [第三方來源](docs/THIRD_PARTY.md)。
