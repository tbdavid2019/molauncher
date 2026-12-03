# molauncher

適合 Android 電子紙閱讀器的簡約閱讀桌面，以 [huthief/NoLauncher](https://github.com/huthief/NoLauncher) 為基礎，整合今日行程、繼續閱讀、天氣與常用 App。

這是社群客製專案，與 momoBOOK、Google、靜讀天下及其他提及的品牌沒有官方隸屬或背書關係。專案提供桌面程式與一般安裝設定，不提供韌體、Root／開機驗證繞過工具、Google 套件或付費 App。

## 功能

- 白底黑字、單一實體像素的淺灰卡片框線，適合電子紙畫面。
- 日期與分鐘時鐘；右側顯示天氣圖示及當日最低／最高溫。預設台北市，可選擇或搜尋其他城市。
- 左側「今日行程」：讀取 Android 行事曆資料庫中已同步的行程，預設選取 Google 行事曆，最多顯示三筆。
- 右側「繼續閱讀」：透過 Android 授權承載靜讀天下專業版的「最近閱讀」小工具，顯示封面、書名、進度並點擊續讀。白底黑字、灰階封面、18sp 書名。
- 「我的 APP」可自選六個 App；另有全部 App 的分頁網格、搜尋及排序。
- 沒有正在播放區塊。天氣與時鐘不建立背景輪詢服務。

## 相容性

最低 Android 8.0（API 26）。目前實機驗證範圍為 momoBOOK ME0701-B-N / Android 11，以及靜讀天下專業版 10.8；其他型號與版本尚未完整測試。

桌面本身不需要 Root。裝置必須已允許安裝第三方 App；某些原廠韌體會限制預設 HOME，安裝成功不代表能取代原廠首頁。

Google 行事曆功能讀取的是**本機已同步資料**，不是直接登入 Google Calendar API。繼續閱讀需要另外合法取得並安裝靜讀天下專業版；本專案不包含它的程式碼、APK 或書籍。

## 編譯

準備 JDK 17、Android SDK Platform 34 與相應 Build Tools，設定 `JAVA_HOME`、`ANDROID_HOME`（或以不提交的 `local.properties` 指定 `sdk.dir`）。Gradle Wrapper 為 8.8，Android Gradle Plugin 為 8.4.2，Kotlin 為 1.9.24。

Windows：

```powershell
.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

Linux / macOS：

```sh
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

輸出：`app/build/outputs/apk/debug/app-debug.apk`。

目前保留原測試版的套件名稱 `local.momobook.dashboard`、版本 `0.1-momobook` 與畫面名稱「閱讀桌面」，方便與既有設定相容。這是開發版；上游沿用的 release 組態也使用 debug signing，尚未建立正式發行簽章流程。不同電腦產生的 debug 簽章可能不同，不能保證直接覆蓋既有安裝；不要為了更新而貿然解除安裝，以免遺失桌面設定及小工具綁定。

## 安裝與使用

請見 [安裝與一般設定](docs/SETUP.md)、[隱私與權限](docs/PRIVACY.md) 及 [測試方式與限制](docs/TESTING.md)。

## 授權與來源

採 [Apache License 2.0](LICENSE)。保留原作者著作權及上游來源，修改過的來源檔附有變更標記；詳見 [NOTICE](NOTICE) 與 [第三方來源](docs/THIRD_PARTY.md)。

本倉庫以篩選後的來源快照建立，沒有帶入裝置工作區與舊 Git 歷史。公開範圍及後續投稿注意事項請見 [公開內容範圍](docs/PUBLICATION.md)。
