package com.nourgad.sahtein.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.RemoteConfig
import com.nourgad.sahtein.domain.Season
import com.nourgad.sahtein.domain.Seasons
import com.nourgad.sahtein.domain.SocialLinks
import com.nourgad.sahtein.domain.Tx
import com.nourgad.sahtein.shared.ConfigApi
import kotlinx.coroutines.launch

/** Loads the cached config at once and refreshes it from the server in the background. */
@Composable
fun rememberRemoteConfig(api: ConfigApi): State<RemoteConfig> {
    val state = remember { mutableStateOf(api.cached()) }
    LaunchedEffect(Unit) { api.refresh()?.let { state.value = it } }
    return state
}

/** Today's occasion banner (Christmas, Eid, Ramadan…), or nothing. Dismissed per occasion. */
@Composable
fun SeasonalCard(todayIso: String, config: RemoteConfig, dismissed: String?, onDismiss: (String) -> Unit, onAction: (String) -> Unit) {
    val l = LocalLang.current
    val uri = LocalUriHandler.current
    val s = Seasons.active(todayIso, config) ?: return
    if (dismissed == s.id) return
    AppCard(color = MaterialTheme.colorScheme.tertiaryContainer) {
        Row(verticalAlignment = Alignment.Top) {
            Text(s.emoji.ifBlank { "🎉" }, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(end = 10.dp))
            Column(Modifier.weight(1f)) {
                Text(l.t(s.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (l.t(s.body).isNotBlank()) Text(l.t(s.body), style = MaterialTheme.typography.bodyMedium)
            }
            TextButton(onClick = { onDismiss(s.id) }) { Text("✕") }
        }
        s.button?.let { b ->
            if (s.action.isNotBlank()) Button(onClick = {
                if (s.action.startsWith("app:")) onAction(s.action.removePrefix("app:")) else runCatching { uri.openUri(s.action) }
            }, modifier = Modifier.padding(top = 6.dp)) { Text(l.t(b)) }
        }
    }
}

/** "Follow us" with the social links the admin set (WhatsApp and email by default). */
@Composable
fun SocialLinksCard(config: RemoteConfig) {
    val l = LocalLang.current
    val uri = LocalUriHandler.current
    val links = SocialLinks.defaults.links + config.social.links
    AppCard {
        Text("🤝 " + l.pick("Follow us & contact", "تابعنا وتواصل معانا"), style = MaterialTheme.typography.titleMedium)
        Text(l.pick("Tips, offers and new features first. Ideas or problems? Message us.", "نصايح وعروض ومزايا جديدة أول بأول. عندك فكرة أو مشكلة؟ كلّمنا."),
            style = MaterialTheme.typography.bodySmall)
        SocialLinks.keys.filter { links[it] != null }.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    val v = links.getValue(k)
                    OutlinedButton(onClick = { runCatching { uri.openUri(if (k == "email") "mailto:$v" else v) } }, Modifier.weight(1f)) { Text(SocialLinks.label(k), maxLines = 1) }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private val actionChoices = listOf("" to "—", "app:search" to "Search / سجّل أكل", "app:mealplan" to "Meal plan / خطة", "app:restaurants" to "Restaurants / مطاعم",
    "app:water" to "Water / ماية", "app:workouts" to "Workouts / تمارين", "app:friends" to "Friends / أصحاب", "app:ramadan" to "Ramadan / رمضان",
    "app:coachdash" to "Coach / كوتش", "app:services" to "Services / الخدمات")

/** Admin: edit seasonal banners and social links, published to every phone without a new build. */
@Composable
fun RemoteConfigEditor(api: ConfigApi, todayIso: String, contentPadding: PaddingValues = PaddingValues(16.dp)) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var cfg by remember { mutableStateOf(api.cached()) }
    LaunchedEffect(Unit) { api.refresh()?.let { cfg = it } }
    var status by remember { mutableStateOf<String?>(null) }
    val social = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(cfg) { social.clear(); social.putAll(cfg.social.links) }
    // new season form
    var id by remember { mutableStateOf("") }; var start by remember { mutableStateOf(todayIso) }; var end by remember { mutableStateOf(todayIso) }
    var emoji by remember { mutableStateOf("🎉") }; var tAr by remember { mutableStateOf("") }; var tEn by remember { mutableStateOf("") }
    var bAr by remember { mutableStateOf("") }; var bEn by remember { mutableStateOf("") }
    var btnAr by remember { mutableStateOf("") }; var btnEn by remember { mutableStateOf("") }; var action by remember { mutableStateOf("") }
    fun publish(c: RemoteConfig) { scope.launch { status = if (api.publish(c)) { cfg = c; l.pick("Published to all phones ✅", "اتنشر لكل الموبايلات ✅") } else l.pick("Failed (admin only)", "فشل (للأدمن بس)") } }
    val iso = Regex("""\d{4}-\d{2}-\d{2}""")
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { BentoHeader(l.pick("Seasons & social", "المناسبات والسوشيال"), l.pick("Changes reach every phone, no update needed", "التغييرات بتوصل لكل الموبايلات من غير تحديث")) }
        status?.let { item { Text(it, fontWeight = FontWeight.SemiBold) } }
        item {
            AppCard {
                Text(l.pick("Today's banner", "بانر النهارده"), style = MaterialTheme.typography.titleMedium)
                val a = Seasons.active(todayIso, cfg)
                Text(a?.let { "${it.emoji} ${l.t(it.title)} (${it.start} → ${it.end})" } ?: l.pick("None today", "مفيش النهارده"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(l.pick("Hide built-in occasions", "اخفي المناسبات الجاهزة"), Modifier.weight(1f))
                    Switch(cfg.hideBuiltIn, { publish(cfg.copy(hideBuiltIn = it)) })
                }
                val upcoming = (cfg.seasons + if (cfg.hideBuiltIn) emptyList() else Seasons.builtIn).filter { it.end >= todayIso }.sortedBy { it.start }.take(6)
                Text(l.pick("Coming up:", "الجاي:"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                upcoming.forEach { Text("${it.emoji} ${it.start} · ${l.t(it.title)}", style = MaterialTheme.typography.bodySmall) }
            }
        }
        items(cfg.seasons, key = { it.id }) { s ->
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${s.emoji} ${l.t(s.title)}\n${s.start} → ${s.end}" + if (s.off) " (off)" else "", Modifier.weight(1f))
                    TextButton(onClick = { publish(cfg.copy(seasons = cfg.seasons.map { if (it.id == s.id) it.copy(off = !it.off) else it })) }) { Text(if (s.off) "On" else "Off") }
                    TextButton(onClick = { publish(cfg.copy(seasons = cfg.seasons.filter { it.id != s.id })) }) { Text("🗑️") }
                }
            }
        }
        item {
            AppCard {
                Text(l.pick("New banner", "بانر جديد"), style = MaterialTheme.typography.titleMedium)
                Text(l.pick("To replace a built-in occasion, use its name as the id (e.g. eid_fitr, christmas, sham_el_nessim).",
                    "عشان تستبدل مناسبة جاهزة، اكتب اسمها في الـ id (زي eid_fitr أو christmas أو sham_el_nessim)."), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(id, { id = it.filter { c -> c.isLetterOrDigit() || c == '_' || c == '-' }.take(30) }, Modifier.weight(1f), singleLine = true, label = { Text("id") })
                    OutlinedTextField(emoji, { emoji = it.take(8) }, Modifier.width(80.dp), singleLine = true, label = { Text("emoji") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(start, { start = it.take(10) }, Modifier.weight(1f), singleLine = true, label = { Text(l.pick("From", "من") + " yyyy-mm-dd") })
                    OutlinedTextField(end, { end = it.take(10) }, Modifier.weight(1f), singleLine = true, label = { Text(l.pick("To", "لحد")) })
                }
                OutlinedTextField(tAr, { tAr = it.take(80) }, Modifier.fillMaxWidth(), label = { Text("العنوان بالعربي") })
                OutlinedTextField(tEn, { tEn = it.take(80) }, Modifier.fillMaxWidth(), label = { Text("Title (English)") })
                OutlinedTextField(bAr, { bAr = it.take(400) }, Modifier.fillMaxWidth(), label = { Text("الكلام بالعربي") })
                OutlinedTextField(bEn, { bEn = it.take(400) }, Modifier.fillMaxWidth(), label = { Text("Text (English)") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(btnAr, { btnAr = it.take(30) }, Modifier.weight(1f), singleLine = true, label = { Text("زرار") })
                    OutlinedTextField(btnEn, { btnEn = it.take(30) }, Modifier.weight(1f), singleLine = true, label = { Text("Button") })
                }
                Text(l.pick("Button opens:", "الزرار بيفتح:"), style = MaterialTheme.typography.bodySmall)
                actionChoices.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { row.forEach { (v, label) -> FilterChip(action == v, onClick = { action = v }, label = { Text(label, style = MaterialTheme.typography.labelSmall) }) } }
                }
                OutlinedTextField(if (action.startsWith("https://")) action else "", { action = it.trim() }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(l.pick("…or a link https://", "…أو لينك https://")) })
                val ok = iso.matches(start) && iso.matches(end) && start <= end && (tAr.isNotBlank() || tEn.isNotBlank())
                Button(enabled = ok, onClick = {
                    val sid = id.ifBlank { "s" + (start + tAr + tEn).hashCode().toUInt().toString(16) }
                    val season = Season(sid, start, end, emoji, Tx(tEn.ifBlank { tAr }, tAr.ifBlank { tEn }), Tx(bEn.ifBlank { bAr }, bAr.ifBlank { bEn }),
                        if (btnAr.isBlank() && btnEn.isBlank()) null else Tx(btnEn.ifBlank { btnAr }, btnAr.ifBlank { btnEn }), action)
                    publish(cfg.copy(seasons = cfg.seasons.filter { it.id != sid } + season))
                    id = ""; tAr = ""; tEn = ""; bAr = ""; bEn = ""; btnAr = ""; btnEn = ""
                }, modifier = Modifier.padding(top = 6.dp)) { Text(l.pick("Publish banner", "انشر البانر")) }
            }
        }
        item {
            AppCard {
                Text(l.pick("Social links", "لينكات السوشيال"), style = MaterialTheme.typography.titleMedium)
                Text(l.pick("https links only (email without mailto). Leave empty to hide.", "لينكات https بس (والإيميل من غير mailto). سيبه فاضي عشان يختفي."), style = MaterialTheme.typography.bodySmall)
                SocialLinks.keys.forEach { k ->
                    OutlinedTextField(social[k].orEmpty(), { social[k] = it.trim() }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(SocialLinks.label(k)) })
                }
                Button(onClick = { publish(cfg.copy(social = SocialLinks(social.filterValues { it.isNotBlank() }.toMap()))) }, modifier = Modifier.padding(top = 6.dp)) {
                    Text(l.pick("Save links", "احفظ اللينكات"))
                }
            }
        }
    }
}


/** "Advertise with us": opens WhatsApp (the admin's link, or the default) with a ready message. */
@Composable
fun AdvertiseCard(config: RemoteConfig) {
    val l = LocalUriHandler.current
    val lang = LocalLang.current
    val wa = (config.social.links["whatsapp"] ?: SocialLinks.defaults.links.getValue("whatsapp")).substringBefore('?')
    AppCard(color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("📣", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(end = 10.dp))
            Column(Modifier.weight(1f)) {
                Text(lang.pick("Advertise with us", "أعلن معانا"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(lang.pick("Healthy food brand, gym, clinic or supplements? Reach Sahtein users.",
                    "عندك براند أكل صحي أو جيم أو عيادة أو مكملات؟ اوصل لمستخدمين صحتين."), style = MaterialTheme.typography.bodySmall)
            }
        }
        Button(onClick = {
            runCatching { l.openUri(wa + "?text=" + com.nourgad.sahtein.domain.urlEncode(lang.pick("Hi, I'd like to advertise on Sahtein.", "أهلاً، عايز أعلن على تطبيق صحتين."))) }
        }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { Text(lang.pick("Contact us on WhatsApp", "كلّمنا على واتساب")) }
    }
}
