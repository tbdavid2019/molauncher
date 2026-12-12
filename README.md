# molauncher (momoBOOK E-Ink Dashboard Fork)

專為 Android 電子紙閱讀器設計的極簡閱讀桌面（實測裝置：**momoBOOK / Moaan EPD108 / Android 11**）。

本分支已獨立演化，不依賴 Google 日曆與特定付費閱讀器，改為通用小工具宿主、即時天氣與高對比電子紙版面。

> **致謝與上游來源**：本專案修改自 [victorsue0891/molauncher](https://github.com/victorsue0891/molauncher)，並感謝其上游專案 [huthief/NoLauncher](https://github.com/huthief/NoLauncher) 與 [Saranomy/NoLauncher](https://github.com/Saranomy/NoLauncher) 打下的基礎。

---

## 實機畫面（momoBOOK 1264 × 1680）

![molauncher 閱讀桌面實機截圖](docs/images/dashboard.png)

---

## 主要功能與改良

- **統一的電子紙視覺層級**：
  - 頂部主標題列搭配電量／充電狀態與 Wi-Fi 連線狀態，並以實線與各區隔開。
  - 日期／時間與現在天氣共用統一邊框、內距與中軸分隔線，對齊一致。
  - 所有設定對話框（常用應用、選擇小工具、天氣城市）皆改為純白高對比底色，避免灰階渲染在黑白電子紙上顯得暗沉難以辨識。
- **Open-Meteo「現在天氣」＋當日高低溫**：
  - 修正上游使用 `daily=weather_code` 取全天 24 小時最差代碼（半夜 1 小時毛毛雨就讓整天顯示下雨）的問題，改為請求 `current=temperature_2m,weather_code` 與當日高低溫，快取為 30 分鐘。
- **通用 Android AppWidget 宿主（`DeskWidget`）**：
  - 移除寫死單一閱讀器（靜讀天下）的限制，支援系統內任何已安裝的桌面小工具（例如 **Readest** 的「Currently Reading / Bookshelf」小工具），並自動將封面圖片轉為黑白灰階。
- **常用應用（最多 6 個）與全部 App 抽屜**：
  - 自動過濾未安裝套件，不佔用編輯名額；可快速開啟 `KOReader`、`Readest`、`Kindle`、`HyRead`、`momoBOOK Reader` 等，並支援從「全部 App」分頁瀏覽、搜尋與排序。
- **低耗電設計**：
  - 無背景常駐輪詢服務，時鐘與狀態僅於前景可見時更新。

---

## 相容性與權限

- 最低需求：Android 8.0（API 26）；目前於 **momoBOOK（`rk3566_eink`，Android 11）** 實機驗證通過。
- 若要在桌面承載其他 App 的小工具（如 Readest），需透過 ADB 授予 `BIND_APPWIDGET` 權限：
  ```sh
  adb shell appwidget grantbind --package local.momobook.dashboard --user 0
  ```

---

## 編譯方式

準備 JDK 17、Android SDK Platform 34 與 Build Tools，設定 `JAVA_HOME` 與 `ANDROID_HOME`：

```sh
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

輸出路徑：`app/build/outputs/apk/debug/app-debug.apk`。

---

## 授權條款

採 [Apache License 2.0](LICENSE)。完整保留上游原作者著作權與變更標記，詳見 [NOTICE](NOTICE) 與 [第三方來源](docs/THIRD_PARTY.md)。
