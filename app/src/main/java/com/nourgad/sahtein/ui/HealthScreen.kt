package com.nourgad.sahtein.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.Instant

@Composable
fun HealthScreen(padding: PaddingValues) {
    val context = LocalContext.current
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    val sdk = remember { HealthConnectClient.getSdkStatus(context) }
    val client = remember(sdk) { if (sdk == HealthConnectClient.SDK_AVAILABLE) runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull() else null }
    val permissions = remember { setOf(HealthPermission.getReadPermission(StepsRecord::class), HealthPermission.getReadPermission(SleepSessionRecord::class)) }
    var steps by remember { mutableStateOf<Long?>(null) }
    var sleep by remember { mutableStateOf<Long?>(null) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    suspend fun refresh() {
        steps = null; sleep = null
        if (client == null) return
        busy = true
        try {
            val granted = client.permissionController.getGrantedPermissions()
            val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
            val end = Instant.now()
            if (permissions.first { it.endsWith("READ_STEPS") } in granted) {
                steps = client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(start, end)))[StepsRecord.COUNT_TOTAL]
            }
            if (permissions.first { it.endsWith("READ_SLEEP") } in granted) {
                sleep = client.aggregate(AggregateRequest(setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL), TimeRangeFilter.between(end.minusSeconds(24 * 3600L), end)))[SleepSessionRecord.SLEEP_DURATION_TOTAL]?.toMinutes()
            }
            status = if (granted.intersect(permissions).isEmpty()) l.pick("No permissions granted.", "الصلاحيات ماتدتش.") else l.pick("Updated. Missing data is shown as —.", "اتحدّثت. اللي مش متاح بيظهر كده —.")
        } catch (_: Exception) { steps = null; sleep = null; status = l.pick("Health data unavailable.", "البيانات الصحية مش متاحة.") }
        finally { busy = false }
    }
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { scope.launch { refresh() } }
    Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BentoHeader(l.pick("Health Connect", "ربط الصحة"), l.pick("Steps and sleep", "الخطوات والنوم"))
        AppCard {
            Text(l.pick("Your activity and recovery", "نشاطك وتعافيك"), style = MaterialTheme.typography.headlineSmall)
            Text(l.pick("Optional read-only access to steps and sleep. The data stays on this device, is displayed only here, and is not sent to our AI, coaches or advertisers. You can revoke access at any time.", "قراءة اختيارية للخطوات والنوم بس. البيانات بتفضل على موبايلك وبتظهر هنا بس، ومش بتتبعت للذكاء ولا للمدربين ولا لأي إعلانات. وتقدر تلغي الصلاحية في أي وقت."))
        }
        if (client == null) {
            Text(l.pick("Health Connect is unavailable or requires an update on this device. All existing Sahtein features still work.", "ربط الصحة مش متاح على الموبايل ده أو محتاج تحديث. باقي صحتين شغال عادي."))
        } else {
            Button(enabled = !busy, onClick = { launcher.launch(permissions) }) { Text(l.pick("Choose permissions", "اختار الصلاحيات")) }
            OutlinedButton(enabled = !busy, onClick = { scope.launch { refresh() } }) { Text(l.pick("Refresh data", "حدّث البيانات")) }
            AppCard { Text(l.pick("Steps today", "خطوات اليوم")); Text(steps?.toString() ?: "—", style = MaterialTheme.typography.headlineLarge) }
            AppCard { Text(l.pick("Sleep in the last 24 hours", "النوم في آخر ٢٤ ساعة")); Text(sleep?.let { "${it / 60} h ${it % 60} min" } ?: "—", style = MaterialTheme.typography.headlineLarge) }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(status)
            TextButton(enabled = !busy, onClick = { scope.launch {
                runCatching { client.permissionController.revokeAllPermissions() }
                steps = null; sleep = null; status = l.pick("Access reset. Refresh to check permissions.", "الربط اتلغى. دوس حدّث عشان تتأكد من الصلاحيات.")
            } }) { Text(l.pick("Disconnect", "إلغي الربط")) }
        }
    }
}
