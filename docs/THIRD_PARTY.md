# 第三方來源與授權

| 項目 | 來源與說明 |
| --- | --- |
| NoLauncher | [Saranomy/NoLauncher](https://github.com/Saranomy/NoLauncher)，Apache 2.0；保留原始 LICENSE 的 Copyright 2020 Saranomy 聲明 |
| 電子紙改編 | [huthief/NoLauncher](https://github.com/huthief/NoLauncher)，基準 commit `b096120ac81521245d03026a2b354dca82f2cea0`；保留上游程式與來源歸屬 |
| Gradle Wrapper | [Gradle](https://github.com/gradle/gradle)，Apache 2.0；僅附建置所需 Wrapper，未附完整 SDK／JDK |
| AndroidX / Compose | 建置時由 Google Maven 取得，Apache 2.0；版本列於 `app/build.gradle` |
| Kotlin | 建置時取得，Apache 2.0 |
| JUnit 4 | 僅測試依賴，Eclipse Public License 1.0 |
| 天氣與地名資料 | [Open-Meteo](https://open-meteo.com/) 與 [GeoNames](https://www.geonames.org/)；資料與服務授權獨立於程式碼授權 |

天氣服務目前使用 Open-Meteo 免費公開 API，其服務條款限非商業用途並設有請求量限制；程式碼的 Apache 2.0 授權不會解除這些服務限制。發布衍生版本或商用部署前，請查閱其最新[服務條款](https://open-meteo.com/en/terms)、[天氣 API 文件](https://open-meteo.com/en/docs)與[城市搜尋文件](https://open-meteo.com/en/docs/geocoding-api)，確認使用限制及資料署名要求。資料的 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) 相關要求也獨立適用；溫度在畫面上取整數、天氣代碼轉為自行繪製圖示。

第三方依賴由建置工具下載，未將其完整來源或發行包放入本倉庫。上游截圖未納入。靜讀天下的程式碼、圖片與書籍未複製到專案；執行時承載其安裝後提供的小工具。沒有收錄 reMarkable／rmkit 的程式碼或視覺素材。
