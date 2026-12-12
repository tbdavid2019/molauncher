// molauncher contributors: added or modified for the reading dashboard, 2026-12-13. SPDX-License-Identifier: Apache-2.0
package com.saranomy.nolauncher

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.ImageView

/** Generic Android AppWidget host for the e-ink dashboard (defaults to Readest if installed). */
class DeskWidget(private val activity: Activity) {
    companion object {
        const val HOST_ID = 70801
        val READEST_READING = ComponentName("com.bilingify.readest", "com.readest.native_bridge.ReadingWidgetProvider")
    }

    private val prefs = activity.getSharedPreferences("reading_widget", Context.MODE_PRIVATE)
    val manager: AppWidgetManager = AppWidgetManager.getInstance(activity)
    val host = object : AppWidgetHost(activity, HOST_ID) {
        override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo): AppWidgetHostView =
            DeskWidgetHostView(context)
    }

    var id: Int
        get() = prefs.getInt("active", -1)
        private set(value) { prefs.edit().putInt("active", value).apply() }

    var pending: Int
        get() = prefs.getInt("pending", -1)
        private set(value) { prefs.edit().putInt("pending", value).apply() }

    private var userRemoved: Boolean
        get() = prefs.getBoolean("user_removed", false)
        set(value) { prefs.edit().putBoolean("user_removed", value).apply() }

    fun info(): AppWidgetProviderInfo? = if (id != -1) manager.getAppWidgetInfo(id) else null
    fun valid(): Boolean = info() != null

    fun providers(): List<AppWidgetProviderInfo> = manager.installedProviders
        .filter { it.provider.packageName != activity.packageName }
        .sortedWith(compareByDescending<AppWidgetProviderInfo> { it.provider == READEST_READING }
            .thenByDescending { it.provider.packageName == "com.bilingify.readest" }
            .thenBy { appLabel(it) }
            .thenBy { widgetLabel(it) })

    fun appLabel(providerInfo: AppWidgetProviderInfo): String = runCatching {
        val appInfo = activity.packageManager.getApplicationInfo(providerInfo.provider.packageName, 0)
        activity.packageManager.getApplicationLabel(appInfo).toString()
    }.getOrDefault(providerInfo.provider.packageName)

    fun widgetLabel(providerInfo: AppWidgetProviderInfo): String =
        providerInfo.loadLabel(activity.packageManager)?.toString()?.takeIf { it.isNotBlank() }
            ?: providerInfo.provider.shortClassName

    fun allocate(): Int {
        cancel()
        pending = host.allocateAppWidgetId()
        return pending
    }

    fun options() = Bundle().apply {
        putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, AppWidgetProviderHome)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 650)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 260)
    }

    private val AppWidgetProviderHome = 1

    fun bindAllowed(provider: ComponentName): Boolean =
        manager.bindAppWidgetIdIfAllowed(pending, provider, options())

    fun bindIntent(provider: ComponentName) = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending)
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, options())
    }

    fun accept() {
        check(pending != -1 && manager.getAppWidgetInfo(pending) != null)
        if (id != -1 && id != pending) host.deleteAppWidgetId(id)
        id = pending
        pending = -1
        userRemoved = false
    }

    fun cancel() {
        if (pending != -1) host.deleteAppWidgetId(pending)
        pending = -1
    }

    fun remove(userInitiated: Boolean = false) {
        cancel()
        if (id != -1) host.deleteAppWidgetId(id)
        id = -1
        if (userInitiated) userRemoved = true
    }

    /** Automatically bind Readest ReadingWidgetProvider once if available and granted. */
    fun ensureDefault(): Boolean {
        if (valid() || userRemoved) return false
        val target = providers().firstOrNull { it.provider == READEST_READING } ?: return false
        return runCatching {
            allocate()
            if (bindAllowed(target.provider) && manager.getAppWidgetInfo(pending)?.configure == null) {
                accept()
                true
            } else {
                cancel()
                false
            }
        }.getOrElse {
            cancel()
            false
        }
    }

    fun view(): AppWidgetHostView = host.createView(activity, id, info())
}

/** Keeps hosted widget covers/images monochrome on e-ink without overriding widget layout. */
private class DeskWidgetHostView(context: Context) : AppWidgetHostView(context) {
    private val grayscale = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    private val beforeDraw = ViewTreeObserver.OnPreDrawListener {
        applyGrayscale(this)
        true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(beforeDraw)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(beforeDraw)
        super.onDetachedFromWindow()
    }

    private fun applyGrayscale(view: View) {
        if (view is ImageView && view.colorFilter !== grayscale) {
            view.colorFilter = grayscale
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) applyGrayscale(view.getChildAt(i))
        }
    }
}
