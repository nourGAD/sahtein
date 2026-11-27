package com.nourgad.sahtein.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import com.nourgad.sahtein.R
import com.nourgad.sahtein.data.AppDb
import com.nourgad.sahtein.data.todayEpoch
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.domain.S
import com.nourgad.sahtein.notify.Alarms
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Home-screen widget: calories left today + quick buttons to snap or log a meal. */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { refresh(context) } finally { result.finish() }
        }
    }

    companion object {
        suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isEmpty()) return@withContext
            val dao = AppDb.get(context).dao()
            val profile = dao.profileNow()
            val lang = LangCtx(com.nourgad.sahtein.data.Prefs.isArabic(context), profile?.female == true)
            val views = RemoteViews(context.packageName, R.layout.widget_today)
            if (profile == null) {
                views.setTextViewText(R.id.widget_big, "🍽️")
                views.setTextViewText(R.id.widget_small, lang.t(S.welcome))
            } else {
                val target = profile.plan().targetKcal
                val eaten = dao.logsForNow(todayEpoch()).sumOf { it.kcal }.roundToInt()
                val left = target - eaten
                views.setTextViewText(R.id.widget_big, if (left >= 0) "$left" else "+${-left}")
                views.setTextViewText(R.id.widget_small,
                    "${lang.t(S.kcal)} ${if (left >= 0) lang.t(S.remaining) else lang.t(S.over)} · $eaten / $target")
            }
            views.setTextViewText(R.id.widget_snap, "📸 ${lang.t(S.snap)}")
            views.setTextViewText(R.id.widget_log, "➕ ${lang.t(S.log)}")
            views.setOnClickPendingIntent(R.id.widget_root, Alarms.openAppIntent(context, "home", 8001))
            views.setOnClickPendingIntent(R.id.widget_snap, Alarms.openAppIntent(context, "ai", 8002))
            views.setOnClickPendingIntent(R.id.widget_log, Alarms.openAppIntent(context, "log", 8003))
            manager.updateAppWidget(ids, views)
        }.also { TodayWidgetLarge.refresh(context) }
    }
}

/** Bigger home-screen widget: calories, protein and water with quick buttons (+cup, snap, log). */
class TodayWidgetLarge : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { refresh(context) } finally { result.finish() }
        }
    }

    companion object {
        suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidgetLarge::class.java))
            if (ids.isEmpty()) return@withContext
            val dao = AppDb.get(context).dao()
            val profile = dao.profileNow()
            val lang = LangCtx(com.nourgad.sahtein.data.Prefs.isArabic(context), profile?.female == true)
            val s = com.nourgad.sahtein.data.Prefs.settings(context)
            val views = RemoteViews(context.packageName, R.layout.widget_today_large)
            views.setTextViewText(R.id.wl_title, "🍽️ ${lang.t(S.appName)} · ${lang.t(S.today)}")
            if (profile == null) {
                views.setTextViewText(R.id.wl_big, "🍽️")
                views.setTextViewText(R.id.wl_small, lang.t(S.welcome))
            } else {
                val plan = profile.plan()
                val today = todayEpoch()
                val logs = dao.logsForNow(today)
                val eaten = logs.sumOf { it.kcal }.roundToInt()
                val left = plan.targetKcal - eaten
                val protein = logs.sumOf { it.protein }.roundToInt()
                val waterTarget = com.nourgad.sahtein.data.waterTarget(s, profile.currentWeight)
                val drunk = dao.waterForDay(today)
                views.setTextViewText(R.id.wl_big, if (left >= 0) "$left" else "+${-left}")
                views.setTextViewText(R.id.wl_small,
                    "${lang.t(S.kcal)} ${if (left >= 0) lang.t(S.remaining) else lang.t(S.over)}\n$eaten / ${plan.targetKcal}")
                views.setProgressBar(R.id.wl_kcal_bar, 100, pct(eaten, plan.targetKcal), false)
                views.setTextViewText(R.id.wl_protein, "💪 ${lang.t(S.protein)}  $protein / ${plan.proteinG} ${lang.t(S.g)}")
                views.setProgressBar(R.id.wl_protein_bar, 100, pct(protein, plan.proteinG), false)
                views.setTextViewText(R.id.wl_water, "💧 ${lang.t(S.water)}  $drunk / $waterTarget ml")
                views.setProgressBar(R.id.wl_water_bar, 100, pct(drunk, waterTarget), false)
            }
            views.setTextViewText(R.id.wl_water_btn, "💧 +${s.cupMl}")
            views.setTextViewText(R.id.wl_snap, "📸 ${lang.t(S.snap)}")
            views.setTextViewText(R.id.wl_log, "➕ ${lang.t(S.log)}")
            views.setOnClickPendingIntent(R.id.wl_root, Alarms.openAppIntent(context, "home", 8011))
            views.setOnClickPendingIntent(R.id.wl_water_btn, Alarms.actionIntent(context, Alarms.ACTION_WATER, 0))
            views.setOnClickPendingIntent(R.id.wl_snap, Alarms.openAppIntent(context, "ai", 8012))
            views.setOnClickPendingIntent(R.id.wl_log, Alarms.openAppIntent(context, "log", 8013))
            manager.updateAppWidget(ids, views)
        }

        private fun pct(v: Int, max: Int) = if (max <= 0) 0 else (v * 100 / max).coerceIn(0, 100)
    }
}
