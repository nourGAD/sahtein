package com.nourgad.sahtein.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.City
import com.nourgad.sahtein.domain.Platform
import com.nourgad.sahtein.domain.Ramadan
import com.nourgad.sahtein.domain.clockLabel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Show the Ramadan card from 45 days before the expected start until it ends (or whenever it's switched on). */
fun ramadanCardVisible(today: Long, on: Boolean): Boolean =
    on || Ramadan.dayOfRamadan(today) != null || (Ramadan.daysUntil(today) ?: Long.MAX_VALUE) <= 45

/**
 * Ramadan mode: today's Fajr/Maghrib for the chosen city, a countdown to iftar or suhoor,
 * how to split the day's calories, and a daily tip. Shared by Android and iPhone.
 */
@Composable
fun RamadanCard(
    today: Long, on: Boolean, cityId: String, dailyKcal: Int,
    onToggle: (Boolean) -> Unit, onCity: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val l = LocalLang.current
    val city = Ramadan.city(cityId)
    val times = remember(today, cityId) { Ramadan.times(today, city, Platform.utcOffsetMinutes()) }
    var now by remember { mutableStateOf(Platform.minuteNow()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = Platform.minuteNow() } }
    var pickCity by remember { mutableStateOf(false) }
    val dayNo = Ramadan.dayOfRamadan(today)
    val until = Ramadan.daysUntil(today)

    AppCard(modifier, color = if (on) MaterialTheme.colorScheme.primaryContainer else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("🌙 " + l.pick("Ramadan mode", "وضع رمضان"), style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        dayNo != null -> l.pick("Ramadan day $dayNo · Ramadan Kareem", "يوم $dayNo رمضان · رمضان كريم")
                        until != null -> l.pick("Expected in $until days (official start may differ by a day)", "متوقع بعد $until يوم (البداية الرسمية ممكن تفرق يوم)")
                        else -> l.pick("Suhoor and iftar plan with reminders", "خطة سحور وفطار مع تذكير")
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(on, onCheckedChange = onToggle)
        }
        if (!on) return@AppCard

        TextButton(onClick = { pickCity = true }, contentPadding = PaddingValues(0.dp)) {
            Text("📍 " + l.pick(city.en, city.ar) + "  ▾")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimeBox(l.pick("Suhoor ends (Fajr)", "الإمساك (الفجر)"), clockLabel(times.fajr), Modifier.weight(1f))
            TimeBox(l.pick("Iftar (Maghrib)", "الفطار (المغرب)"), clockLabel(times.maghrib), Modifier.weight(1f))
        }
        val fastingNow = now in times.fajr until times.maghrib
        val left = if (fastingNow) times.maghrib - now else (times.fajr - now).mod(1440)
        Text(
            if (fastingNow) l.pick("Iftar in ${left / 60}h ${left % 60}m", "فاضل على الفطار ${left / 60} ساعة و${left % 60} دقيقة")
            else l.pick("Suhoor ends in ${left / 60}h ${left % 60}m", "فاضل على الإمساك ${left / 60} ساعة و${left % 60} دقيقة"),
            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(l.pick("Today's calories split", "توزيع سعرات اليوم"), style = MaterialTheme.typography.labelLarge)
        Ramadan.split.forEach { (_, name, pct) ->
            Row(Modifier.fillMaxWidth()) {
                Text(l.t(name), Modifier.weight(1f))
                Text("${(dailyKcal * pct).roundToInt()} ${l.pick("kcal", "سعرة")}", fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("💡 " + l.t(Ramadan.tipFor(today)), style = MaterialTheme.typography.bodySmall)
    }

    if (pickCity) {
        AlertDialog(
            onDismissRequest = { pickCity = false },
            title = { Text(l.pick("Your city", "مدينتك")) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(Ramadan.cities) { c: City ->
                        Text(l.pick(c.en, c.ar), Modifier.fillMaxWidth().clickable { onCity(c.id); pickCity = false }.padding(vertical = 12.dp),
                            fontWeight = if (c.id == city.id) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickCity = false }) { Text(l.pick("Close", "قفل")) } },
        )
    }
}

@Composable
private fun TimeBox(label: String, time: String, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(time, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
