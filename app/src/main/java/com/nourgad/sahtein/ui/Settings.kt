package com.nourgad.sahtein.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nourgad.sahtein.data.MealSlot
import com.nourgad.sahtein.data.Profile
import com.nourgad.sahtein.domain.Activity
import com.nourgad.sahtein.domain.S
import com.nourgad.sahtein.notify.Alarms

@Composable
fun SettingsScreen(vm: AppVM, profile: Profile, padding: PaddingValues, onOpen: (String) -> Unit) {
    val savedSlots by vm.slots.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val lang = LocalLang.current
    var birth by remember(profile) { mutableStateOf(profile.birthYear.toString()) }
    var height by remember(profile) { mutableStateOf(fmt(profile.heightCm)) }
    var current by remember(profile) { mutableStateOf(fmt(profile.currentWeight)) }
    var goal by remember(profile) { mutableStateOf(fmt(profile.goalWeight)) }
    var slots by remember(savedSlots) { mutableStateOf(savedSlots) }
    var confirmWipe by remember { mutableStateOf(false) }
    val plan = profile.plan()

    fun save(p: Profile) = vm.saveProfile(p)

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { BentoHeader(LocalLang.current.pick("Make it yours", "ظبّط صحتين بطريقتك"), LocalLang.current.pick("Appearance, profile & preferences", "المظهر والملف والإعدادات")) }
        item { AccountCard(onRestored = {}) }
        item { MyCoachCard(vm.coachApi) { vm.setCoachLinked(it) } }
        item { StudioSettings(vm, onOpen) }
        item {
            AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
                Text(tr(S.dailyTarget), style = MaterialTheme.typography.labelLarge)
                Text("${plan.targetKcal} ${tr(S.kcal)}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("${tr(S.protein)} ${plan.proteinG} · ${tr(S.carbs)} ${plan.carbsG} · ${tr(S.fat)} ${plan.fatG} ${tr(S.g)}")
            }
        }
        item {
            AppCard {
                Text("اللغة / Language", fontWeight = FontWeight.SemiBold)
                Segmented(listOf(true to "العربية", false to "English"), lang.arabic, { ar -> vm.setLanguage(if (ar) "ar" else "en") })
            }
        }
        item { SectionTitle(tr(S.profile)) }
        item {
            AppCard {
                Text(tr(S.sex), fontWeight = FontWeight.SemiBold)
                Segmented(listOf(false to tr(S.male), true to tr(S.female)), profile.female, { save(profile.copy(female = it)) })
                Text(tr(S.sexNote), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            }
        }
        item {
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(tr(S.birthYear), birth, { birth = it.take(4) })
                    NumberField(tr(S.height), height, { height = it.take(5) })
                    NumberField(tr(S.currentWeight), current, { current = it.take(5) })
                    NumberField(tr(S.goalWeight), goal, { goal = it.take(5) })
                    Button(onClick = {
                        val b = birth.toIntOrNull(); val h = height.toDoubleOrNull(); val c = current.toDoubleOrNull(); val g = goal.toDoubleOrNull()
                        if (b != null && b in 1920..(java.time.LocalDate.now().year - 10) && h != null && c != null && g != null && h in 120.0..230.0 && c in 30.0..300.0 && g in 30.0..300.0) {
                            if (c != profile.currentWeight) vm.logWeight(c)
                            save(profile.copy(birthYear = b, heightCm = h, currentWeight = c, goalWeight = g))
                        } else {
                            android.widget.Toast.makeText(ctx, lang.pick("Check your birth year, height and weight.", "راجع سنة الميلاد والطول والوزن."), android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }) { Text(tr(S.save)) }
                }
            }
        }
        item {
            AppCard {
                Text(tr(S.activity), fontWeight = FontWeight.SemiBold)
                Activity.entries.forEach { a ->
                    Row(Modifier.fillMaxWidth().clickable { save(profile.copy(activity = a.ordinal)) }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(profile.activity == a.ordinal, onClick = { save(profile.copy(activity = a.ordinal)) })
                        Text(tr(a.label), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(tr(S.pace), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                Segmented(listOf(0.25 to "0.25", 0.5 to "0.5", 0.75 to "0.75"), profile.paceKgWeek, { save(profile.copy(paceKgWeek = it)) })
            }
        }
        item {
            DietStyleCard(com.nourgad.sahtein.domain.DietStyle.from(profile.dietStyle), profile.plan(), profile.plan().under18,
                onPick = { save(profile.copy(dietStyle = it.name)) })
        }
        item { SectionTitle(tr(S.mealsAndReminders)) }
        item {
            AppCard {
                slots.forEachIndexed { i, s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(s.name, { v -> slots = slots.toMutableList().also { it[i] = s.copy(name = v) } },
                            Modifier.weight(1.4f), singleLine = true)
                        Spacer(Modifier.width(6.dp))
                        OutlinedButton(onClick = {
                            pickTime(ctx, s.minuteOfDay) { m -> slots = slots.toMutableList().also { it[i] = s.copy(minuteOfDay = m) } }
                        }) { Text(minuteLabel(s.minuteOfDay)) }
                        Spacer(Modifier.width(6.dp))
                        NumberField("%", s.pct.toString(), { v -> slots = slots.toMutableList().also { it[i] = s.copy(pct = v.filter(Char::isDigit).take(3).toIntOrNull() ?: 0) } },
                            Modifier.weight(0.8f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(S.reminder), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        Switch(s.reminderOn, { on -> slots = slots.toMutableList().also { it[i] = s.copy(reminderOn = on) } })
                        if (slots.size > 1) IconButton(onClick = { slots = slots.filterIndexed { j, _ -> j != i } }) {
                            Icon(Icons.Default.Delete, tr(S.delete))
                        }
                    }
                    if (s.reminderOn) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(S.remindBefore), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        listOf(0, 15, 30).forEach { m ->
                            androidx.compose.material3.FilterChip(
                                selected = s.remindBefore == m,
                                onClick = { slots = slots.toMutableList().also { it[i] = s.copy(remindBefore = m) } },
                                label = { Text(if (m == 0) tr(S.atTime) else "$m ${tr(S.minutesShort)}") },
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                    }
                }
                TextButton(onClick = {
                    slots = slots + MealSlot(name = lang.t(S.snack), minuteOfDay = 18 * 60, pct = 0, sortOrder = slots.size)
                }) { Text("+ ${tr(S.addSnack)}") }
                val sum = slots.sumOf { it.pct }
                if (sum != 100) Text("${tr(S.share100)} ($sum%)", color = Red)
                Button(enabled = sum == 100 && slots.all { it.name.isNotBlank() }, onClick = {
                    vm.saveSlots(slots.sortedBy { it.minuteOfDay })
                }) { Text(tr(S.save)) }
            }
        }
        item {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(S.summaryTime), Modifier.weight(1f))
                    OutlinedButton(onClick = { pickTime(ctx, profile.summaryMinute) { m -> save(profile.copy(summaryMinute = m)) } }) {
                        Text(minuteLabel(profile.summaryMinute))
                    }
                }
                Text(tr(S.addBack), Modifier.padding(top = 8.dp))
                Segmented(listOf(0 to tr(S.off), 50 to tr(S.half)), profile.workoutAddBackPct, { save(profile.copy(workoutAddBackPct = it)) })
                if (!Alarms.canExact(ctx) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Spacer(Modifier.width(1.dp))
                    OutlinedButton(onClick = {
                        ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}")))
                    }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(tr(S.exactAlarm)) }
                    Text(tr(S.exactAlarmSub), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { SectionTitle(tr(S.extras)) }
        item { ExtrasSettings(vm, onOpen) }
        item { SectionTitle(tr(S.backup)) }
        item { BackupCard(vm) }
        item { SectionTitle(tr(S.privacySharing)) }
        item { SharingCard(vm) }
        if (vm.me.value?.admin == true) item {
            androidx.compose.material3.Button(onClick = { onOpen("admin") }, modifier = Modifier.fillMaxWidth()) {
                Text("🛡️ ${tr(S.adminPanel)}")
            }
        }
        item { SectionTitle(lang.pick("App information & feedback", "معلومات التطبيق والملاحظات")) }
        item {
            AppCard {
                val version = com.nourgad.sahtein.BuildConfig.VERSION_NAME
                val code = com.nourgad.sahtein.BuildConfig.VERSION_CODE
                Text("Sahtein $version ($code)", fontWeight = FontWeight.SemiBold)
                Text(lang.pick("Share a bug report template with version and Android information. Your health data is not included.",
                    "شارك نموذج للإبلاغ عن مشكلة مع إصدار التطبيق والأندرويد. بياناتك الصحية غير مرفقة."),
                    style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = {
                    val report = lang.pick(
                        "Sahtein feedback\nApp: $version ($code)\nAndroid: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n\nWhat happened?\nSteps to reproduce:\nExpected result:",
                        "ملاحظات صحتين\nالإصدار: $version ($code)\nأندرويد: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n\nالمشكلة:\nخطوات التكرار:\nالنتيجة المتوقعة:")
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    ctx.startActivity(Intent.createChooser(share, lang.pick("Share feedback", "شارك ملاحظاتك")))
                }, modifier = Modifier.fillMaxWidth()) { Text(lang.pick("Share feedback", "شارك ملاحظاتك")) }
            }
        }
        item { SectionTitle(tr(S.contactUs)) }
        item {
            var claim by remember { mutableStateOf(false) }
            ContactCard(onSecret = { claim = true })
            if (claim) AdminClaimDialog(vm) { claim = false }
        }
        item {
            Text(tr(S.disclaimer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { confirmWipe = true }) {
                Text(lang.pick("Delete all my data", "امسح كل بياناتي"), color = Red)
            }
        }
    }

    if (confirmWipe) AlertDialog(
        onDismissRequest = { confirmWipe = false },
        title = { Text(lang.pick("Delete everything?", "تمسح كل حاجة؟")) },
        text = { Text(lang.pick("This removes your profile, logs, weights and workouts from this phone.", "ده هيمسح بياناتك وأكلك ووزنك وتمارينك من الموبايل.")) },
        confirmButton = { Button(onClick = { confirmWipe = false; vm.wipe() }) { Text(tr(S.delete)) } },
        dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text(tr(S.cancel)) } },
    )
}

@Composable
private fun ExtraRow(emoji: String, title: String, on: Boolean, onToggle: ((Boolean) -> Unit)?, onOpen: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()
        .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier).padding(vertical = 4.dp)) {
        Text("$emoji  $title", Modifier.weight(1f))
        if (onOpen != null) Text("›", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 8.dp))
        if (onToggle != null) Switch(on, onToggle)
    }
}

@Composable
private fun ExtrasSettings(vm: AppVM, onOpen: (String) -> Unit) {
    val st = vm.settings.value
    val ctx = LocalContext.current
    val lang = LocalLang.current
    AppCard {
        ExtraRow("💧", tr(S.water), st.waterOn, { on -> vm.updateSettings { it.copy(waterOn = on) } }) { onOpen("water") }
        ExtraRow("💊", tr(S.supplements), st.supplementsOn, { on -> vm.updateSettings { it.copy(supplementsOn = on) } }) { onOpen("supplements") }
        ExtraRow("📏", tr(S.measurements), st.measurementsOn, { on -> vm.updateSettings { it.copy(measurementsOn = on) } }) { onOpen("measurements") }
        ExtraRow("🍲", tr(S.recipes), true, null) { onOpen("recipes") }
        ExtraRow("📖", LocalLang.current.pick("Sahtein guide & what's new", "دليل صحتين والجديد"), true, null) { onOpen("guide") }
        ExtraRow("🧑‍🏫", LocalLang.current.pick("Coach dashboard", "لوحة الكوتش"), true, null) { onOpen("coachdash") }
        ExtraRow("🏆", tr(S.challengesTitle), st.challengesOn, { on -> vm.updateSettings { it.copy(challengesOn = on) } })
        ExtraRow("☀️", tr(S.motivation), st.motivationOn, { on -> vm.updateSettings { it.copy(motivationOn = on) } })
        if (st.motivationOn) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr(S.motivationTime), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { pickTime(ctx, st.motivationMinute) { m -> vm.updateSettings { it.copy(motivationMinute = m) } } }) {
                Text(minuteLabel(st.motivationMinute))
            }
        }
        ExtraRow("⏱️", tr(S.fasting), st.fastingOn, { on -> vm.updateSettings { it.copy(fastingOn = on) } }) { onOpen("fasting") }
        ExtraRow("🏁", tr(S.friendsTitle), true, null) { onOpen("friends") }
        ExtraRow("💡", tr(S.tipOfDay), st.tipsOn, { on -> vm.updateSettings { it.copy(tipsOn = on) } })
        if (st.tipsOn) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr(S.dailyTipTime), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { pickTime(ctx, st.tipMinute) { m -> vm.updateSettings { it.copy(tipMinute = m) } } }) {
                Text(minuteLabel(st.tipMinute))
            }
        }
        androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 8.dp))
        val names = Triple(lang.t(S.iftar), lang.t(S.lateSnack), lang.t(S.suhoor))
        ExtraRow("🌙", tr(S.ramadan), st.ramadanOn, { on -> vm.setRamadan(on, names) })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr(S.iftarTime), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = {
                pickTime(ctx, st.iftarMinute) { m ->
                    vm.updateSettings { it.copy(iftarMinute = m) }
                    if (vm.settings.value.ramadanOn) vm.setRamadan(true, names)
                }
            }) { Text(minuteLabel(st.iftarMinute)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr(S.suhoorTime), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = {
                pickTime(ctx, st.suhoorMinute) { m ->
                    vm.updateSettings { it.copy(suhoorMinute = m) }
                    if (vm.settings.value.ramadanOn) vm.setRamadan(true, names)
                }
            }) { Text(minuteLabel(st.suhoorMinute)) }
        }
        Text(tr(S.ramadanNote), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BackupCard(vm: AppVM) {
    val ctx = LocalContext.current
    val lang = LocalLang.current
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) vm.exportBackup(uri) { ok ->
            android.widget.Toast.makeText(ctx, if (ok) lang.t(S.backupDone) else "Error", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri -> pendingRestore = uri }
    val folderPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) vm.setBackupFolder(uri) }
    AppCard {
        Text("☁️ ${tr(S.autoBackup)}", fontWeight = FontWeight.SemiBold)
        val folder = vm.backupFolder.value
        if (folder == null) {
            Text(tr(S.autoBackupHint), style = MaterialTheme.typography.bodySmall)
            Button(onClick = { folderPicker.launch(null) }, modifier = Modifier.padding(top = 6.dp)) { Text(tr(S.chooseFolder)) }
        } else {
            Text("📁 $folder", style = MaterialTheme.typography.bodyMedium)
            val last = vm.lastBackup.value
            Text(
                "${tr(S.lastBackup)}: " + if (last > 0) java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
                    .format(java.util.Date(last)) else "—",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                Button(onClick = { vm.backupNow { ok -> android.widget.Toast.makeText(ctx, if (ok) lang.t(S.backupDone) else "❌", android.widget.Toast.LENGTH_SHORT).show() } }) {
                    Text(tr(S.backupNow))
                }
                OutlinedButton(onClick = { folderPicker.launch(null) }) { Text(tr(S.change)) }
                TextButton(onClick = { vm.setBackupFolder(null) }) { Text(tr(S.turnOff)) }
            }
        }
        Text(tr(S.autoBackupAndroid), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp))
    }
    Spacer(Modifier.height(12.dp))
    AppCard {
        Text(tr(S.backupHint), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.width(1.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            Button(onClick = { exportLauncher.launch("sahtein-backup-${java.time.LocalDate.now()}.json") }) { Text(tr(S.exportData)) }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*")) }) {
                Text(tr(S.importData))
            }
        }
    }
    pendingRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(tr(S.importData)) },
            text = { Text(tr(S.restoreWarn)) },
            confirmButton = {
                Button(onClick = {
                    pendingRestore = null
                    vm.importBackup(uri) { ok ->
                        android.widget.Toast.makeText(ctx, if (ok) lang.t(S.restoreDone) else lang.t(S.restoreFail),
                            android.widget.Toast.LENGTH_LONG).show()
                    }
                }) { Text(tr(S.continueTx)) }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text(tr(S.cancel)) } },
        )
    }
}
