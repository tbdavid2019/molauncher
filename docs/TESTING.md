# 測試方式與限制

## 閱讀桌面自動測試與建置

```sh
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

Windows 使用 `gradlew.bat`。單元測試涵蓋 `AgendaRulesTest`、`WeatherRulesTest`（天氣快取、跨午夜重試節流、`wttr.in`／`Open-Meteo` JSON 解析與代碼映射等）、`RocCalendarRulesTest`（`TaiwanCalendar`／政府開放資料解析、補假與補班、跨年倒數等）、`HomeTheme888Test`（`888theme` 主題註冊、語錄與 9 格預設）、`NetworkUtilTest`（`MiniJson` 邊界與溢位檢查）、`StandbyGalleryTest`（Bing 每日圖解析與內建待機圖庫）、`DevicePanelProfileTest`（黑白／彩色面板偵測與不明裝置回傳空值規則）及 `EinkTuningAndEpubTest`（單 App 設定編解碼、EPUB 2 產生、Kaleido 3 R3 零黑位上浮驗證與 HA 警示解析）。

## momoBOOK 實機驗證項目

於 **momoBOOK（Moaan EPD108 / `rk3566_eink` / Android 11）** 完成實機驗證後，應透過 [momobook/README.md](../momobook/README.md) 第十節指令確認：

1. `ro.boot.slot_suffix` 與寫回後讀出之 `boot` SHA-256 完全一致。
2. `ro.build.type` 為 `userdebug`，`ro.launcher.package.name` 已清除。
3. `/debug_ramdisk/su -c id` 回傳 `uid=0(root)`，`momo_open_zram`（約 1.5 GiB ZRAM）與 `momo_webview`（Cromite WebView）已載入。
4. 按下 Home 鍵前景為 `local.momobook.dashboard/com.saranomy.nolauncher.DashboardActivity`，`DeskWidget` 可綁定閱讀小工具，天氣與電量／Wi-Fi 狀態正常更新。
