# momoBOOK × Home Assistant 整合（選用，需 Root）

透過極輕量的 `HaPost.java`（編譯成 `hapost.dex` 由 `app_process` 執行）每 5 分鐘將電量、螢幕狀態、前景 App、Wi-Fi 訊號與閱讀時間回報至 Home Assistant，並將 HA 實體與留言同步到 `molauncher` 的 **「HA 狀態卡」小工具** 與 **動態待機儀表板／書封**。

## 安全設計
- **憑證指紋釘選**：只信任 `/data/adb/momobook-ha/pin` 指定的 SHA-256 指紋。
- **權杖僅存裝置端**：`url`、`token`、`pin` 只存在閱讀器 `/data/adb/momobook-ha/`（`chmod 600`），絕不進入 Git 倉庫。
- **黑白 / 彩色自適應**：`molauncher` 會依偵測（或使用者指定）的面板模式，自動選擇「黑白純對比 + 16 階灰階書封」或「彩色紅標警示 + Kaleido 3 R3 增強書封」。

## 編譯 `hapost.dex` 與部署

```sh
# 1. 在電腦編譯 hapost.dex（需 JDK 8+ 與 Android SDK build-tools d8）
mkdir -p /tmp/hapost_build
javac --release 8 -encoding UTF-8 -d /tmp/hapost_build momobook/ha/HaPost.java
"$ANDROID_HOME/build-tools/34.0.0/d8" --min-api 24 --output /tmp/hapost_build /tmp/hapost_build/*.class
mv /tmp/hapost_build/classes.dex /tmp/hapost_build/hapost.dex

# 2. 取得 HA 憑證 DER SHA-256 指紋並建立設定檔（勿上傳倉庫）
python3 -c "import ssl,hashlib,socket;c=ssl.create_default_context();c.check_hostname=False;c.verify_mode=ssl.CERT_NONE;print(hashlib.sha256(c.wrap_socket(socket.create_connection(('<HA_HOST>',8123))).getpeercert(True)).hexdigest())" > /tmp/hapost_build/pin
echo "https://<HA_HOST>:8123" > /tmp/hapost_build/url
echo "<YOUR_LONG_LIVED_TOKEN>" > /tmp/hapost_build/token

# 3. 推送到閱讀器並設定開機自動執行
for f in url token pin hapost.dex; do adb push "/tmp/hapost_build/$f" /data/local/tmp/; done
adb push momobook/ha/ha-report.sh /data/local/tmp/
adb shell su -c 'D=/data/adb/momobook-ha; mkdir -p $D; mv /data/local/tmp/url /data/local/tmp/token /data/local/tmp/pin /data/local/tmp/hapost.dex /data/local/tmp/ha-report.sh $D/; chmod 700 $D; chmod 600 $D/url $D/token $D/pin; chmod 755 $D/ha-report.sh'
adb shell su -c 'printf "%s\n" "#!/system/bin/sh" "nohup sh /data/adb/momobook-ha/ha-report.sh >/dev/null 2>&1 &" > /data/adb/service.d/momobook-ha.sh && chmod 755 /data/adb/service.d/momobook-ha.sh && sh /data/adb/service.d/momobook-ha.sh'
rm -rf /tmp/hapost_build
```

在 `molauncher` 主題 1 點「選擇小工具 → HA 狀態卡」，即可直接在桌面顯示 HA 感測器、留言與今日閱讀進度！
