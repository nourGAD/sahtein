package com.nourgad.sahtein.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.shared.CComment
import com.nourgad.sahtein.shared.CPost
import com.nourgad.sahtein.shared.CommunityApi
import com.nourgad.sahtein.shared.decodeBase64Image
import com.nourgad.sahtein.shared.rememberPhotoPicker
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock

private val roomNames = mapOf(
    "general" to ("💬 General" to "💬 عام"), "weightloss" to ("⚖️ Weight loss" to "⚖️ خسارة وزن"), "keto" to ("🥑 Keto" to "🥑 كيتو"),
    "muscle" to ("💪 Muscle" to "💪 عضل"), "ramadan" to ("🌙 Ramadan" to "🌙 رمضان"), "recipes" to ("🍲 Recipes" to "🍲 وصفات"),
    "success" to ("🏆 Success stories" to "🏆 قصص نجاح"),
)
private fun roomLabel(r: String, l: LangCtx) = roomNames[r]?.let { if (l.arabic) it.second else it.first } ?: r

private fun ago(at: Long, l: LangCtx): String {
    val m = ((Clock.System.now().toEpochMilliseconds() - at) / 60_000).coerceAtLeast(0)
    return when {
        m < 1 -> l.pick("now", "دلوقتي")
        m < 60 -> l.pick("${m}m", "من $m د")
        m < 1440 -> l.pick("${m / 60}h", "من ${m / 60} س")
        else -> l.pick("${m / 1440}d", "من ${m / 1440} يوم")
    }
}

private fun errorText(e: String, l: LangCtx) = when {
    e == "need_name" -> l.pick("Choose a name first.", "اختار اسم الأول.")
    e.startsWith("not_allowed:language") -> l.pick("Please keep it respectful.", "من فضلك خلّي الكلام محترم.")
    e.startsWith("not_allowed:links") -> l.pick("Links aren't allowed.", "اللينكات ممنوعة.")
    e.startsWith("not_allowed:phone") -> l.pick("Phone numbers aren't allowed.", "أرقام التليفونات ممنوعة.")
    e.startsWith("not_allowed:image") -> l.pick("This photo can't be posted here.", "الصورة دي مينفعش تتنشر هنا.")
    e == "photo_later" -> l.pick("Photo posts open after your first 2 days in the app.", "نشر الصور بيتفتح بعد أول يومين ليك في التطبيق.")
    e == "too_many" -> l.pick("That's the limit for today.", "ده الحد بتاع النهارده.")
    e == "slow_down" -> l.pick("Wait a few seconds between posts.", "استنى ثواني بين كل بوست.")
    e == "banned" -> l.pick("Posting is paused for your account.", "النشر موقوف لحسابك مؤقتاً.")
    e == "offline" -> l.pick("No connection.", "مفيش نت.")
    else -> l.pick("Something went wrong.", "حصلت مشكلة.")
}

/**
 * The Sahtein community: feed, friends, messages, notifications and my profile.
 * [rulesAccepted]/[onAcceptRules] keep the one-time rules agreement on the phone.
 * [female]/[stage]/[level] describe the user's character, shown on their posts and profile.
 */
@Composable
fun CommunityScreen(
    api: CommunityApi, female: Boolean, stage: Int, level: Int, suggestedName: String,
    rulesAccepted: Boolean, onAcceptRules: () -> Unit, contentPadding: PaddingValues = PaddingValues(16.dp), suggestedEmail: String = "",
    myPhoto: androidx.compose.ui.graphics.ImageBitmap? = null,
) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var accepted by remember { mutableStateOf(rulesAccepted) }
    var tab by remember { mutableStateOf(0) }
    var room by remember { mutableStateOf<String?>(null) }
    var posts by remember { mutableStateOf<List<CPost>>(emptyList()) }
    var presets by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var offline by remember { mutableStateOf(false) }
    var me by remember { mutableStateOf<com.nourgad.sahtein.shared.CMe?>(null) }
    var meTick by remember { mutableStateOf(0) }
    var composing by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<String?>(null) }
    var profileCode by remember { mutableStateOf<String?>(null) }
    var chatCode by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(meTick) { me = api.me() }
    LaunchedEffect(room, tick) {
        loading = true
        val f = api.feed(room)
        offline = f == null
        if (f != null) { posts = f.posts; presets = f.presets }
        loading = false
    }

    if (!accepted) { RulesCard(contentPadding) { accepted = true; onAcceptRules() }; return }
    chatCode?.let { c -> ChatScreen(api, c, contentPadding, onBack = { chatCode = null; meTick++ }, onProfile = { chatCode = null; profileCode = it }); return }
    profileCode?.let { c -> ProfileScreen(api, c, contentPadding, onBack = { profileCode = null; meTick++ }, onMessage = { profileCode = null; chatCode = it }, onPost = { profileCode = null; open = it }); return }
    open?.let { id -> PostDetail(api, id, female, stage, contentPadding, onBack = { open = null; tick++ }, onProfile = { open = null; profileCode = it }); return }

    val blocked = me?.blocked.orEmpty()
    val unreadMsgs = me?.unread?.values?.sum() ?: 0
    val unreadNotifs = me?.notifs?.count { !it.read } ?: 0
    val requests = me?.incoming?.size ?: 0
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarFigure(female, stage, Modifier.size(52.dp, 72.dp), myPhoto)
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(l.pick("Sahtein community", "مجتمع صحتين"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(l.pick("Share, chat and cheer each other on", "شارك واتكلم وشجّع غيرك"), style = MaterialTheme.typography.bodySmall)
                }
                if (tab == 0) Button(onClick = { composing = true }) { Text("＋ " + l.pick("Post", "بوست")) }
            }
        }
        item {
            val tabs = listOf(l.pick("Feed", "الفيد") to 0, l.pick("Friends", "الأصدقاء") to requests, l.pick("Chats", "الرسايل") to unreadMsgs,
                l.pick("Alerts", "الإشعارات") to unreadNotifs, l.pick("Me", "بروفايلي") to 0)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                tabs.forEachIndexed { i, (t, n) ->
                    FilterChip(tab == i, onClick = {
                        tab = i; meTick++
                        if (i == 3 && unreadNotifs > 0) scope.launch { api.markNotifsRead() }
                    }, label = { Text(if (n > 0) "$t ($n)" else t, style = MaterialTheme.typography.labelSmall, maxLines = 1) })
                }
            }
        }
        val m = me
        if (m != null && m.name.isBlank() && tab != 4) item {
            AppCard(Modifier.clickable { tab = 4 }, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text("👤 " + l.pick("Set up your profile so people can find and add you.", "جهّز بروفايلك عشان الناس تعرفك وتضيفك."), fontWeight = FontWeight.SemiBold)
            }
        }
        when (tab) {
            1 -> item { if (m == null) Text(l.pick("Loading…", "بيحمّل…")) else FriendsTab(api, m, onProfile = { profileCode = it }, onMessage = { chatCode = it }, onChanged = { meTick++ }) }
            2 -> item { if (m == null) Text(l.pick("Loading…", "بيحمّل…")) else MessagesTab(api, m) { chatCode = it } }
            3 -> item { if (m == null) Text(l.pick("Loading…", "بيحمّل…")) else NotifsTab(api, m, onProfile = { profileCode = it }, onPost = { open = it }) }
            4 -> item { if (m == null) Text(l.pick("Loading…", "بيحمّل…")) else MyProfileEditor(api, m, female, stage, level, suggestedName, suggestedEmail, myPhoto) { meTick++ } }
            else -> {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        (listOf<String?>(null) + roomNames.keys).chunked(4).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                row.forEach { r -> FilterChip(room == r, onClick = { room = r }, label = { Text(r?.let { roomLabel(it, l) } ?: l.pick("All", "الكل"), style = MaterialTheme.typography.labelSmall, maxLines = 1) }) }
                            }
                        }
                    }
                }
                toast?.let { item { Text(it, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) } }
                if (loading && posts.isEmpty()) item { Text(l.pick("Loading…", "بيحمّل…")) }
                if (offline) item { TextButton(onClick = { tick++ }) { Text(l.pick("No connection. Retry", "مفيش نت. جرّب تاني")) } }
                if (!loading && !offline && posts.isEmpty()) item { Text(l.pick("No posts yet. Be the first!", "لسه مفيش بوستات. كن أول واحد!")) }
                items(posts.filter { it.authorCode !in blocked }, key = { it.id }) { p ->
                    PostCard(api, p, onOpen = { open = p.id }, onChanged = { tick++ }, onBlocked = { meTick++; tick++ }, onProfile = { profileCode = p.authorCode })
                }
                if (posts.size >= 30) item {
                    TextButton(onClick = { scope.launch { api.feed(room, posts.last().at)?.let { posts = posts + it.posts } } }) { Text(l.pick("Load more", "حمّل أكتر")) }
                }
            }
        }
    }
    if (composing) ComposeDialog(api, room ?: "general", presets, female, stage, onDone = { msg -> composing = false; if (msg != null) { toast = msg; tick++ } })
}

@Composable
private fun RulesCard(contentPadding: PaddingValues, onAccept: () -> Unit) {
    val l = LocalLang.current
    Column(Modifier.padding(contentPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(l.pick("Community rules", "قواعد المجتمع"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(l.pick("""• Be kind. No insults, bullying or body shaming.
• No nudity, sexual content or violence.
• No ads, links or phone numbers.
• Share experience, not medical advice. For health problems, see a doctor.
• Report anything wrong; 3 reports hide a post and we review it.
We don't tolerate objectionable content or abusive users: their posts are removed and they can be banned.""",
            """• خليك لطيف. ممنوع الشتيمة والتنمر والتريقة على شكل حد.
• ممنوع أي صور أو كلام خادش أو عنف.
• ممنوع الإعلانات واللينكات وأرقام التليفونات.
• شارك تجربتك، مش نصيحة طبية. لو عندك مشكلة صحية روح لدكتور.
• بلّغ عن أي حاجة غلط؛ ٣ بلاغات بتخفي البوست ونراجعه.
مفيش تهاون مع المحتوى المسيء أو اللي بيضايقوا غيرهم: البوستات بتتمسح وممكن الحساب يتوقف."""))
        Button(onClick = onAccept, modifier = Modifier.fillMaxWidth()) { Text(l.pick("I agree", "موافق")) }
    }
}

@Composable
private fun PostImage(api: CommunityApi, id: String) {
    var b64 by remember(id) { mutableStateOf<String?>(null) }
    LaunchedEffect(id) { b64 = api.image(id) }
    val img = remember(b64) { b64?.let { decodeBase64Image(it) } }
    if (img != null) Image(img, null, Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
    else Box(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(14.dp))) { Text("🖼️", Modifier.align(Alignment.Center)) }
}

@Composable
internal fun Face(api: CommunityApi, code: String, photoV: Long, female: Boolean, stage: Int, modifier: Modifier) {
    var img by remember(code, photoV) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(code, photoV) { img = api.userPhoto(code, photoV) }
    AvatarFigure(female, stage, modifier, img)
}

@Composable
private fun AuthorRow(api: CommunityApi, code: String, photoV: Long, name: String, female: Boolean, stage: Int, at: Long, extra: String = "", onClick: (() -> Unit)? = null) {
    val l = LocalLang.current
    Row(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier, verticalAlignment = Alignment.CenterVertically) {
        Face(api, code, photoV, female, stage, Modifier.size(40.dp, 56.dp))
        Column(Modifier.weight(1f).padding(start = 6.dp)) {
            Text(name, fontWeight = FontWeight.SemiBold)
            Text("${l.pick("Level", "مستوى")} $stage · ${ago(at, l)}" + if (extra.isNotBlank()) " · $extra" else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PostCard(api: CommunityApi, p: CPost, onOpen: () -> Unit, onChanged: () -> Unit, onBlocked: () -> Unit, onProfile: () -> Unit = {}) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var likes by remember(p.id) { mutableStateOf(p.likes) }
    var liked by remember(p.id) { mutableStateOf(p.liked) }
    var menu by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    AppCard(Modifier.clickable(onClick = onOpen)) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.weight(1f)) { AuthorRow(api, p.authorCode, p.photoV, p.name, p.female, p.stage, p.at, roomLabel(p.room, l), onProfile) }
            Box {
                TextButton(onClick = { menu = true }) { Text("⋮") }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    if (p.mine) DropdownMenuItem(text = { Text(l.pick("Delete", "امسح")) }, onClick = { menu = false; scope.launch { if (api.delete(p.id)) onChanged() } })
                    else {
                        DropdownMenuItem(text = { Text(l.pick("Report", "بلّغ")) }, onClick = { menu = false; reporting = true })
                        DropdownMenuItem(text = { Text(l.pick("Block ${p.name}", "احظر ${p.name}")) }, onClick = { menu = false; scope.launch { if (api.block(p.authorCode)) onBlocked() } })
                    }
                }
            }
        }
        if (p.pending) Text(l.pick("⏳ Waiting for review (only you see it)", "⏳ مستني المراجعة (إنت بس اللي شايفه)"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
        if (p.text.isNotBlank()) Text(p.text, modifier = Modifier.padding(vertical = 6.dp))
        if (p.hasImage) PostImage(api, p.id)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { scope.launch { api.like(p.id)?.let { (n, on) -> likes = n; liked = on } } }) { Text((if (liked) "❤️ " else "🤍 ") + likes) }
            TextButton(onClick = onOpen) { Text("💬 ${p.comments}") }
        }
    }
    if (reporting) ReportDialog(onDismiss = { reporting = false }) { reason -> reporting = false; scope.launch { api.report(p.id, reason); onChanged() } }
}

@Composable
private fun ReportDialog(onDismiss: () -> Unit, onReport: (String) -> Unit) {
    val l = LocalLang.current
    val reasons = listOf("abuse" to l.pick("Insult or bullying", "شتيمة أو تنمر"), "sexual" to l.pick("Sexual or nudity", "خادش أو عري"),
        "spam" to l.pick("Spam or ads", "سبام أو إعلان"), "harmful" to l.pick("Harmful health advice", "نصيحة صحية مؤذية"), "other" to l.pick("Other", "حاجة تانية"))
    AlertDialog(onDismissRequest = onDismiss, title = { Text(l.pick("Why are you reporting this?", "بتبلّغ ليه؟")) },
        text = { Column { reasons.forEach { (k, t) -> TextButton(onClick = { onReport(k) }, modifier = Modifier.fillMaxWidth()) { Text(t) } } } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(l.pick("Cancel", "إلغاء")) } })
}

@Composable
private fun ComposeDialog(api: CommunityApi, room: String, presets: Map<String, String>, female: Boolean, stage: Int, onDone: (String?) -> Unit) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf("text") }
    var text by remember { mutableStateOf("") }
    var preset by remember { mutableStateOf("") }
    var image by remember { mutableStateOf<String?>(null) }
    var r by remember { mutableStateOf(room) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val picker = rememberPhotoPicker { b -> if (b != null) { image = b; kind = "photo" } }
    AlertDialog(
        onDismissRequest = { if (!busy) onDone(null) },
        title = { Text(l.pick("New post", "بوست جديد")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(kind == "text", onClick = { kind = "text" }, label = { Text(l.pick("Write", "اكتب")) })
                    FilterChip(kind == "preset", onClick = { kind = "preset" }, label = { Text(l.pick("Ready", "جاهز")) })
                    FilterChip(kind == "photo", onClick = { kind = "photo" }, label = { Text(l.pick("Photo", "صورة")) })
                }
                roomNames.keys.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { row.forEach { k -> FilterChip(r == k, onClick = { r = k }, label = { Text(roomLabel(k, l), style = MaterialTheme.typography.labelSmall, maxLines = 1) }) } }
                }
                when (kind) {
                    "preset" -> presets.forEach { (k, t) ->
                        FilterChip(preset == k, onClick = { preset = k }, label = { Text(if (l.arabic) t.substringBefore(" · ") else t.substringAfter(" · ")) }, modifier = Modifier.fillMaxWidth())
                    }
                    else -> {
                        OutlinedTextField(text, { text = it.take(500) }, Modifier.fillMaxWidth(), minLines = 3,
                            placeholder = { Text(l.pick("Share a tip, a question or your progress…", "شارك نصيحة أو سؤال أو تقدّمك…")) })
                        if (kind == "photo") {
                            image?.let { b -> decodeBase64Image(b)?.let { Image(it, null, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop) } }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (picker.cameraAvailable) OutlinedButton(onClick = { picker.pick(true) }) { Text("📷") }
                                OutlinedButton(onClick = { picker.pick(false) }) { Text("🖼️ " + l.pick("Choose", "اختار")) }
                            }
                            Text(l.pick("Food, workouts and progress only. Anything else gets reported and removed.", "صور أكل وتمرين وتقدّم بس. أي حاجة تانية بتتبلّغ وتتمسح."), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            val ok = when (kind) { "preset" -> preset.isNotBlank(); "photo" -> image != null; else -> text.trim().length >= 2 }
            Button(enabled = ok && !busy, onClick = {
                busy = true; err = null
                scope.launch {
                    val (e, pending) = api.publish(r, kind, text.trim(), preset, if (kind == "photo") image else null, female, stage)
                    busy = false
                    if (e == null) onDone(if (pending) l.pick("Posted. It appears after review.", "اتنشر، وهيظهر بعد المراجعة.") else l.pick("Posted ✅", "اتنشر ✅"))
                    else err = errorText(e, l)
                }
            }) { Text(if (busy) "…" else l.pick("Post", "انشر")) }
        },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text(l.pick("Cancel", "إلغاء")) } },
    )
}

@Composable
private fun PostDetail(api: CommunityApi, id: String, female: Boolean, stage: Int, contentPadding: PaddingValues, onBack: () -> Unit, onProfile: (String) -> Unit = {}) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<Pair<CPost, List<CComment>>?>(null) }
    var tick by remember { mutableStateOf(0) }
    var text by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(tick) { data = api.detail(id) }
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { TextButton(onClick = onBack) { Text(l.pick("‹ Back", "‹ رجوع")) } }
        val d = data ?: run { item { Text(l.pick("Loading…", "بيحمّل…")) }; return@LazyColumn }
        item { PostCard(api, d.first, onOpen = {}, onChanged = onBack, onBlocked = onBack, onProfile = { onProfile(d.first.authorCode) }) }
        items(d.second, key = { it.id }) { c ->
            AppCard {
                AuthorRow(api, c.code, c.photoV, c.name, c.female, c.stage, c.at) { onProfile(c.code) }
                Text(c.text, modifier = Modifier.padding(top = 4.dp))
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(text, { text = it.take(300) }, Modifier.weight(1f), placeholder = { Text(l.pick("Write a kind comment…", "اكتب تعليق لطيف…")) })
                Spacer(Modifier.width(6.dp))
                Button(enabled = text.isNotBlank(), onClick = {
                    scope.launch { val e = api.comment(id, text.trim(), female, stage); if (e == null) { text = ""; err = null; tick++ } else err = errorText(e, l) }
                }) { Text(l.pick("Send", "ابعت")) }
            }
            err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("👏", "🔥", "💪", l.pick("Keep going!", "كمّل يا بطل!")).forEach { q -> AssistChip(onClick = { text = (text + " " + q).trim() }, label = { Text(q) }) }
            }
        }
    }
}

/** Admin: reported, hidden and waiting posts, with restore / hide / delete / ban. */
@Composable
fun CommunityAdminScreen(api: CommunityApi, contentPadding: PaddingValues = PaddingValues(16.dp)) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<CPost>?>(null) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) { list = api.queue() }
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { BentoHeader(l.pick("Community review", "مراجعة المجتمع"), l.pick("Reported, hidden and waiting posts", "البوستات المبلّغ عنها والمخفية والمستنية")) }
        val q = list
        if (q == null) item { Text(l.pick("Loading… (admins only)", "بيحمّل… (للأدمن بس)")) }
        else if (q.isEmpty()) item { Text(l.pick("Nothing to review 👌", "مفيش حاجة تتراجع 👌")) }
        else items(q, key = { it.id }) { p ->
            AppCard {
                AuthorRow(api, p.authorCode, p.photoV, p.name, p.female, p.stage, p.at, "${p.authorCode} · ${roomLabel(p.room, l)}")
                Text(listOfNotNull(if (p.pending) "⏳ " + l.pick("waiting", "مستني") else null, if (p.hidden) "🙈 " + l.pick("hidden", "مخفي") else null,
                    if (p.reports > 0) "🚩 ${p.reports}" else null).joinToString(" · "), style = MaterialTheme.typography.labelMedium)
                if (p.text.isNotBlank()) Text(p.text)
                if (p.hasImage) PostImage(api, p.id)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = { scope.launch { api.moderate(p.id, "restore"); tick++ } }) { Text(l.pick("Approve", "اقبل")) }
                    OutlinedButton(onClick = { scope.launch { api.moderate(p.id, "delete"); tick++ } }) { Text(l.pick("Delete", "امسح")) }
                    TextButton(onClick = { scope.launch { api.moderate(p.id, "delete", 30); tick++ } }) { Text(l.pick("Delete + ban 30d", "امسح + إيقاف ٣٠ يوم"), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}
