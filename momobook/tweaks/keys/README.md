# 音量鍵翻頁

在閱讀 App（HyRead、台灣雲端書庫、iLib、讀墨、momoBOOK、Readest、Kindle）中把音量下／上對應到左右緣點擊翻頁；在 KOReader 送出 `PAGE_DOWN`／`PAGE_UP`；其他場景照常調整音量。

- **免電腦直接開啟**：可直接在 `molauncher` 的「主題 → E-Ink 電子紙與系統調校」一鍵開關（需 Root）。
- **電腦端腳本開啟**：執行 `./momobook/scripts/optimize_reading_apps.sh --with-keys`。
- **還原**：在 App 關閉開關，或刪除 `/data/system/devices/keylayout/gpio-keys.kl` 與 `/data/adb/service.d/momo-keys.sh` 後重新綁定 `gpio-keys` 驅動（或重開機）。
