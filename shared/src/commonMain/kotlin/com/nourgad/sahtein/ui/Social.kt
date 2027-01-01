package com.nourgad.sahtein.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.shared.CMe
import com.nourgad.sahtein.shared.CMessage
import com.nourgad.sahtein.shared.CPerson
import com.nourgad.sahtein.shared.CUser
import com.nourgad.sahtein.shared.CommunityApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock

private fun nowMs() = Clock.System.now().toEpochMilliseconds()
private fun seen(at: Long, l: LangCtx): String {
    val m = ((nowMs() - at) / 60_000).coerceAtLeast(0)
    return when {
        at <= 0 -> ""
        m < 10 -> l.pick("active now", "نشط دلوقتي")
        m < 60 -> l.pick("active ${m}m ago", "كان نشط من $m دقيقة")
        m < 1440 -> l.pick("active ${m / 60}h ago", "كان نشط من ${m / 60} ساعة")
        else -> l.pick("active ${m / 1440}d ago", "كان نشط من ${m / 1440} يوم")
    }
}

@Composable
internal fun PersonRow(api: CommunityApi, p: CPerson, trailing: @Composable RowScope.() -> Unit = {}, onClick: () -> Unit) {
    val l = LocalLang.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Face(api, p.code, p.photoV, p.female, p.stage, Modifier.size(40.dp, 56.dp))
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(p.name, fontWeight = FontWeight.SemiBold)
            Text(listOf("${l.pick("Level", "مستوى")} ${p.stage}", p.country, seen(p.lastSeen, l)).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

/** Someone's profile: character, bio, country, friendship button, contact (friends only, if allowed) and their posts. */
@Composable
internal fun ProfileScreen(api: CommunityApi, code: String, contentPadding: PaddingValues, onBack: () -> Unit, onMessage: (String) -> Unit, onPost: (String) -> Unit) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    var u by remember { mutableStateOf<CUser?>(null) }
    var missing by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) { u = api.user(code); missing = u == null }
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { TextButton(onClick = onBack) { Text(l.pick("‹ Back", "‹ رجوع")) } }
        if (missing) item { Text(l.pick("Profile not available.", "البروفايل مش متاح.")) }
        val x = u ?: return@LazyColumn
        item {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Face(api, x.person.code, x.person.photoV, x.person.female, x.person.stage, Modifier.size(96.dp, 134.dp))
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(x.person.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${l.pick("Level", "مستوى")} ${x.person.stage}/5" + if (x.person.country.isNotBlank()) " · 📍 ${x.person.country}" else "")
                        Text(l.pick("${x.friendsCount} friends", "${x.friendsCount} صديق"), style = MaterialTheme.typography.bodySmall)
                        Text(seen(x.person.lastSeen, l), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (x.bio.isNotBlank()) Text(x.bio, modifier = Modifier.padding(top = 8.dp))
                if (x.email.isNotBlank()) TextButton(onClick = { runCatching { uri.openUri("mailto:${x.email}") } }) { Text("✉️ ${x.email}") }
                if (x.phone.isNotBlank()) TextButton(onClick = { runCatching { uri.openUri("tel:${x.phone.replace(" ", "")}") } }) { Text("📞 ${x.phone}") }
                fun act(a: String) { scope.launch { api.friend(a, code); tick++ } }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    when (x.relation) {
                        "none" -> Button(onClick = { act("request") }) { Text("➕ " + l.pick("Add friend", "إضافة صديق")) }
                        "requested" -> OutlinedButton(onClick = { act("remove") }) { Text(l.pick("Requested · cancel", "اتبعت الطلب · إلغاء")) }
                        "incoming" -> { Button(onClick = { act("accept") }) { Text(l.pick("Accept", "قبول")) }; OutlinedButton(onClick = { act("decline") }) { Text(l.pick("Decline", "رفض")) } }
                        "friend" -> {
                            Button(onClick = { onMessage(code) }) { Text("💬 " + l.pick("Message", "رسالة")) }
                            OutlinedButton(onClick = { act("remove") }) { Text(l.pick("Unfriend", "إلغاء الصداقة")) }
                        }
                        "me" -> Text(l.pick("This is you 🙂", "ده إنت 🙂"))
                    }
                }
                if (x.relation != "me") TextButton(onClick = { scope.launch { if (api.block(code)) onBack() } }) {
                    Text(l.pick("Block", "احظر"), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        item { Text(l.pick("Posts", "البوستات"), style = MaterialTheme.typography.titleMedium) }
        if (x.posts.isEmpty()) item { Text(l.pick("No posts yet.", "لسه مفيش بوستات."), style = MaterialTheme.typography.bodySmall) }
        items(x.posts, key = { it.id }) { p ->
            AppCard(Modifier.clickable { onPost(p.id) }) {
                Text((if (p.hasImage) "🖼️ " else "") + p.text.ifBlank { "…" }, maxLines = 4)
                Text("❤️ ${p.likes} · 💬 ${p.comments}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
internal fun FriendsTab(api: CommunityApi, me: CMe, onProfile: (String) -> Unit, onMessage: (String) -> Unit, onChanged: () -> Unit) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppCard {
            Text(l.pick("Add a friend by code", "ضيف صديق بالكود"), style = MaterialTheme.typography.titleMedium)
            Text(l.pick("Your code: ${me.code}", "كودك: ${me.code}"), fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(code, { code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) }, Modifier.weight(1f), singleLine = true, placeholder = { Text(l.pick("Friend's code", "كود صاحبك")) })
                Spacer(Modifier.width(6.dp))
                Button(enabled = code.length == 8, onClick = { scope.launch {
                    msg = if (api.friend("request", code) != null) { code = ""; onChanged(); l.pick("Request sent ✅", "اتبعت الطلب ✅") } else l.pick("Code not found.", "الكود ده مش موجود.")
                } }) { Text(l.pick("Add", "ضيف")) }
            }
            msg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Text(l.pick("Or tap anyone's name in the feed to open their profile.", "أو دوس على اسم أي حد في الفيد وافتح البروفايل بتاعه."), style = MaterialTheme.typography.labelSmall)
        }
        if (me.incoming.isNotEmpty()) AppCard {
            Text(l.pick("Friend requests", "طلبات الصداقة") + " (${me.incoming.size})", style = MaterialTheme.typography.titleMedium)
            me.incoming.forEach { p ->
                PersonRow(api, p, trailing = {
                    TextButton(onClick = { scope.launch { api.friend("accept", p.code); onChanged() } }) { Text(l.pick("Accept", "قبول")) }
                    TextButton(onClick = { scope.launch { api.friend("decline", p.code); onChanged() } }) { Text("✕") }
                }) { onProfile(p.code) }
            }
        }
        AppCard {
            Text(l.pick("Friends", "الأصدقاء") + " (${me.friends.size})", style = MaterialTheme.typography.titleMedium)
            if (me.friends.isEmpty()) Text(l.pick("No friends yet. Add someone from the feed!", "لسه مفيش أصدقاء. ضيف حد من الفيد!"), style = MaterialTheme.typography.bodySmall)
            me.friends.forEach { p -> PersonRow(api, p, trailing = { TextButton(onClick = { onMessage(p.code) }) { Text("💬") } }) { onProfile(p.code) } }
        }
        if (me.outgoing.isNotEmpty()) AppCard {
            Text(l.pick("Sent requests", "طلبات بعتها"), style = MaterialTheme.typography.titleSmall)
            me.outgoing.forEach { p -> PersonRow(api, p, trailing = { TextButton(onClick = { scope.launch { api.friend("remove", p.code); onChanged() } }) { Text(l.pick("Cancel", "إلغاء")) } }) { onProfile(p.code) } }
        }
    }
}

@Composable
internal fun MessagesTab(api: CommunityApi, me: CMe, onChat: (String) -> Unit) {
    val l = LocalLang.current
    AppCard {
        Text(l.pick("Messages", "الرسايل"), style = MaterialTheme.typography.titleMedium)
        Text(l.pick("You can message your friends only.", "تقدر تبعت رسايل لأصدقائك بس."), style = MaterialTheme.typography.bodySmall)
        val sorted = me.friends.sortedByDescending { me.unread[it.code] ?: 0 }
        if (sorted.isEmpty()) Text(l.pick("Add friends to start chatting.", "ضيف أصدقاء عشان تبدأ تتكلم."), modifier = Modifier.padding(top = 6.dp))
        sorted.forEach { p ->
            PersonRow(api, p, trailing = {
                val n = me.unread[p.code] ?: 0
                if (n > 0) Badge { Text("$n") }
            }) { onChat(p.code) }
        }
    }
}

@Composable
internal fun ChatScreen(api: CommunityApi, code: String, contentPadding: PaddingValues, onBack: () -> Unit, onProfile: (String) -> Unit) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var who by remember { mutableStateOf<CPerson?>(null) }
    var msgs by remember { mutableStateOf<List<CMessage>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var closed by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    suspend fun load() { val r = api.messages(code); if (r == null) closed = true else { who = r.first; msgs = r.second } }
    LaunchedEffect(code) { while (true) { load(); delay(5000) } } // refresh while the chat is open
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.size) }
    Column(Modifier.fillMaxSize().padding(contentPadding)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹") }
            who?.let { p -> Box(Modifier.weight(1f)) { PersonRow(api, p) { onProfile(p.code) } } }
        }
        if (closed) Text(l.pick("You can only message friends.", "الرسايل للأصدقاء بس."), color = MaterialTheme.colorScheme.error)
        LazyColumn(Modifier.weight(1f), state = list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Spacer(Modifier.height(4.dp)) }
            items(msgs) { m ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start) {
                    Text(m.text, Modifier.widthIn(max = 280.dp).background(
                        if (m.mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)).padding(10.dp))
                }
            }
        }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            OutlinedTextField(text, { text = it.take(1000) }, Modifier.weight(1f), maxLines = 4, placeholder = { Text(l.pick("Message…", "اكتب رسالة…")) })
            Spacer(Modifier.width(6.dp))
            Button(enabled = text.isNotBlank() && !closed, onClick = {
                val t = text.trim(); text = ""
                scope.launch {
                    val e = api.sendMessage(code, t)
                    if (e == null) { err = null; load() } else { text = t; err = if (e.startsWith("not_allowed")) l.pick("Please keep it respectful.", "من فضلك خلّي الكلام محترم.") else l.pick("Not sent", "ماتبعتتش") }
                }
            }) { Text(l.pick("Send", "ابعت")) }
        }
    }
}

@Composable
internal fun NotifsTab(api: CommunityApi, me: CMe, onProfile: (String) -> Unit, onPost: (String) -> Unit) {
    val l = LocalLang.current
    AppCard {
        Text(l.pick("Notifications", "الإشعارات"), style = MaterialTheme.typography.titleMedium)
        if (me.notifs.isEmpty()) Text(l.pick("Nothing yet.", "مفيش حاجة لسه."), style = MaterialTheme.typography.bodySmall)
        me.notifs.forEach { n ->
            val (icon, t) = when (n.type) {
                "like" -> "❤️" to l.pick("${n.fromName} liked your post", "${n.fromName} عمل لايك على بوستك")
                "comment" -> "💬" to l.pick("${n.fromName} commented: ${n.text}", "${n.fromName} علّق: ${n.text}")
                "friend_request" -> "➕" to l.pick("${n.fromName} sent you a friend request", "${n.fromName} بعتلك طلب صداقة")
                "friend_accepted" -> "🤝" to l.pick("${n.fromName} accepted your request", "${n.fromName} قبل طلب الصداقة")
                else -> "🔔" to n.fromName
            }
            Row(Modifier.fillMaxWidth().clickable { if (n.postId.isNotBlank()) onPost(n.postId) else onProfile(n.from) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(icon, Modifier.width(30.dp))
                Text(t, Modifier.weight(1f), fontWeight = if (n.read) FontWeight.Normal else FontWeight.SemiBold, maxLines = 2)
            }
        }
    }
}

/** Edit my public profile. Email and phone are optional and shown to friends only if switched on. */
@Composable
internal fun MyProfileEditor(api: CommunityApi, me: CMe, female: Boolean, stage: Int, level: Int, suggestedName: String, suggestedEmail: String, myPhoto: androidx.compose.ui.graphics.ImageBitmap?, onSaved: () -> Unit) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var name by remember(me.code) { mutableStateOf(me.name.ifBlank { suggestedName }) }
    var bio by remember(me.code) { mutableStateOf(me.bio) }
    var country by remember(me.code) { mutableStateOf(me.country.ifBlank { l.pick("Egypt", "مصر") }) }
    var email by remember(me.code) { mutableStateOf(me.email.ifBlank { suggestedEmail }) }
    var phone by remember(me.code) { mutableStateOf(me.phone) }
    var showEmail by remember(me.code) { mutableStateOf(me.showEmail) }
    var showPhone by remember(me.code) { mutableStateOf(me.showPhone) }
    var status by remember { mutableStateOf<String?>(null) }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarFigure(female, stage, Modifier.size(60.dp, 84.dp), myPhoto)
            Column(Modifier.padding(start = 10.dp)) {
                Text(l.pick("My profile", "بروفايلي"), style = MaterialTheme.typography.titleMedium)
                Text(l.pick("Code: ${me.code}", "الكود: ${me.code}"), style = MaterialTheme.typography.bodySmall)
            }
        }
        OutlinedTextField(name, { name = it.take(24) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(l.pick("Display name", "الاسم اللي يظهر")) })
        OutlinedTextField(bio, { bio = it.take(160) }, Modifier.fillMaxWidth(), label = { Text(l.pick("About me (goal, diet…)", "عنّي (هدفي، نظامي…)")) })
        OutlinedTextField(country, { country = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(l.pick("Country", "البلد")) })
        OutlinedTextField(email, { email = it.trim().take(80) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(l.pick("Email (optional)", "الإيميل (اختياري)")) })
        Row(verticalAlignment = Alignment.CenterVertically) { Text(l.pick("Show email to my friends", "اعرض الإيميل لأصدقائي"), Modifier.weight(1f)); Switch(showEmail, { showEmail = it }) }
        OutlinedTextField(phone, { phone = it.filter { c -> c.isDigit() || c == '+' || c == ' ' }.take(20) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(l.pick("Phone (optional)", "الموبايل (اختياري)")) })
        Row(verticalAlignment = Alignment.CenterVertically) { Text(l.pick("Show phone to my friends", "اعرض الموبايل لأصدقائي"), Modifier.weight(1f)); Switch(showPhone, { showPhone = it }) }
        Text(l.pick("Email and phone are never shown to people who aren't your friends.", "الإيميل والموبايل عمرهم ما بيظهروا لحد مش صاحبك."), style = MaterialTheme.typography.labelSmall)
        Button(enabled = name.trim().length >= 2, onClick = { scope.launch {
            val e = api.saveProfile(name.trim(), bio.trim(), country.trim(), email, phone.trim(), showEmail, showPhone, female, stage, level)
            status = when (e) { null -> { onSaved(); l.pick("Saved ✅", "اتحفظ ✅") }; "bad_email" -> l.pick("Check the email.", "راجع الإيميل."); "bad_name" -> l.pick("Choose another name.", "اختار اسم تاني."); else -> l.pick("Not saved", "ماتحفظش") }
        } }, modifier = Modifier.padding(top = 6.dp)) { Text(l.pick("Save", "احفظ")) }
        status?.let { Text(it) }
    }
}
