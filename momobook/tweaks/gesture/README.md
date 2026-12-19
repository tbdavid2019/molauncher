# 關螢幕觸控手勢（實驗性）

開啟 FocalTech `fts_ts` 觸控晶片的 `fts_gesture_mode`，在螢幕關閉時畫字母喚醒並啟動指定 App。

> **實測提醒**：實機測試顯示晶片端辨識率偏低（畫 `O` 常被認成 `U` 或未觸發中斷），因此預設為**關閉**。可於 `molauncher`「主題 → E-Ink 電子紙與系統調校」開關，或手動推送至 `/data/adb/service.d/momo-gesture.sh` 與 `/data/adb/momo-gesture.conf` 測試。
