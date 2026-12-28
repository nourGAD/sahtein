package com.nourgad.sahtein.notify

import com.nourgad.sahtein.domain.FastDay
import com.nourgad.sahtein.domain.Platform
import com.nourgad.sahtein.domain.Ramadan
import com.nourgad.sahtein.domain.clockLabel
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nourgad.sahtein.MainActivity
import com.nourgad.sahtein.R
import com.nourgad.sahtein.data.AppDb
import com.nourgad.sahtein.data.Prefs
import com.nourgad.sahtein.data.Repo
import com.nourgad.sahtein.data.Stats
import com.nourgad.sahtein.data.todayEpoch
import com.nourgad.sahtein.data.waterSchedule
import com.nourgad.sahtein.data.waterTarget
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.domain.S
import com.nourgad.sahtein.domain.slotName
import com.nourgad.sahtein.domain.Tips
import com.nourgad.sahtein.domain.Motivation
import com.nourgad.sahtein.domain.MotivationFacts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

object Alarms {
    const val CHANNEL = "meals"
    const val CHANNEL_WATER = "water"
    const val EXTRA_TYPE = "type"
    const val EXTRA_SLOT = "slot"
    const val EXTRA_OPEN = "open"

    const val MEAL = "meal"
    const val SNOOZED = "snoozed"
    const val FOLLOW_UP = "followup"
    const val SUMMARY = "summary"
    const val ACTION_SNOOZE = "snooze"
    const val ACTION_SKIP = "skip"
    const val WATER = "water"
    const val ACTION_WATER = "water_add"
    const val TIP = "tip"
    const val MEASURE = "measure"
    const val SUPPLEMENT = "supp"
    const val ACTION_TAKEN = "supp_taken"
    const val MOTIVATE = "motivate"
    const val FAST_END = "fast_end"
    const val FAST_START = "fast_start"
    const val SUHOOR = "suhoor"
    const val IFTAR = "iftar"

    private const val SUMMARY_CODE = 900_000
    private const val WATER_CODE = 910_001
    private const val TIP_CODE = 910_002
    private const val MEASURE_CODE = 910_003
    private const val WATER_ACTION_CODE = 910_004
    private const val SUPP_BASE = 920_000
    private const val MOTIVATE_CODE = 910_005
    private const val FAST_END_CODE = 910_006
    private const val FAST_START_CODE = 910_007
    private const val SUHOOR_CODE = 910_008
    private const val IFTAR_CODE = 910_009

    const val NOTIF_WATER = 5001
    const val NOTIF_TIP = 5002
    const val NOTIF_MEASURE = 5003
    const val NOTIF_SUPP_BASE = 6000
    const val NOTIF_MOTIVATE = 5004
    const val NOTIF_FAST = 5005
    const val NOTIF_RAMADAN = 5006

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val arabic = Prefs.isArabic(context)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, if (arabic) "تنبيهات الوجبات" else "Meal reminders", NotificationManager.IMPORTANCE_HIGH)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WATER, if (arabic) "الماية والمكملات والنصايح" else "Water, supplements & tips",
                NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    private fun code(slotId: Long, kind: Int) = (slotId * 10 + kind).toInt()

    fun canExact(context: Context): Boolean {
        val am = context.getSystemService(AlarmManager::class.java)
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
    }

    private fun pending(context: Context, code: Int, type: String, slotId: Long): PendingIntent {
        val i = Intent(context, MealAlarmReceiver::class.java)
            .putExtra(EXTRA_TYPE, type).putExtra(EXTRA_SLOT, slotId)
            .setAction("sahtein.$type.$slotId")
        return PendingIntent.getBroadcast(context, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun setAt(context: Context, atMillis: Long, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        if (canExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        } else {
            am.setWindow(AlarmManager.RTC_WAKEUP, atMillis, 5 * 60_000L, pi)
        }
    }

    private fun nextAt(minuteOfDay: Int): Long {
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        val now = LocalDateTime.now()
        var t = now.toLocalDate().atTime(m / 60, m % 60)
        if (!t.isAfter(now)) t = t.plusDays(1)
        return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    /** Next of several daily times (minute of day). */
    private fun nextOf(minutes: List<Int>): Long? = minutes.minOfOrNull { nextAt(it) }

    private fun nextWeekly(day: DayOfWeek, minuteOfDay: Int): Long {
        val now = LocalDateTime.now()
        var t = now.toLocalDate().with(TemporalAdjusters.nextOrSame(day)).atTime(minuteOfDay / 60, minuteOfDay % 60)
        if (!t.isAfter(now)) t = t.plusWeeks(1)
        return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    suspend fun scheduleAll(context: Context) {
        val dao = AppDb.get(context).dao()
        val profile = dao.profileNow() ?: return
        val am = context.getSystemService(AlarmManager::class.java)
        val s = Prefs.settings(context)

        val ramadan = Prefs.ramadanOn(context)
        for (slot in dao.slotsNow()) {
            val pi = pending(context, code(slot.id, 1), MEAL, slot.id)
            // In Ramadan mode the suhoor/iftar reminders replace the daytime meal reminders.
            if (slot.reminderOn && !ramadan) setAt(context, nextAt(slot.minuteOfDay - slot.remindBefore), pi) else am.cancel(pi)
        }
        scheduleRamadan(context)
        setAt(context, nextAt(profile.summaryMinute), pending(context, SUMMARY_CODE, SUMMARY, 0))

        val water = pending(context, WATER_CODE, WATER, 0)
        if (s.waterOn && ramadan) {
            // Water between iftar and suhoor: every 75 minutes after Maghrib, four times.
            val t = ramadanTimes(context, todayEpoch())
            nextOf((1..4).map { t.maghrib + it * 75 })?.let { setAt(context, it, water) }
        } else if (s.waterOn) {
            nextOf(waterSchedule(s, waterTarget(s, profile.currentWeight)))?.let { setAt(context, it, water) }
        } else am.cancel(water)

        val tip = pending(context, TIP_CODE, TIP, 0)
        if (s.tipsOn) setAt(context, nextAt(s.tipMinute), tip) else am.cancel(tip)

        val measure = pending(context, MEASURE_CODE, MEASURE, 0)
        if (s.measurementsOn) setAt(context, nextWeekly(DayOfWeek.FRIDAY, s.measureMinute), measure) else am.cancel(measure)

        for (sup in dao.supplementsNow()) {
            val pi = pending(context, SUPP_BASE + sup.id.toInt(), SUPPLEMENT, sup.id)
            if (s.supplementsOn && sup.enabled) setAt(context, nextAt(sup.minuteOfDay), pi) else am.cancel(pi)
        }

        val motivate = pending(context, MOTIVATE_CODE, MOTIVATE, 0)
        if (s.motivationOn) setAt(context, nextAt(s.motivationMinute), motivate) else am.cancel(motivate)

        scheduleFasting(context)
    }

    fun ramadanTimes(context: Context, day: Long) = Ramadan.times(day, Ramadan.city(Prefs.ramadanCity(context)), Platform.utcOffsetMinutes())

    /** Next suhoor (45 min before Fajr) and iftar (Maghrib) reminders, computed for the day they fall on. */
    fun scheduleRamadan(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        val suhoor = pending(context, SUHOOR_CODE, SUHOOR, 0)
        val iftar = pending(context, IFTAR_CODE, IFTAR, 0)
        if (!Prefs.ramadanOn(context)) { am.cancel(suhoor); am.cancel(iftar); return }
        val now = System.currentTimeMillis()
        fun nextFor(pick: (FastDay) -> Int): Long {
            val today = todayEpoch()
            for (d in today..today + 2) {
                val at = java.time.LocalDate.ofEpochDay(d).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() +
                    pick(ramadanTimes(context, d)) * 60_000L
                if (at > now + 30_000) return at
            }
            return now + 86_400_000L
        }
        setAt(context, nextFor { it.suhoorReminder }, suhoor)
        setAt(context, nextFor { it.maghrib }, iftar)
    }

    /** "Fast goal reached" while fasting, otherwise the daily "start your fast" reminder. */
    fun scheduleFasting(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        val s = Prefs.settings(context)
        val started = Prefs.fastStartedAt(context)
        val end = pending(context, FAST_END_CODE, FAST_END, 0)
        val start = pending(context, FAST_START_CODE, FAST_START, 0)
        if (!s.fastingOn) { am.cancel(end); am.cancel(start); return }
        if (started > 0) {
            val at = started + s.fastHours * 3_600_000L
            if (at > System.currentTimeMillis()) setAt(context, at, end) else am.cancel(end)
            am.cancel(start)
        } else {
            am.cancel(end)
            setAt(context, nextAt(s.fastStartMinute), start)
        }
    }

    fun scheduleIn(context: Context, slotId: Long, type: String, minutes: Int) {
        val kind = if (type == FOLLOW_UP) 2 else 3
        setAt(context, System.currentTimeMillis() + minutes * 60_000L, pending(context, code(slotId, kind), type, slotId))
    }

    fun cancelFollowUp(context: Context, slotId: Long) {
        context.getSystemService(AlarmManager::class.java).cancel(pending(context, code(slotId, 2), FOLLOW_UP, slotId))
    }

    fun cancelSupplement(context: Context, id: Long) {
        context.getSystemService(AlarmManager::class.java).cancel(pending(context, SUPP_BASE + id.toInt(), SUPPLEMENT, id))
    }

    suspend fun cancelAll(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        val dao = AppDb.get(context).dao()
        for (slot in dao.slotsNow()) {
            am.cancel(pending(context, code(slot.id, 1), MEAL, slot.id))
            am.cancel(pending(context, code(slot.id, 2), FOLLOW_UP, slot.id))
            am.cancel(pending(context, code(slot.id, 3), SNOOZED, slot.id))
        }
        for (sup in dao.supplementsNow()) cancelSupplement(context, sup.id)
        am.cancel(pending(context, SUMMARY_CODE, SUMMARY, 0))
        am.cancel(pending(context, WATER_CODE, WATER, 0))
        am.cancel(pending(context, TIP_CODE, TIP, 0))
        am.cancel(pending(context, MEASURE_CODE, MEASURE, 0))
        am.cancel(pending(context, MOTIVATE_CODE, MOTIVATE, 0))
        am.cancel(pending(context, FAST_END_CODE, FAST_END, 0))
        am.cancel(pending(context, FAST_START_CODE, FAST_START, 0))
        am.cancel(pending(context, SUHOOR_CODE, SUHOOR, 0))
        am.cancel(pending(context, IFTAR_CODE, IFTAR, 0))
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun openAppIntent(context: Context, open: String, code: Int): PendingIntent {
        val i = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_OPEN, open)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(context, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun actionIntent(context: Context, action: String, slotId: Long): PendingIntent {
        val i = Intent(context, MealAlarmReceiver::class.java)
            .putExtra(EXTRA_TYPE, action).putExtra(EXTRA_SLOT, slotId)
            .setAction("sahtein.$action.$slotId")
        val requestCode = when (action) {
            ACTION_WATER -> WATER_ACTION_CODE
            ACTION_TAKEN -> SUPP_BASE + 5000 + slotId.toInt()
            ACTION_SNOOZE -> code(slotId, 4)
            else -> code(slotId, 5)
        }
        return PendingIntent.getBroadcast(context, requestCode, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

class MealAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra(Alarms.EXTRA_TYPE) ?: return
        val slotId = intent.getLongExtra(Alarms.EXTRA_SLOT, 0)
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handle(context, type, slotId)
            } finally {
                result.finish()
            }
        }
    }

    private suspend fun handle(context: Context, type: String, slotId: Long) {
        val dao = AppDb.get(context).dao()
        val profile = dao.profileNow() ?: return
        val lang = LangCtx(Prefs.isArabic(context), profile.female)
        val nm = NotificationManagerCompat.from(context)
        val notifId = slotId.toInt() + 1
        val today = todayEpoch()
        when (type) {
            Alarms.MEAL, Alarms.SNOOZED -> {
                val slot = dao.slot(slotId) ?: return
                if (dao.logsForNow(today).none { it.slotId == slotId }) {
                    val title = if (type == Alarms.MEAL && slot.remindBefore > 0) {
                        slotName(slot.name, lang).let { n -> lang.pick("$n in ${slot.remindBefore} min 🍽️", "$n كمان ${slot.remindBefore} دقيقة 🍽️") }
                    } else slotName(slot.name, lang) + lang.t(S.mealTime)
                    notify(context, notifId, title, lang.t(S.speak), "log:$slotId", Alarms.CHANNEL) {
                        addAction(0, lang.t(S.snooze), Alarms.actionIntent(context, Alarms.ACTION_SNOOZE, slotId))
                        addAction(0, lang.t(S.skipped), Alarms.actionIntent(context, Alarms.ACTION_SKIP, slotId))
                    }
                    Alarms.scheduleIn(context, slotId, Alarms.FOLLOW_UP, 60 + if (type == Alarms.MEAL) slot.remindBefore else 0)
                }
                if (type == Alarms.MEAL) Alarms.scheduleAll(context) // next day's alarm
            }
            Alarms.FOLLOW_UP -> {
                val slot = dao.slot(slotId) ?: return
                if (dao.logsForNow(today).none { it.slotId == slotId }) {
                    notify(context, notifId, "${lang.t(S.followUp)} ${slotName(slot.name, lang)}", lang.t(S.speak), "log:$slotId", Alarms.CHANNEL)
                }
            }
            Alarms.ACTION_SNOOZE -> {
                nm.cancel(notifId)
                Alarms.cancelFollowUp(context, slotId)
                Alarms.scheduleIn(context, slotId, Alarms.SNOOZED, 15)
            }
            Alarms.ACTION_SKIP -> {
                nm.cancel(notifId)
                Alarms.cancelFollowUp(context, slotId)
            }
            Alarms.SUMMARY -> {
                val logs = dao.logsForNow(today)
                if (logs.isNotEmpty()) {
                    val plan = profile.plan()
                    val st = Stats.day(today, logs, dao.slotsNow(), plan, profile, emptyList())
                    val body = "${st.kcal.toInt()} / ${plan.targetKcal} ${lang.t(S.kcal)} · ${lang.t(S.protein)} ${st.protein.toInt()}/${plan.proteinG} ${lang.t(S.g)}"
                    notify(context, 777, lang.t(S.dailySummary), body, "summary", Alarms.CHANNEL)
                }
                Alarms.scheduleAll(context)
            }
            Alarms.WATER -> {
                val s = Prefs.settings(context)
                val target = waterTarget(s, profile.currentWeight)
                val drunk = dao.waterForDay(today)
                if (s.waterOn && drunk < target) {
                    notify(context, Alarms.NOTIF_WATER, lang.t(S.waterTime), "$drunk / $target ml 💧", "water", Alarms.CHANNEL_WATER) {
                        addAction(0, "+${s.cupMl} ml", Alarms.actionIntent(context, Alarms.ACTION_WATER, 0))
                    }
                }
                Alarms.scheduleAll(context)
            }
            Alarms.ACTION_WATER -> {
                val s = Prefs.settings(context)
                Repo(context).addWater(s.cupMl)
                nm.cancel(Alarms.NOTIF_WATER)
                com.nourgad.sahtein.widget.TodayWidget.refresh(context)
            }
            Alarms.TIP -> {
                if (Prefs.settings(context).tipsOn) {
                    val tip = Tips.forDay(today)
                    notify(context, Alarms.NOTIF_TIP, "💡 ${lang.t(S.tipOfDay)}", lang.t(tip), "home", Alarms.CHANNEL_WATER, bigText = lang.t(tip))
                }
                Alarms.scheduleAll(context)
            }
            Alarms.MEASURE -> {
                if (Prefs.settings(context).measurementsOn) {
                    notify(context, Alarms.NOTIF_MEASURE, lang.t(S.measureTime), lang.t(S.measureBody), "measure", Alarms.CHANNEL_WATER)
                }
                Alarms.scheduleAll(context)
            }
            Alarms.SUPPLEMENT -> {
                val sup = dao.supplement(slotId) ?: return
                if (Prefs.settings(context).supplementsOn && sup.enabled && dao.supplementTaken(today, sup.id) == 0) {
                    notify(context, Alarms.NOTIF_SUPP_BASE + sup.id.toInt(), "💊 ${sup.name}",
                        listOf(sup.dose, lang.t(S.suppTime)).filter { it.isNotBlank() }.joinToString(" · "), "supplements", Alarms.CHANNEL_WATER) {
                        addAction(0, lang.t(S.taken), Alarms.actionIntent(context, Alarms.ACTION_TAKEN, sup.id))
                    }
                }
                Alarms.scheduleAll(context)
            }
            Alarms.ACTION_TAKEN -> {
                Repo(context).takeSupplement(slotId)
                nm.cancel(Alarms.NOTIF_SUPP_BASE + slotId.toInt())
            }
            Alarms.MOTIVATE -> {
                if (Prefs.settings(context).motivationOn) {
                    val plan = profile.plan()
                    val slots = dao.slotsNow()
                    val logs = dao.logsBetweenNow(today - 400, today)
                    val days = Stats.allDays(logs, slots, plan, profile, dao.allSessions())
                    val logged = days.filter { it.slotsLogged > 0 }.map { it.day }.toSet()
                    val yesterday = days.firstOrNull { it.day == today - 1 }
                    val losing = profile.goalWeight < profile.startWeight
                    val done = if (losing) profile.startWeight - profile.currentWeight else profile.currentWeight - profile.startWeight
                    val reached = if (losing) profile.currentWeight <= profile.goalWeight + 0.05 else profile.currentWeight >= profile.goalWeight - 0.05
                    val msg = Motivation.forDay(today, MotivationFacts(
                        streak = Stats.streak(logged, today), yesterdayLogged = (today - 1) in logged,
                        yesterdayOnTarget = yesterday?.onTarget == true, kgDone = done.coerceAtLeast(0.0),
                        kgLeft = kotlin.math.abs(profile.currentWeight - profile.goalWeight), losing = losing,
                        goalReached = reached && profile.goalWeight != profile.startWeight,
                    ))
                    notify(context, Alarms.NOTIF_MOTIVATE, lang.t(msg.title), lang.t(msg.body).lineSequence().first(), "home",
                        Alarms.CHANNEL_WATER, bigText = lang.t(msg.body))
                }
                Alarms.scheduleAll(context)
            }
            Alarms.FAST_END -> {
                val s = Prefs.settings(context)
                if (s.fastingOn && Prefs.fastStartedAt(context) > 0) {
                    notify(context, Alarms.NOTIF_FAST, lang.t(S.fastDoneTitle), lang.t(S.fastDoneBody), "fasting", Alarms.CHANNEL_WATER)
                }
            }
            Alarms.SUHOOR, Alarms.IFTAR -> {
                if (Prefs.ramadanOn(context)) {
                    val t = Alarms.ramadanTimes(context, today)
                    if (type == Alarms.SUHOOR) notify(context, Alarms.NOTIF_RAMADAN, lang.pick("Suhoor time 🌙", "وقت السحور 🌙"),
                        lang.pick("Fajr at ${clockLabel(t.fajr)}. Eat something filling and drink water.", "الفجر الساعة ${clockLabel(t.fajr)}. كُل حاجة تشبّعك واشرب ماية."),
                        "home", Alarms.CHANNEL)
                    else notify(context, Alarms.NOTIF_RAMADAN, lang.pick("Iftar time 🌅", "مدفع الإفطار 🌅"),
                        lang.pick("Start with water and dates, then log your iftar.", "افطر على ماية وتمر، وبعدين سجّل فطارك."), "home", Alarms.CHANNEL)
                }
                Alarms.scheduleRamadan(context)
            }
            Alarms.FAST_START -> {
                val s = Prefs.settings(context)
                if (s.fastingOn && Prefs.fastStartedAt(context) == 0L) {
                    notify(context, Alarms.NOTIF_FAST, lang.t(S.fastStartTitle), lang.t(S.fastStartBody), "fasting", Alarms.CHANNEL_WATER)
                }
                Alarms.scheduleFasting(context)
            }
        }
    }

    private fun notify(
        context: Context, id: Int, title: String, body: String, open: String, channel: String,
        bigText: String? = null, extra: NotificationCompat.Builder.() -> Unit = {},
    ) {
        if (!Alarms.canNotify(context)) return
        val b = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(if (channel == Alarms.CHANNEL) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(Alarms.openAppIntent(context, open, id))
        if (bigText != null) b.setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
        b.extra()
        try {
            NotificationManagerCompat.from(context).notify(id, b.build())
        } catch (_: SecurityException) {
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Alarms.scheduleAll(context)
            } finally {
                result.finish()
            }
        }
    }
}
