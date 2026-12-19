// molauncher contributors: added root system tweaks for momoBOOK (boost, contrast, keys, gesture, HyRead fix, HA standby), 2026-12-19. SPDX-License-Identifier: Apache-2.0
package com.saranomy.nolauncher

import android.content.Context
import java.io.File
import java.io.FileOutputStream

object RootTweaks {
    private const val FAST_SCRIPT = "/data/adb/service.d/momotune-fast.sh"
    private const val FAST_ORIG_FILE = "/data/local/tmp/momotune-fast-orig.txt"
    private const val CPU_MIN = "/sys/devices/system/cpu/cpufreq/policy0/scaling_min_freq"
    private const val GPU_MIN = "/sys/class/devfreq/fde60000.gpu/min_freq"
    private const val FTS_GESTURE_MODE = "/sys/devices/platform/fe5a0000.i2c/i2c-1/1-0038/fts_gesture_mode"
    private const val HA_DIR = "/data/adb/momobook-ha"

    private val BLOAT_PACKAGES = listOf(
        "com.android.printspooler",
        "com.android.traceur",
        "com.android.dynsystem",
        "com.android.managedprovisioning",
        "com.android.providers.calendar",
        "com.android.localtransport",
        "com.android.se"
    )

    fun suBinary(): String? = listOf("/debug_ramdisk/su", "/system/bin/su", "/system/xbin/su", "su")
        .firstOrNull { path -> path == "su" || File(path).exists() }

    fun su(cmd: String): Boolean {
        val bin = suBinary() ?: return false
        return try {
            val proc = ProcessBuilder(bin, "-c", cmd).redirectErrorStream(true).start()
            proc.inputStream.bufferedReader().readText()
            proc.waitFor() == 0
        } catch (_: Throwable) {
            false
        }
    }

    fun isFastOn(context: Context): Boolean {
        val pref = context.getSharedPreferences("root_tweaks", Context.MODE_PRIVATE).getBoolean("fast", false)
        return pref || File(FAST_SCRIPT).exists()
    }

    fun setFast(context: Context, enabled: Boolean): Boolean {
        val prefs = context.getSharedPreferences("root_tweaks", Context.MODE_PRIVATE)
        val cmd = if (enabled) {
            val curCpu = runCatching { File(CPU_MIN).takeIf { it.canRead() }?.readText()?.trim() }.getOrNull()
                ?.toLongOrNull()?.toString() ?: "216000"
            val curGpu = runCatching { File(GPU_MIN).takeIf { it.canRead() }?.readText()?.trim() }.getOrNull()
                ?.toLongOrNull()?.toString() ?: "100000000"
            if (!prefs.contains("orig_cpu_min")) {
                prefs.edit().putString("orig_cpu_min", curCpu).putString("orig_gpu_min", curGpu).apply()
            }
            "[ -f $FAST_ORIG_FILE ] || printf '%s %s\\n' \"\$(cat $CPU_MIN 2>/dev/null || echo $curCpu)\" \"\$(cat $GPU_MIN 2>/dev/null || echo $curGpu)\" > $FAST_ORIG_FILE; " +
                "mkdir -p /data/adb/service.d && printf '%s\\n' '#!/system/bin/sh'" +
                " '# momoBOOK page-turn boost: CPU >= 1104 MHz, GPU >= 600 MHz (still at 825 mV)'" +
                " 'while [ \"\$(getprop sys.boot_completed)\" != 1 ]; do sleep 5; done'" +
                " 'sleep 15'" +
                " 'echo 1104000 > $CPU_MIN'" +
                " 'echo 600000000 > $GPU_MIN' > $FAST_SCRIPT" +
                " && chmod 755 $FAST_SCRIPT" +
                " && echo 1104000 > $CPU_MIN && echo 600000000 > $GPU_MIN"
        } else {
            val origCpu = prefs.getString("orig_cpu_min", "216000") ?: "216000"
            val origGpu = prefs.getString("orig_gpu_min", "100000000") ?: "100000000"
            "rm -f $FAST_SCRIPT; oc=$origCpu; og=$origGpu; " +
                "if [ -f $FAST_ORIG_FILE ]; then read -r oc og < $FAST_ORIG_FILE; rm -f $FAST_ORIG_FILE; fi; " +
                "echo \"\${oc:-$origCpu}\" > $CPU_MIN && echo \"\${og:-$origGpu}\" > $GPU_MIN"
        }
        val ok = su(cmd)
        if (ok) {
            prefs.edit().putBoolean("fast", enabled).apply()
        }
        return ok
    }

    fun getColorContrast(context: Context): Int {
        val prop = DevicePanelPrefs.sysProp("persist.vendor.rkcfa.contgain").toIntOrNull()
        return prop ?: context.getSharedPreferences("root_tweaks", Context.MODE_PRIVATE).getInt("contrast", 64)
    }

    /**
     * Color-only RKCFA contrast (`persist.vendor.rkcfa.contgain`, factory 64, blind-test best 80, range 32..128).
     * Never writes `persist.vendor.rkcfa.decolor`.
     */
    fun setColorContrast(context: Context, value: Int): Boolean {
        if (value !in 32..128) return false
        val prefs = context.getSharedPreferences("root_tweaks", Context.MODE_PRIVATE)
        if (!prefs.contains("orig_contrast_saved")) {
            val rawOrig = DevicePanelPrefs.sysProp("persist.vendor.rkcfa.contgain").trim()
            prefs.edit()
                .putBoolean("orig_contrast_saved", true)
                .putString("orig_contrast_raw", rawOrig)
                .apply()
        }
        val cmd = if (value == 64) {
            "resetprop -p --delete persist.vendor.rkcfa.contgain"
        } else {
            "setprop persist.vendor.rkcfa.contgain $value"
        }
        val ok = su(cmd)
        if (ok) {
            prefs.edit().putInt("contrast", value).apply()
        }
        return ok
    }

    fun resetColorContrast(context: Context): Boolean {
        val prefs = context.getSharedPreferences("root_tweaks", Context.MODE_PRIVATE)
        val origRaw = prefs.getString("orig_contrast_raw", "").orEmpty()
        val origInt = origRaw.toIntOrNull()
        val cmd = if (origInt == null || origInt == 64) {
            "resetprop -p --delete persist.vendor.rkcfa.contgain"
        } else {
            "setprop persist.vendor.rkcfa.contgain $origInt"
        }
        val ok = su(cmd)
        if (ok) {
            prefs.edit().putInt("contrast", origInt ?: 64).apply()
        }
        return ok
    }

    fun isBloatDisabled(context: Context): Boolean =
        context.getSharedPreferences("root_tweaks", Context.MODE_PRIVATE).getBoolean("bloat_disabled", false)

    fun setBloatDisabled(context: Context, disable: Boolean): Boolean {
        val verb = if (disable) "pm disable-user --user 0" else "pm enable"
        val cmd = BLOAT_PACKAGES.joinToString("; ") { "$verb $it 2>/dev/null || true" }
        val ok = su(cmd)
        if (ok) {
            context.getSharedPreferences("root_tweaks", Context.MODE_PRIVATE).edit().putBoolean("bloat_disabled", disable).apply()
        }
        return ok
    }

    fun isHyreadDanglingFixOn(context: Context): Boolean =
        context.getSharedPreferences("root_tweaks", Context.MODE_PRIVATE).getBoolean("hyread_fix", false)

    fun setHyreadDanglingFix(context: Context, enabled: Boolean): Boolean {
        val cmd = if (enabled) {
            "printf '%s\\n' '_ --disable-features=PartitionAllocDanglingPtr' > /data/local/tmp/webview-command-line" +
                " && chmod 644 /data/local/tmp/webview-command-line" +
                " && am set-debug-app --persistent com.hyread.reader.v3"
        } else {
            "am clear-debug-app && rm -f /data/local/tmp/webview-command-line"
        }
        val ok = su(cmd)
        if (ok) {
            context.getSharedPreferences("root_tweaks", Context.MODE_PRIVATE).edit().putBoolean("hyread_fix", enabled).apply()
        }
        return ok
    }

    fun isFeatureEnabled(context: Context, name: String): Boolean =
        context.getSharedPreferences("root_tweaks", Context.MODE_PRIVATE).getBoolean(name, false)

    fun setFeature(context: Context, name: String, enabled: Boolean): Boolean {
        val cacheDir = runCatching { copyTweaksAssets(context) }.getOrNull() ?: return false
        val sd = "/data/adb/service.d"
        val klDir = "/data/system/devices/keylayout"
        val rebind = "echo gpio-keys > /sys/bus/platform/drivers/gpio-keys/unbind 2>/dev/null; sleep 1; echo gpio-keys > /sys/bus/platform/drivers/gpio-keys/bind 2>/dev/null; "

        val cmd = when (name) {
            "keys" -> if (enabled) {
                "mkdir -p $klDir $sd && cp '$cacheDir/gpio-keys.kl' '$klDir/' && chown -R system:system /data/system/devices && chmod 644 '$klDir/gpio-keys.kl' && restorecon -R /data/system/devices && " +
                    "cp '$cacheDir/momo-keys.sh' '$sd/' && chmod 755 '$sd/momo-keys.sh' && $rebind" +
                    "(nohup sh '$sd/momo-keys.sh' >/dev/null 2>&1 &)"
            } else {
                // Bracket prevents pkill -f from matching this su -c shell command itself.
                "n=momo-key; pkill -f 'service.d/momo-key[s]' 2>/dev/null; rm -f '$klDir/gpio-keys.kl' '$sd/'\${n}s.sh; $rebind true"
            }
            "gesture" -> if (enabled) {
                "mkdir -p $sd && cp '$cacheDir/momo-gesture.sh' '$sd/' && chmod 755 '$sd/momo-gesture.sh' && " +
                    "{ [ -f /data/adb/momo-gesture.conf ] || cp '$cacheDir/momo-gesture.conf' /data/adb/; } && " +
                    "(nohup sh '$sd/momo-gesture.sh' >/dev/null 2>&1 &)"
            } else {
                "n=momo-gestur; pkill -f 'service.d/momo-gestur[e]' 2>/dev/null; rm -f '$sd/'\${n}e.sh; [ -w '$FTS_GESTURE_MODE' ] && echo 0 > '$FTS_GESTURE_MODE'; true"
            }
            else -> return false
        }

        val ok = su(cmd)
        if (ok) {
            context.getSharedPreferences("root_tweaks", Context.MODE_PRIVATE).edit().putBoolean(name, enabled).apply()
        }
        return ok
    }

    fun getDashMode(context: Context): Int =
        context.getSharedPreferences("root_tweaks", Context.MODE_PRIVATE).getInt("dash", -1)

    fun setDashMode(context: Context, minutes: Int): Boolean {
        val cmd = if (minutes < 0) {
            "rm -f $HA_DIR/dash; resetprop -p --delete persist.sys.mogu.wallpaper"
        } else {
            "[ -d $HA_DIR ] && echo $minutes > $HA_DIR/dash"
        }
        val ok = su(cmd)
        if (ok) {
            context.getSharedPreferences("root_tweaks", Context.MODE_PRIVATE).edit().putInt("dash", minutes).apply()
            context.getSharedPreferences("dash_alarm", Context.MODE_PRIVATE).edit().putInt("minutes", minutes.coerceAtLeast(0)).apply()
            DashAlarmReceiver.schedule(context, minutes.coerceAtLeast(0))
        }
        return ok
    }

    fun applyRenderedStandbyToSystem(context: Context, panelType: PanelType?): Boolean {
        val rendered = runCatching {
            ReadingStandbyRenderer.render(context, panelType)
        }.getOrNull() ?: return false
        return su(
            "mkdir -p /data/mogu && cp '${rendered.absolutePath}' /data/mogu/dash.tmp && mv /data/mogu/dash.tmp /data/mogu/dash.png && " +
                "chown system:system /data/mogu/dash.png && chmod 644 /data/mogu/dash.png && setprop persist.sys.mogu.wallpaper /data/mogu/dash.png"
        )
    }

    fun syncHyreadCoverIfPresent(context: Context) {
        val filesDir = context.filesDir.absolutePath
        su(
            "pf=/data/data/com.hyread.reader.v3/shared_prefs/HIBERNATE_PIC.xml; " +
                "f=\$(sed -n 's:.*<string name=\"LastReadCover\">\\(.*\\)</string>.*:\\1:p' \"\$pf\" 2>/dev/null); " +
                "if [ -n \"\$f\" ] && [ -s \"\$f\" ]; then cp \"\$f\" '$filesDir/cover.jpg' && chown \$(stat -c %u:%g '$filesDir') '$filesDir/cover.jpg' && chmod 600 '$filesDir/cover.jpg'; fi"
        )
    }

    private fun copyTweaksAssets(context: Context): String {
        val dir = File(context.cacheDir, "tweaks_scripts").apply { mkdirs() }
        val names = context.assets.list("tweaks") ?: emptyArray()
        for (name in names) {
            context.assets.open("tweaks/$name").use { input ->
                FileOutputStream(File(dir, name)).use { output ->
                    input.copyTo(output)
                }
            }
        }
        return dir.absolutePath
    }
}
