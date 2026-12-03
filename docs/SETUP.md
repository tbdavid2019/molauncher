# 安裝與一般設定

本文件適用於已允許第三方 App 安裝的 Android 裝置。安裝 Launcher 不需要刷機；本專案不提供解除原廠限制、韌體修補或 Google 服務安裝包。

## 安裝與啟動

先依 README 編譯 APK。若使用 ADB，請在自己的裝置啟用 USB 偵錯並確認電腦授權；接有多台裝置時，自行加上 `-s <裝置序號>` 選擇正確的裝置。

```sh
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n local.momobook.dashboard/com.saranomy.nolauncher.DashboardActivity
```

在 Android「設定 → 應用程式 → 預設應用程式 → 主畫面」選擇「閱讀桌面」。選單名稱依系統而異，也可由全部 App 畫面的設定開啟預設主畫面設定。

若 Home 或漂浮球仍回到其他桌面，先確認預設主畫面。有些廠商會固定 Home 的目標，公開版不包含處理這類韌體限制的特權工具。請保留可用的原廠桌面與系統設定入口。

## 今日行程

1. 透過合法官方管道安裝行事曆 App，完成帳號與裝置同步。
2. 在閱讀桌面允許行事曆讀取權限，再選擇要顯示的行事曆。
3. 點行程可開啟系統日曆詳情；拒絕權限時其他桌面功能仍可使用。

桌面不包含 Google 登入、同步服務或 GMS。Google 行事曆不是唯一可用來源；其他已寫入 Android Calendar Provider 的可見、啟用同步行事曆也可選取。「本機資料讀取」時間不代表雲端同步成功。

## 繼續閱讀

1. 另外合法取得靜讀天下專業版，匯入自己的書籍並開始閱讀。
2. 在桌面選「加入閱讀書架」，接受 Android 小工具綁定授權，選取最近閱讀。
3. 回到桌面後由原 App 提供封面與進度；點擊項目繼續閱讀。

書籍數量由靜讀天下的小工具資料與設定決定，並非桌面自行維護的書庫。小工具內部資源名稱可能隨 App 版本改變，影響樣式或更新相容性。其他閱讀 App 可放入「我的 APP」，但不會因此整合進閱讀進度區塊。

## 天氣與 App

點城市名稱設定天氣位置；預設台北市，可搜尋其他城市。溫度是所選城市當天的預報範圍，不是即時觀測。離線時可顯示當天快取，跨日不沿用昨天溫度。

在「我的 APP」編輯六個捷徑。KOReader、Mihon 等 App 請自行從各專案官方來源取得；本倉庫不鏡像第三方 APK 或擴充源套件。

## 三分鐘休眠（選用）

優先使用 Android 顯示設定。若系統允許 ADB 修改，可先記錄原值，再設定 180000 毫秒：

```sh
adb shell settings get system screen_off_timeout
adb shell settings put system screen_off_timeout 180000
adb shell settings get system screen_off_timeout
```

這是系統螢幕逾時設定，不保證所有閱讀器的深度休眠策略相同；App 保持喚醒或廠商電源管理可能影響結果。需要還原時，填回先前記錄的值。
