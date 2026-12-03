// molauncher contributors: added or modified for the reading dashboard, 2026-12-03. SPDX-License-Identifier: Apache-2.0
package com.saranomy.nolauncher

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.TextView
import android.widget.ImageView
import android.widget.ListView
import kotlin.math.abs

/** The only widget we bind: the installed Moon+ Reader Pro provider, through OS consent. */
class MoonWidget(private val activity: Activity) {
    companion object {
        const val PACKAGE = "com.flyersoft.moonreaderp"
        val PROVIDER = ComponentName(PACKAGE, "com.flyersoft.components.WidgetProvider")
        const val HOST_ID = 70801
    }
    private val prefs = activity.getSharedPreferences("reading_widget", Context.MODE_PRIVATE)
    val manager: AppWidgetManager = AppWidgetManager.getInstance(activity)
    val host = object : AppWidgetHost(activity, HOST_ID) {
        override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo): AppWidgetHostView =
            ReadingWidgetHostView(context)
    }
    var id: Int
        get() = prefs.getInt("active", -1)
        private set(value) { prefs.edit().putInt("active", value).apply() }
    var pending: Int
        get() = prefs.getInt("pending", -1)
        private set(value) { prefs.edit().putInt("pending", value).apply() }

    fun valid(): Boolean = id != -1 && manager.getAppWidgetInfo(id)?.provider == PROVIDER
    fun available(): Boolean = manager.installedProviders.any { it.provider == PROVIDER }
    fun allocate(): Int {
        cancel()
        pending = host.allocateAppWidgetId()
        return pending
    }
    fun options() = Bundle().apply {
        putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, AppWidgetProviderHome)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 650)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 150)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 230)
    }
    private val AppWidgetProviderHome = 1
    fun bindAllowed(): Boolean = manager.bindAppWidgetIdIfAllowed(pending, PROVIDER, options())
    fun bindIntent() = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending)
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, PROVIDER)
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, options())
    }
    fun accept() {
        check(pending != -1 && manager.getAppWidgetInfo(pending)?.provider == PROVIDER)
        if (id != -1 && id != pending) host.deleteAppWidgetId(id)
        id = pending
        pending = -1
    }
    fun cancel() {
        if (pending != -1) host.deleteAppWidgetId(pending)
        pending = -1
    }
    fun remove() {
        cancel()
        if (id != -1) host.deleteAppWidgetId(id)
        id = -1
    }
    fun view(): AppWidgetHostView = host.createView(activity, id, manager.getAppWidgetInfo(id))

    /** Refresh only our own hosted instance when returning from reading, never poll. */
    fun refresh() {
        if (!valid()) return
        // APPWIDGET_UPDATE is protected on this firmware. A host may invalidate
        // its own collection directly; the provider reloads through its service.
        val resources = activity.packageManager.getResourcesForApplication(PACKAGE)
        val listId = resources.getIdentifier("listView1", "id", PACKAGE)
        if (listId != 0) manager.notifyAppWidgetViewDataChanged(id, listId)
    }
}

/** Restyle the hosted widget; keep the provider's data and click intents. */
private class ReadingWidgetHostView(context: Context) : AppWidgetHostView(context) {
    private val providerResources = runCatching {
        context.packageManager.getResourcesForApplication(MoonWidget.PACKAGE)
    }.getOrNull()
    private fun resourceId(name: String) = providerResources?.getIdentifier(name, "id", MoonWidget.PACKAGE) ?: 0
    private val titleId = resourceId("name")
    private val coverId = resourceId("widgetCover")
    private val whiteBackgroundIds = setOf("historywidget", "topBar", "listView1", "row").map { resourceId(it) }.filter { it != 0 }.toSet()
    private val grayscale = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    private val dividerColor = Color.rgb(221, 221, 221)
    private val beforeDraw = ViewTreeObserver.OnPreDrawListener {
        // Remote collection rows are loaded/recycled asynchronously. Reapply on
        // visible frames only, including after refresh, without a polling timer.
        !styleWidget(this)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(beforeDraw)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(beforeDraw)
        super.onDetachedFromWindow()
    }

    private fun styleWidget(view: View): Boolean {
        var changed = false
        if (view.id in whiteBackgroundIds && (view.background as? ColorDrawable)?.color != Color.WHITE) {
            view.setBackgroundColor(Color.WHITE)
            changed = true
        }
        if (view is TextView && view.currentTextColor != Color.BLACK) {
            view.setTextColor(Color.BLACK)
            changed = true
        }
        if (view is ImageView && coverId != 0 && view.id == coverId && view.colorFilter !== grayscale) {
            view.colorFilter = grayscale
            changed = true
        }
        if (view is ListView && ((view.divider as? ColorDrawable)?.color != dividerColor || view.dividerHeight != 1)) {
            view.divider = ColorDrawable(dividerColor)
            view.dividerHeight = 1
            changed = true
        }
        if (view is TextView && titleId != 0 && view.id == titleId) {
            val target = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 18f, resources.displayMetrics)
            if (abs(view.textSize - target) > 0.5f) {
                view.setTextSize(TypedValue.COMPLEX_UNIT_PX, target)
                changed = true
            }
            if (view.maxLines != 2) { view.maxLines = 2; changed = true }
            // Let the title + progress column grow beyond the cover's height.
            // The provider's row already uses wrap_content.
            val column = view.parent as? ViewGroup
            if (column != null && column.layoutParams.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
                column.layoutParams = column.layoutParams.apply { height = ViewGroup.LayoutParams.WRAP_CONTENT }
                changed = true
            }
        }
        if (view is ViewGroup) for (i in 0 until view.childCount) {
            if (styleWidget(view.getChildAt(i))) changed = true
        }
        return changed
    }
}
