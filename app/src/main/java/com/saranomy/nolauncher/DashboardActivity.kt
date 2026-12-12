// molauncher contributors: added or modified for the reading dashboard, 2026-12-03. SPDX-License-Identifier: Apache-2.0
package com.saranomy.nolauncher

import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import android.content.*
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.*
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DeskApp(val packageName: String, val label: String, val icon: android.graphics.Bitmap)

private object InkTheme {
    val Ink = Color.Black
    val SubInk = Color(0xFF1A1A1A)
    val CardBorder = Color.Black
    val Divider = Color(0xFF222222)
    val HeaderRule = Color.Black
    val Radius = 10.dp
}

class DashboardActivity : ComponentActivity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var deskWidget: DeskWidget
    private val prefs by lazy { getSharedPreferences("dashboard", MODE_PRIVATE) }
    private var now by mutableStateOf(ZonedDateTime.now())
    private var apps by mutableStateOf(emptyList<DeskApp>())
    private var widgetId by mutableIntStateOf(-1)
    private var pendingProvider by mutableStateOf<ComponentName?>(null)
    private var chooseApps by mutableStateOf(false)
    private var chooseWidget by mutableStateOf(false)
    private var favorites by mutableStateOf(emptyList<String>())
    private var weatherRefresh by mutableIntStateOf(0)
    private var widgetRefresh by mutableIntStateOf(0)
    private var batteryPct by mutableIntStateOf(-1)
    private var batteryCharging by mutableStateOf(false)
    private var wifiConnected by mutableStateOf(false)
    private var clockJob: Job? = null
    private val defaultFavorites = listOf("org.koreader.launcher", "com.bilingify.readest", "com.moan.momoeinkreader", "com.android.settings")

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> updateBattery(intent)
                else -> now = ZonedDateTime.now()
            }
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = runOnUiThread { updateWifi() }
        override fun onLost(network: Network) = runOnUiThread { updateWifi() }
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = runOnUiThread { updateWifi() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deskWidget = DeskWidget(this)
        if (savedInstanceState == null) {
            deskWidget.cancel()
            deskWidget.ensureDefault()
        }
        widgetId = if (deskWidget.valid()) deskWidget.id else -1
        favorites = prefs.getString("favorites", null)?.split("|")?.filter { it.isNotBlank() } ?: defaultFavorites
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { chooseApps = false; chooseWidget = false }
        })
        setContent { NoLauncherTheme { Desk() } }
    }

    override fun onStart() {
        super.onStart()
        runCatching { deskWidget.host.startListening() }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        val sticky = ContextCompat.registerReceiver(this, systemReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        updateBattery(sticky)
        updateWifi()
        runCatching {
            getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(networkCallback)
        }
        clockJob = scope.launch {
            while (isActive) {
                now = ZonedDateTime.now()
                delay(60_000 - System.currentTimeMillis() % 60_000)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        now = ZonedDateTime.now()
        refreshDeviceStatus()
        if (!deskWidget.valid()) deskWidget.ensureDefault()
        widgetId = if (deskWidget.valid()) deskWidget.id else -1
        scope.launch {
            apps = withContext(Dispatchers.IO) {
                packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                    .filter { it.activityInfo.packageName !in setOf(packageName, "com.saranomy.nolauncher", "com.saranomy.nolauncher.wave") }
                    .distinctBy { it.activityInfo.packageName }
                    .mapNotNull { ri -> runCatching { DeskApp(ri.activityInfo.packageName, ri.loadLabel(packageManager).toString(), ri.loadIcon(packageManager).toBitmap(96, 96)) }.getOrNull() }
                    .sortedBy { it.label }
            }
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); chooseApps = false; chooseWidget = false }
    override fun onStop() {
        clockJob?.cancel()
        runCatching { unregisterReceiver(systemReceiver) }
        runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(networkCallback) }
        runCatching { deskWidget.host.stopListening() }
        super.onStop()
    }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    private fun refreshDeviceStatus() {
        updateBattery(registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        updateWifi()
    }

    private fun updateBattery(intent: Intent?) {
        if (intent == null) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level >= 0 && scale > 0) batteryPct = (level * 100) / scale
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        batteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    }

    private fun updateWifi() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        wifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }

    private fun message(text: String) { Toast.makeText(this, text, Toast.LENGTH_LONG).show() }
    private fun openApp(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null) { message("尚未安裝這個應用程式。"); return }
        try { startActivity(intent) } catch (_: Exception) { message("暫時無法開啟應用程式。") }
    }

    private fun bindWidget(info: AppWidgetProviderInfo) {
        chooseWidget = false
        pendingProvider = info.provider
        try {
            deskWidget.allocate()
            if (deskWidget.bindAllowed(info.provider)) configureWidget(info.provider)
            else startActivityForResult(deskWidget.bindIntent(info.provider), 701)
        } catch (_: Exception) {
            deskWidget.cancel()
            pendingProvider = null
            message("無法加入桌面小工具，請稍後重試。")
        }
    }

    private fun configureWidget(expectedProvider: ComponentName?) {
        val info = deskWidget.manager.getAppWidgetInfo(deskWidget.pending)
        if (info == null || (expectedProvider != null && info.provider != expectedProvider)) {
            deskWidget.cancel()
            pendingProvider = null
            return
        }
        if (info.configure == null) finishWidget()
        else try { deskWidget.host.startAppWidgetConfigureActivityForResult(this, deskWidget.pending, 0, 702, null) }
        catch (_: Exception) {
            deskWidget.cancel()
            pendingProvider = null
            message("無法開啟這個小工具的設定頁面。")
        }
    }

    private fun finishWidget() {
        deskWidget.accept()
        pendingProvider = null
        widgetId = deskWidget.id
        widgetRefresh++
    }

    @Deprecated("Activity result bridge for provider-owned widget configuration")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode !in setOf(701, 702)) return
        if (resultCode != Activity.RESULT_OK) {
            deskWidget.cancel()
            pendingProvider = null
            return
        }
        try { if (requestCode == 701) configureWidget(pendingProvider) else finishWidget() }
        catch (_: Exception) {
            deskWidget.cancel()
            pendingProvider = null
            message("小工具尚未完成設定，可重新選擇。")
        }
    }

    @Composable private fun Desk() {
        Surface(color = Color.White, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                TopHeader()
                HorizontalDivider(thickness = 2.dp, color = InkTheme.HeaderRule)
                Spacer(Modifier.height(14.dp))
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Hero()
                    WidgetCard()
                    FavoritesCard()
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
        if (chooseApps) AppPicker()
        if (chooseWidget) WidgetPicker()
    }

    @Composable private fun TopHeader() {
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val bat = if (batteryPct >= 0) "${if (batteryCharging) "充電中 " else "電量 "}$batteryPct%" else ""
            val net = if (wifiConnected) "Wi-Fi 已連線" else "無 Wi-Fi"
            val statusLine = listOf(bat, net).filter { it.isNotEmpty() }.joinToString(" · ")
            Text(
                statusLine,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = InkTheme.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            HeaderAction("重新整理") { now = ZonedDateTime.now(); refreshDeviceStatus(); weatherRefresh++; widgetRefresh++ }
            Box(Modifier.padding(horizontal = 2.dp).width(1.5.dp).height(14.dp).background(InkTheme.Divider))
            HeaderAction("全部 App") { startActivity(Intent(this@DashboardActivity, NoLauncher::class.java)) }
        }
    }

    @Composable private fun Hero() {
        Row(
            Modifier
                .fillMaxWidth()
                .border(1.5.dp, InkTheme.CardBorder, RoundedCornerShape(InkTheme.Radius))
                .clip(RoundedCornerShape(InkTheme.Radius))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(
                    now.format(DateTimeFormatter.ofPattern("M月d日 · EEEE", Locale.TAIWAN)),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = InkTheme.SubInk
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    now.format(DateTimeFormatter.ofPattern("HH:mm")),
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 46.sp,
                    color = InkTheme.Ink
                )
            }
            Box(Modifier.padding(horizontal = 14.dp).width(1.5.dp).height(68.dp).background(InkTheme.Divider))
            WeatherPanel(now, weatherRefresh, Modifier.weight(1f))
        }
    }

    @Composable private fun WidgetCard() {
        val info = remember(widgetId, widgetRefresh) { deskWidget.info() }
        val subtitle = info?.let { "${deskWidget.appLabel(it)} · ${deskWidget.widgetLabel(it)}" } ?: "未選擇小工具"
        SectionCard("繼續閱讀", subtitle, {
            if (widgetId < 0 || info == null) {
                SectionAction("選擇小工具") { chooseWidget = true }
            } else {
                SectionAction("更換") { chooseWidget = true }
                Box(Modifier.padding(horizontal = 2.dp).width(1.5.dp).height(12.dp).background(InkTheme.Divider))
                SectionAction("移除") { deskWidget.remove(userInitiated = true); widgetId = -1 }
            }
        }) {
            if (widgetId < 0 || info == null) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    Text("可將 Readest 閱讀進度或任意系統小工具固定於此。", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = InkTheme.Ink)
                    Spacer(Modifier.height(4.dp))
                    Text("點擊右上「選擇小工具」即可綁定。", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = InkTheme.SubInk)
                }
            } else key(widgetId, widgetRefresh) {
                AndroidView(factory = {
                    deskWidget.view().apply {
                        setPadding(0, 0, 0, 0)
                        addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                                val density = resources.displayMetrics.density
                                val w = ((right - left) / density).toInt().coerceAtLeast(1)
                                val h = ((bottom - top) / density).toInt().coerceAtLeast(1)
                                updateAppWidgetSize(null, w, h, w, h)
                            }
                        }
                    }
                }, modifier = Modifier.fillMaxWidth().height(176.dp))
            }
        }
    }

    @Composable private fun SectionCard(
        title: String,
        subtitle: String,
        actions: @Composable RowScope.() -> Unit,
        modifier: Modifier = Modifier,
        content: @Composable ColumnScope.() -> Unit
    ) {
        Column(
            modifier
                .fillMaxWidth()
                .border(1.5.dp, InkTheme.CardBorder, RoundedCornerShape(InkTheme.Radius))
                .clip(RoundedCornerShape(InkTheme.Radius))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            ) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = InkTheme.Ink)
                    if (subtitle.isNotEmpty()) {
                        Text(
                            " · $subtitle",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = InkTheme.SubInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
                actions()
            }
            HorizontalDivider(thickness = 1.dp, color = InkTheme.Divider)
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), content = content)
        }
    }

    @Composable private fun FavoritesCard() {
        val chosen = favorites.mapNotNull { pkg -> apps.find { it.packageName == pkg } }.take(6)
        SectionCard("常用應用", if (chosen.isEmpty()) "尚未選取" else "${chosen.size} 個", {
            SectionAction("編輯") { chooseApps = true }
        }) {
            if (chosen.isEmpty()) {
                Text("點擊右上「編輯」加入常用閱讀器與工具。", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = InkTheme.SubInk)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    chosen.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { app ->
                                Column(
                                    Modifier.weight(1f).clickable { openApp(app.packageName) }.padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Image(
                                        app.icon.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier.size(48.dp),
                                        colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(app.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = InkTheme.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }

    @Composable private fun HeaderAction(label: String, action: () -> Unit) {
        TextButton(onClick = action, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = InkTheme.Ink)
        }
    }

    @Composable private fun SectionAction(label: String, action: () -> Unit) {
        TextButton(onClick = action, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = InkTheme.Ink)
        }
    }

    @Composable private fun AppPicker() {
        val installedPkgs = remember(apps) { apps.map { it.packageName }.toSet() }
        var chosen by remember(favorites, installedPkgs) { mutableStateOf(favorites.filter { it in installedPkgs }) }
        AlertDialog(
            onDismissRequest = { chooseApps = false },
            containerColor = Color.White,
            titleContentColor = InkTheme.Ink,
            textContentColor = InkTheme.Ink,
            title = { Text("常用應用（最多六個）", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState())) {
                    apps.forEach { app ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                if (app.packageName in chosen) chosen = chosen - app.packageName
                                else if (chosen.size < 6) chosen = chosen + app.packageName
                                else message("請先取消一個 App，再加入新的。")
                            }.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = app.packageName in chosen,
                                onCheckedChange = { yes ->
                                    if (!yes) chosen = chosen - app.packageName
                                    else if (chosen.size < 6) chosen = chosen + app.packageName
                                    else message("請先取消一個 App，再加入新的。")
                                },
                                colors = CheckboxDefaults.colors(checkedColor = InkTheme.Ink, uncheckedColor = InkTheme.Ink, checkmarkColor = Color.White)
                            )
                            Text(app.label, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = InkTheme.Ink)
                        }
                    }
                }
            },
            confirmButton = {
                SectionAction("儲存") {
                    favorites = chosen
                    prefs.edit().putString("favorites", chosen.joinToString("|")).apply()
                    chooseApps = false
                }
            },
            dismissButton = { SectionAction("取消") { chooseApps = false } }
        )
    }

    @Composable private fun WidgetPicker() {
        val providers = remember { deskWidget.providers() }
        AlertDialog(
            onDismissRequest = { chooseWidget = false },
            containerColor = Color.White,
            titleContentColor = InkTheme.Ink,
            textContentColor = InkTheme.Ink,
            title = { Text("選擇桌面小工具", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState())) {
                    if (providers.isEmpty()) Text("目前沒有可用的桌面小工具。", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = InkTheme.SubInk)
                    providers.forEachIndexed { idx, info ->
                        if (idx > 0) HorizontalDivider(thickness = 1.dp, color = InkTheme.Divider)
                        Column(Modifier.fillMaxWidth().clickable { bindWidget(info) }.padding(vertical = 12.dp)) {
                            Text(deskWidget.appLabel(info), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = InkTheme.Ink)
                            Text(deskWidget.widgetLabel(info), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = InkTheme.SubInk)
                        }
                    }
                }
            },
            confirmButton = { SectionAction("關閉") { chooseWidget = false } }
        )
    }
}
