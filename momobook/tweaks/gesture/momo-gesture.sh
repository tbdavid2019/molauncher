#!/system/bin/sh
# 實驗性：開啟 fts_ts 關螢幕手勢喚醒（實測辨識率低，預設關閉）
G=/sys/devices/platform/fe5a0000.i2c/i2c-1/1-0038
CONF=/data/adb/momo-gesture.conf
LOG=/data/adb/momo-gesture.log

while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 5; done
sleep 10
[ -f "$CONF" ] || exit 0
[ -w "$G/fts_gesture_mode" ] && echo 1 > "$G/fts_gesture_mode"

dev=""
for e in /sys/class/input/event*; do
  [ "$(cat "$e/device/name" 2>/dev/null)" = "fts_ts" ] && dev="/dev/input/${e##*/}"
done
[ -n "$dev" ] || exit 1

getevent -ql "$dev" | while read -r a b c d; do
  case "$a" in /dev/*) a=$b; b=$c; c=$d ;; esac
  [ "$a" = EV_KEY ] && [ "$c" = DOWN ] || continue
  case "$b" in BTN_TOUCH|BTN_TOOL_FINGER) continue ;; esac
  echo "$(date '+%m-%d %H:%M:%S') $b" >> "$LOG"
  tail -50 "$LOG" > "$LOG.tmp" && mv "$LOG.tmp" "$LOG"
  target=$(tr -d '\r' < "$CONF" | grep "^$b=" | head -1 | cut -d= -f2 | cut -d' ' -f1)
  [ -n "$target" ] || continue
  input keyevent KEYCODE_WAKEUP
  if [ "$target" = home ]; then
    input keyevent KEYCODE_HOME
  else
    monkey -p "$target" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
  fi
done
