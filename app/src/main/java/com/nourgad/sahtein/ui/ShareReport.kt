package com.nourgad.sahtein.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nourgad.sahtein.data.Profile
import com.nourgad.sahtein.data.Stats
import com.nourgad.sahtein.data.Weekly
import com.nourgad.sahtein.data.displayName
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.domain.S
import com.nourgad.sahtein.domain.slotName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

enum class ReportKind { DAY, WEEK, MONTH }

data class ReportMeal(val slot: String, val kcal: Int, val items: List<Pair<String, Int>>)
data class ReportDay(val date: LocalDate, val kcal: Int, val protein: Int, val onTarget: Boolean, val workouts: Int)

data class ReportData(
    val kind: ReportKind,
    val title: String,
    val period: String,
    val summary: List<Pair<String, String>>,
    val meals: List<ReportMeal>,
    val days: List<ReportDay>,
    val topFoods: List<Pair<String, Int>>,
    val fileName: String,
)

/** Builds daily / weekly / monthly reports and shares them as text, PDF or print-out. */
object ShareReport {
    fun build(vm: AppVM, profile: Profile, kind: ReportKind, anchor: LocalDate, lang: LangCtx): ReportData {
        val today = LocalDate.now()
        val (from, to) = when (kind) {
            ReportKind.DAY -> anchor to anchor
            ReportKind.WEEK -> Weekly.weekStart(anchor).let { it to minOf(it.plusDays(6), today) }
            ReportKind.MONTH -> YearMonth.from(anchor).let { it.atDay(1) to minOf(it.atEndOfMonth(), today) }
        }
        val f = from.toEpochDay()
        val t = to.toEpochDay()
        val plan = profile.plan()
        val slots = vm.slots.value
        val logs = vm.allLogs.value.filter { it.epochDay in f..t }
        val sessions = vm.sessions.value.filter { it.epochDay in f..t }
        val water = vm.water.value.filter { it.epochDay in f..t }
        val weights = vm.weights.value.filter { it.epochDay in f..t }.sortedBy { it.epochDay }
        val stats = (f..t).map { Stats.day(it, logs, slots, plan, profile, sessions) }
        val logged = stats.filter { it.kcal > 0 }
        val kcalWord = lang.t(S.kcal)

        val summary = mutableListOf<Pair<String, String>>()
        if (kind == ReportKind.DAY) {
            val d = stats.first()
            summary += lang.t(S.eaten) to "${d.kcal.roundToInt()} / ${plan.targetKcal} $kcalWord"
            summary += lang.t(S.protein) to "${d.protein.roundToInt()} / ${plan.proteinG} ${lang.t(S.g)}"
            summary += lang.pick("Carbs · Fat", "كارب · دهون") to "${d.carbs.roundToInt()} · ${d.fat.roundToInt()} ${lang.t(S.g)}"
            summary += lang.pick("Result", "النتيجة") to when {
                d.kcal <= 0 -> "—"
                d.onTarget -> lang.pick("On target 🎯", "في الهدف 🎯")
                d.kcal > plan.targetKcal -> lang.pick("Over by ${(d.kcal - plan.targetKcal).roundToInt()}", "زيادة ${(d.kcal - plan.targetKcal).roundToInt()}")
                else -> lang.pick("Under by ${(plan.targetKcal - d.kcal).roundToInt()}", "أقل بـ ${(plan.targetKcal - d.kcal).roundToInt()}")
            }
        } else {
            summary += lang.pick("Days logged", "أيام التسجيل") to "${logged.size} / ${stats.size}"
            summary += lang.t(S.avgPerDay) to if (logged.isEmpty()) "—" else "${(logged.sumOf { it.kcal } / logged.size).roundToInt()} / ${plan.targetKcal} $kcalWord"
            summary += lang.t(S.daysOnTarget) to "${logged.count { it.onTarget }}"
            summary += lang.t(S.avgProtein) to if (logged.isEmpty()) "—" else "${(logged.sumOf { it.protein } / logged.size).roundToInt()} / ${plan.proteinG} ${lang.t(S.g)}"
        }
        if (water.isNotEmpty()) {
            val days = water.map { it.epochDay }.distinct().size
            summary += lang.t(S.water) to "${water.sumOf { it.ml } / days} ${lang.t(S.ml)}${if (kind == ReportKind.DAY) "" else " / " + lang.pick("day", "يوم")}"
        }
        summary += lang.t(S.workoutsDone) to "${sessions.size}${if (sessions.isNotEmpty()) " (${sessions.sumOf { it.minutes }} min)" else ""}"
        if (weights.isNotEmpty()) {
            summary += lang.t(S.weight) to if (weights.size == 1) "${fmt(weights.first().kg)} ${lang.t(S.kg)}"
            else "${fmt(weights.first().kg)} → ${fmt(weights.last().kg)} ${lang.t(S.kg)}"
        }

        val meals = if (kind != ReportKind.DAY) emptyList() else slots.mapNotNull { s ->
            val items = logs.filter { it.slotId == s.id }
            if (items.isEmpty()) null
            else ReportMeal(slotName(s.name, lang), items.sumOf { it.kcal }.roundToInt(),
                items.map { it.displayName(lang.arabic) to it.kcal.roundToInt() })
        }
        val dayRows = if (kind == ReportKind.DAY) emptyList() else stats.map {
            ReportDay(LocalDate.ofEpochDay(it.day), it.kcal.roundToInt(), it.protein.roundToInt(), it.onTarget, it.workouts)
        }
        val top = if (kind == ReportKind.DAY) emptyList()
        else logs.groupBy { it.displayName(lang.arabic) }.map { it.key to it.value.size }.sortedByDescending { it.second }.take(5)

        val dFmt = DateTimeFormatter.ofPattern("d MMM yyyy")
        val period = when (kind) {
            ReportKind.DAY -> from.format(DateTimeFormatter.ofPattern("EEEE d MMM yyyy"))
            ReportKind.WEEK -> "${from.format(DateTimeFormatter.ofPattern("d MMM"))} – ${to.format(dFmt)}"
            ReportKind.MONTH -> from.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
        }
        val title = when (kind) {
            ReportKind.DAY -> lang.pick("Daily report", "تقرير اليوم")
            ReportKind.WEEK -> lang.t(S.weeklyReport)
            ReportKind.MONTH -> lang.t(S.monthlyReport)
        }
        return ReportData(kind, title, period, summary, meals, dayRows, top, "sahtein-${kind.name.lowercase()}-$from.pdf")
    }

    /** WhatsApp-friendly text. */
    fun text(r: ReportData, lang: LangCtx): String = buildString {
        appendLine("🍽️ ${lang.t(S.appName)} · ${r.title}")
        appendLine("📅 ${r.period}")
        appendLine()
        r.summary.forEach { (k, v) -> appendLine("• $k: $v") }
        if (r.meals.isNotEmpty()) {
            appendLine()
            r.meals.forEach { m ->
                appendLine("🍴 ${m.slot} (${m.kcal} ${lang.t(S.kcal)})")
                m.items.forEach { (n, k) -> appendLine("   - $n · $k") }
            }
        }
        if (r.days.isNotEmpty() && r.kind == ReportKind.WEEK) {
            appendLine()
            r.days.forEach { d ->
                val mark = if (d.kcal == 0) "⚪" else if (d.onTarget) "🟢" else "🟠"
                appendLine("$mark ${d.date.format(DateTimeFormatter.ofPattern("EEE d/M"))}: ${if (d.kcal == 0) "—" else "${d.kcal} ${lang.t(S.kcal)}"}${if (d.workouts > 0) " · 🏋️" else ""}")
            }
        }
        if (r.topFoods.isNotEmpty()) {
            appendLine()
            appendLine("⭐ ${lang.t(S.topFoods)}: ${r.topFoods.joinToString("، ") { it.first }}")
        }
        appendLine()
        append(lang.pick("Tracked with Sahtein:\n${com.nourgad.sahtein.domain.StoreLinks.text(false)}", "متسجل على تطبيق صحتين:\n${com.nourgad.sahtein.domain.StoreLinks.text(true)}"))
    }

    /** A4 PDF (several pages if needed) in the app cache, ready to share or print. */
    suspend fun pdf(context: Context, r: ReportData, lang: LangCtx, profile: Profile): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val rtl = lang.arabic
        val left = 48f
        val right = 547f
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 22f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(31, 122, 90) }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13f; color = Color.rgb(27, 31, 29) }
        val muted = Paint(text).apply { color = Color.rgb(95, 107, 102); textSize = 11f }
        val bold = Paint(text).apply { typeface = Typeface.DEFAULT_BOLD }
        val line = Paint().apply { color = Color.rgb(220, 226, 223); strokeWidth = 1f }
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create())
            y = 60f
        }
        fun ensure(h: Float) { if (y + h > 800f) newPage() }
        fun at(p: Paint, s: String, start: Boolean = true, dx: Float = 0f) {
            val alignStart = if (rtl) Paint.Align.RIGHT else Paint.Align.LEFT
            val alignEnd = if (rtl) Paint.Align.LEFT else Paint.Align.RIGHT
            p.textAlign = if (start) alignStart else alignEnd
            val x = if (start == !rtl) left + dx else right - dx
            page!!.canvas.drawText(s, x, y, p)
        }
        fun rule() { page!!.canvas.drawLine(left, y - 14f, right, y - 14f, line) }

        newPage()
        at(title, "${lang.t(S.appName)} · ${r.title}"); y += 20f
        at(muted, r.period); y += 16f
        at(muted, "${lang.t(S.dailyTarget)}: ${profile.plan().targetKcal} ${lang.t(S.kcal)}"); y += 30f
        r.summary.forEach { (k, v) -> ensure(22f); at(text, k); at(bold, v, start = false); y += 22f }
        if (r.meals.isNotEmpty()) {
            y += 12f
            r.meals.forEach { m ->
                ensure(40f)
                y += 6f; rule()
                at(bold, m.slot); at(bold, "${m.kcal} ${lang.t(S.kcal)}", start = false); y += 20f
                m.items.forEach { (n, k) -> ensure(18f); at(text, n, dx = 12f); at(muted, "$k", start = false); y += 18f }
            }
        }
        if (r.days.isNotEmpty()) {
            y += 16f; ensure(40f)
            at(bold, lang.pick("Day by day", "يوم بيوم")); y += 22f
            r.days.forEach { d ->
                ensure(18f)
                at(text, d.date.format(DateTimeFormatter.ofPattern("EEE d MMM")))
                at(if (d.onTarget) bold else text,
                    if (d.kcal == 0) "—" else "${d.kcal} ${lang.t(S.kcal)} · ${d.protein} ${lang.t(S.g)}${if (d.onTarget) " ✓" else ""}${if (d.workouts > 0) " · ${d.workouts}🏋" else ""}",
                    start = false)
                y += 18f
            }
        }
        if (r.topFoods.isNotEmpty()) {
            y += 16f; ensure(30f)
            at(bold, lang.t(S.topFoods)); y += 20f
            r.topFoods.forEach { (n, k) -> ensure(18f); at(text, n); at(text, "×$k", start = false); y += 18f }
        }
        y += 24f; ensure(20f)
        at(muted, lang.t(S.disclaimer))
        doc.finishPage(page!!)
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, r.fileName)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    fun shareText(context: Context, s: String, lang: LangCtx) {
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, s), lang.t(S.share)))
    }

    fun copy(context: Context, s: String, lang: LangCtx) {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Sahtein", s))
        Toast.makeText(context, lang.pick("Copied", "اتنسخ"), Toast.LENGTH_SHORT).show()
    }

    fun shareFile(context: Context, file: File, lang: LangCtx) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val i = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(i, lang.t(S.share)))
    }

    fun print(context: Context, file: File, jobName: String) {
        val pm = context.getSystemService(PrintManager::class.java) ?: return
        pm.print(jobName, object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?, cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback, extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) { callback.onLayoutCancelled(); return }
                callback.onLayoutFinished(
                    PrintDocumentInfo.Builder(file.name).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), true,
                )
            }

            override fun onWrite(
                pages: Array<out PageRange>?, destination: ParcelFileDescriptor, cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback,
            ) {
                try {
                    FileInputStream(file).use { input -> FileOutputStream(destination.fileDescriptor).use { input.copyTo(it) } }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }, null)
    }
}

/** "Share a report" dialog: pick day / week / month, then text, copy, PDF or print. */
@Composable
fun ShareReportDialog(vm: AppVM, profile: Profile, anchor: LocalDate, initial: ReportKind = ReportKind.DAY, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val lang = LocalLang.current
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf(initial) }
    @Suppress("UNUSED_VARIABLE") val logs by vm.allLogs.collectAsStateWithLifecycle()
    val report = remember(kind, anchor, logs, lang) { ShareReport.build(vm, profile, kind, anchor, lang) }
    fun withPdf(block: (File) -> Unit) = scope.launch {
        runCatching { ShareReport.pdf(ctx, report, lang, profile) }.onSuccess(block)
            .onFailure { Toast.makeText(ctx, "❌", Toast.LENGTH_SHORT).show() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("📤 ${tr(S.shareReport)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Segmented(
                    listOf(ReportKind.DAY to lang.pick("Day", "يوم"), ReportKind.WEEK to lang.pick("Week", "أسبوع"), ReportKind.MONTH to lang.pick("Month", "شهر")),
                    kind, { kind = it },
                )
                Text("${report.title} · ${report.period}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                Button(onClick = { ShareReport.shareText(ctx, ShareReport.text(report, lang), lang) }, modifier = Modifier.fillMaxWidth()) {
                    Text("💬 ${tr(S.shareAsText)}")
                }
                OutlinedButton(onClick = { withPdf { ShareReport.shareFile(ctx, it, lang) } }, modifier = Modifier.fillMaxWidth()) {
                    Text("📄 ${tr(S.shareAsPdf)}")
                }
                OutlinedButton(onClick = { withPdf { ShareReport.print(ctx, it, "Sahtein ${report.period}") } }, modifier = Modifier.fillMaxWidth()) {
                    Text("🖨️ ${tr(S.printReport)}")
                }
                OutlinedButton(onClick = { ShareReport.copy(ctx, ShareReport.text(report, lang), lang) }, modifier = Modifier.fillMaxWidth()) {
                    Text("📋 ${tr(S.copyReport)}")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr(S.close)) } },
    )
}
