# 隱私與權限

- **網路與系統狀態（`INTERNET`、`ACCESS_NETWORK_STATE`）**：
  - **氣象**：向 `Open-Meteo`（及主服務失敗時的備援 `wttr.in`）傳送所選城市的座標／時區以取得即時天氣與當日高低溫，城市搜尋會向 `Open-Meteo` Geocoding 傳送輸入的搜尋文字。無 GPS 定位權限。
  - **中華民國辦公日曆**：向 `cdn.jsdelivr.net/gh/ruyut/TaiwanCalendar`（及備援新北市政府開放資料 `data.ntpc.gov.tw`）依西元年取得公開假日表 JSON（不傳送任何個人資料）。
  - **待機背景圖庫**：僅於使用者手動點擊「抓 Bing 每日圖」或「抓隨機圖」時向 `www.bing.com`／`picsum.photos` 下載圖片（不傳送任何個人資料）。
  - 另於頂部狀態列顯示 Wi-Fi 連線與系統電量狀態。
- **系統桌布與儲存（`SET_WALLPAPER`）**：僅於使用者主動選擇「設為待機背景」時寫入系統鎖定背景／本機相簿 `Pictures/Wallpaper`（已 Root 的 momoBOOK 裝置會同步寫入 `/sdcard/Wallpaper/` 與 `/data/mogu/1315464001.png`）。
- **App 清單（`QUERY_ALL_PACKAGES`）**：查詢裝置上可啟動的 App，以顯示「全部 App」清單、灰階圖示及首頁常用捷徑；無任何上傳清單程式碼。
- **小工具（`BIND_APPWIDGET`）**：由 Android 系統授權綁定使用者選取的第三方桌面小工具（如 Readest）或本 App 內建的「HA 狀態卡」。書名、封面與進度由該 App 提供；若使用者自行部署 Root `momobook/ha/` 腳本以開啟書封待機，僅於本機複製封面檔供顯示，絕不上傳任何個人資料或閱讀紀錄。
- **區網無線傳書與儲存權限（`ACCESS_WIFI_STATE`、`FOREGROUND_SERVICE_DATA_SYNC`、`MANAGE_EXTERNAL_STORAGE`）**：僅於使用者手動開啟「無線傳書」時在區域網路開啟隨機 4 位數驗證碼之 HTTP 服務（閒置 30 分鐘自動關閉），將檔案寫入 `/sdcard/Books`，不連外網。
- **系統調校與定時喚醒（`WRITE_SECURE_SETTINGS`、`KILL_BACKGROUND_PROCESSES`、`WAKE_LOCK`、`RECEIVE_BOOT_COMPLETED`、`SCHEDULE_EXACT_ALARM`）**：選用權限，僅用於使用者調整全域電子紙刷新模式、自動調光、使 App 新 DPI 生效，以及選用的動態待機立架定時喚醒。
- **解除安裝要求（`REQUEST_DELETE_PACKAGES`）**：沿用上游功能，讓使用者從「全部 App」長按選單呼叫系統解除安裝流程。
- **行事曆權限（`READ_CALENDAR`）**：Manifest 保留上游宣告，但本分支 E-Ink 精簡版首頁不使用 Android 個人行事曆資料庫；主題 3 及日期標註僅使用公開的中華民國辦公日曆表。
- **無障礙服務（`HomeButtonOverlayService`，選用）**：沿用上游 BooksPad 左上角 Home 覆蓋按鈕功能，預設未啟用且不可擷取視窗內容；momoBOOK 透過 Magisk `momo_open_zram` 模組解除桌面劫持後不需啟用此服務。
- **本機保存**：城市、天氣快取、小工具識別碼、`888theme` 主題與自訂格子設定、中華民國行事曆年度快取及 App 偏好排序皆存於 App 私有 `SharedPreferences`。

本專案沒有自建後端、分析 SDK 或廣告 SDK。發布 Issue 回報時，請遮蔽個人帳號、序號與裝置識別資料，切勿上傳完整系統備份或含個人 OAuth 憑證的設定檔。
