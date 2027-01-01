package com.nourgad.sahtein.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.itemsIndexed
import kotlinx.coroutines.launch
import com.nourgad.sahtein.domain.Activity
import com.nourgad.sahtein.domain.Calc
import com.nourgad.sahtein.domain.Exercise
import com.nourgad.sahtein.domain.ExerciseDb
import com.nourgad.sahtein.domain.Food
import com.nourgad.sahtein.domain.FoodDb
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.domain.Muscle
import com.nourgad.sahtein.domain.Place
import com.nourgad.sahtein.domain.Plan
import com.nourgad.sahtein.domain.Platform
import com.nourgad.sahtein.domain.S
import com.nourgad.sahtein.domain.Units
import com.nourgad.sahtein.domain.fmt1
import com.nourgad.sahtein.domain.today
import com.nourgad.sahtein.domain.ketoFriendly
import com.nourgad.sahtein.ui.*
import kotlin.math.roundToInt

enum class Tab { TODAY, FOOD, WORKOUTS, FRIENDS, PLAN, SERVICES }

/** Deep-link hosts from the Qetaatak card: sahtein://calories|workout|plan */
fun tabForDeepLink(host: String?): Tab = when (host) {
    "workout" -> Tab.WORKOUTS
    "plan" -> Tab.PLAN
    else -> Tab.TODAY
}

/** What the user told us at setup. Stored as one line in LocalStore. */
internal data class Profile(
    val female: Boolean, val birthYear: Int, val heightCm: Double,
    val weightKg: Double, val goalKg: Double, val activity: Activity, val pace: Double = 0.5,
    val style: com.nourgad.sahtein.domain.DietStyle = com.nourgad.sahtein.domain.DietStyle.BALANCED,
) {
    fun plan() = Calc.plan(female, birthYear, heightCm, weightKg, goalKg, activity, pace, style = style)
    fun encode() = listOf(female, birthYear, heightCm, weightKg, goalKg, activity.name, pace, style.name).joinToString("|")
    companion object {
        fun decode(s: String?): Profile? = try {
            val p = s!!.split("|")
            Profile(p[0].toBoolean(), p[1].toInt(), p[2].toDouble(), p[3].toDouble(), p[4].toDouble(), Activity.valueOf(p[5]), p[6].toDouble(), com.nourgad.sahtein.domain.DietStyle.from(p.getOrNull(7)))
        } catch (_: Exception) { null }
    }
}

/** One logged food, with its nutrition stored so AI results and database foods are treated the same. */
internal data class LogEntry(
    val nameEn: String, val nameAr: String, val detail: String,
    val kcal: Double, val p: Double, val c: Double, val f: Double, val day: Long,
) {
    fun name(l: LangCtx) = if (l.arabic) nameAr.ifBlank { nameEn } else nameEn.ifBlank { nameAr }
    fun encode() = listOf(nameEn, nameAr, detail, kcal, p, c, f, day).joinToString(FS)
    companion object {
        const val FS = "\u001F"
        const val RS = "\u001E"
        fun fromFood(food: Food, unit: String, qty: Double, l: LangCtx, day: Long): LogEntry {
            val g = food.gramsFor(unit, qty)
            return LogEntry(food.en, food.ar, "${fmt(qty)} ${Units.label(unit, l)}", food.kcal * g / 100, food.p * g / 100, food.c * g / 100, food.f * g / 100, day)
        }
        fun fromAi(i: AiItem, day: Long) = LogEntry(i.nameEn, i.nameAr, "${i.grams.roundToInt()} g", i.kcal, i.protein, i.carbs, i.fat, day)
        fun decode(s: String): LogEntry? = try {
            val x = s.split(FS)
            LogEntry(x[0], x[1], x[2], x[3].toDouble(), x[4].toDouble(), x[5].toDouble(), x[6].toDouble(), x[7].toLong())
        } catch (_: Exception) { null }
    }
}

@Composable
fun SahteinApp(initialTab: Tab = Tab.TODAY) {
    val store = remember { LocalStore() }
    var arabic by remember { mutableStateOf(store.get("lang")?.let { it == "ar" } ?: (Platform.language() == "ar")) }
    var female by remember { mutableStateOf(store.get("female") == "1") }
    var theme by remember { mutableStateOf(store.get("theme") ?: "system") }
    var profile by remember { mutableStateOf(Profile.decode(store.get("profile"))) }
    var tab by remember { mutableStateOf(initialTab) }
    var log by remember { mutableStateOf(store.get("log2").orEmpty().split(LogEntry.RS).mapNotNull(LogEntry::decode)) }
    val today = Platform.todayEpochDay()
    fun saveLog(l: List<LogEntry>) {
        log = l.filter { it.day > today - 60 }; store.put("log2", log.joinToString(LogEntry.RS) { it.encode() })
        // Ask for a rating once the app has been useful for a while (the system shows it at most 3 times a year).
        if (log.map { it.day }.distinct().size >= 5 && store.get("review_asked") == null) { store.put("review_asked", "$today"); requestStoreReview() }
    }
    val lang = LangCtx(arabic, female)
    val ai = remember { AiApi(store) }
    val friendsApi = remember { FriendsApi(ai) }
    remember { com.nourgad.sahtein.domain.RecipeBook.publish(com.nourgad.sahtein.domain.RecipeBook.decode(store.get("recipes_v1"))); 0 }
    LaunchedEffect(Unit) { ai.ping(appVersion(), arabic); runCatching { AccountApi(store, ai).autoBackupIfDue() } }
    LaunchedEffect(Unit) {
        val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        if ((store.get("attest_until")?.toLongOrNull() ?: 0L) < now + 86_400_000L) {
            val t = kotlinx.coroutines.suspendCancellableCoroutine<String?> { c -> deviceCheckToken { c.resumeWith(Result.success(it)) } }
            if (t != null) ai.attest(t)?.let { store.put("attest_until", "$it") }
        }
    }
    val saved = remember { Saved(store) }
    val social = remember { SocialApi(ai) }
    val coachApi = remember { CoachApi { ai.installId } }
    val communityApi = remember { CommunityApi { ai.installId } }
    val customEx = remember { com.nourgad.sahtein.domain.CustomExerciseStore({ store.get(it) }, { k, v -> if (v == null) store.remove(k) else store.put(k, v) }).also { it.apply() } }
    val configApi = remember { ConfigApi({ ai.installId }, load = { store.get("remote_cfg") }, save = { store.put("remote_cfg", it) }) }
    val remote by rememberRemoteConfig(configApi)
    var page by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    /** Feature ids shared with the Services tab and seasonal banners. */
    val featureActions: Map<String, () -> Unit> = mapOf(
                                    "ai_photo" to { tab = Tab.FOOD }, "ai_label" to { tab = Tab.FOOD }, "ai_text" to { tab = Tab.FOOD },
                                    "search" to { tab = Tab.FOOD }, "barcode" to { tab = Tab.FOOD }, "restaurants" to { tab = Tab.FOOD },
                                    "recipes" to { tab = Tab.FOOD }, "mealplan" to { tab = Tab.FOOD }, "plan" to { tab = Tab.PLAN }, "diet" to { tab = Tab.PLAN },
                                    "ramadan" to { tab = Tab.TODAY }, "workouts" to { tab = Tab.WORKOUTS }, "progress" to { page = "progress" },
                                    "measurements" to { page = "measure" }, "history" to { page = "history" }, "reports" to { tab = Tab.TODAY },
                                    "water" to { tab = Tab.TODAY }, "supplements" to { page = "supps" }, "reminders" to { tab = Tab.PLAN },
                                    "health" to { tab = Tab.TODAY }, "friends" to { tab = Tab.FRIENDS }, "mycoach" to { tab = Tab.PLAN },
                                    "aicoach" to { page = "coach" }, "coachdash" to { page = "coachdash" }, "account" to { tab = Tab.PLAN }, "services" to { tab = Tab.SERVICES }, "community" to { page = "community" }, "occasions" to { tab = Tab.TODAY }, "social" to { tab = Tab.SERVICES },
    )
    var restoreTick by remember { mutableStateOf(0) }
    fun reloadAll() {
        arabic = store.get("lang")?.let { it == "ar" } ?: arabic
        female = store.get("female") == "1"
        theme = store.get("theme") ?: theme
        profile = Profile.decode(store.get("profile"))
        log = store.get("log2").orEmpty().split(LogEntry.RS).mapNotNull(LogEntry::decode)
        restoreTick++
    }
    val focus = LocalFocusManager.current

    CompositionLocalProvider(
        LocalLang provides lang,
        LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        SahteinTheme(theme) {
            // Tapping anywhere outside a field closes the keyboard (the iPhone number pad has no Done key).
            Surface(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }) {
                val p = profile
                if (p == null) {
                    Onboarding(arabic, female, { arabic = it; store.put("lang", if (it) "ar" else "en") },
                        { female = it; store.put("female", if (it) "1" else "0") }) { np ->
                        profile = np; store.put("profile", np.encode())
                    }
                } else {
                    val plan = remember(p) { p.plan() }
                    LaunchedEffect(Unit) {
                        if (store.get("share_admin") == "1" || store.get("share_meals") == "1" || store.get("coach_linked") == "1") runCatching { syncShared(social, store, saved, log, plan, today) }
                    }
                    val darkNow = bentoDarkFor(theme)
                    Scaffold(
                        topBar = {
                            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(lang.pick("Sahtein", "صحتين"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { theme = if (darkNow) "light" else "dark"; store.put("theme", theme) }) {
                                    Icon(Icons.Default.DarkMode, lang.pick("Theme", "الشكل"))
                                }
                                TextButton(onClick = { arabic = !arabic; store.put("lang", if (arabic) "ar" else "en") }) { Text(if (arabic) "EN" else "عربي") }
                            }
                        },
                        bottomBar = {
                            NavigationBar {
                                listOf(
                                    Triple(Tab.TODAY, Icons.Default.Home, lang.pick("Today", "الرئيسية")),
                                    Triple(Tab.WORKOUTS, Icons.Default.FitnessCenter, lang.pick("Workouts", "التمارين")),
                                    Triple(Tab.FOOD, Icons.Default.AutoAwesome, ""),
                                    Triple(Tab.SERVICES, Icons.Default.Apps, lang.pick("Services", "الخدمات")),
                                    Triple(Tab.PLAN, Icons.Default.Person, lang.pick("My plan", "خطتي")),
                                ).forEach { (t, icon, label) ->
                                    if (t == Tab.FOOD) NavigationBarItem(selected = tab == t, onClick = { tab = t; page = null }, label = null, icon = {
                                        // Big AI button in the middle: opens food logging (AI on top).
                                        Box(Modifier.size(54.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                                            Icon(icon, lang.pick("Log food", "سجّل أكل"), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(28.dp))
                                        }
                                    })
                                    else NavigationBarItem(selected = tab == t, onClick = { tab = t; page = null }, icon = { Icon(icon, null) }, label = { Text(label) })
                                }
                            }
                        },
                    ) { pad ->
                        Box(Modifier.padding(pad)) { key(restoreTick) {
                            if (page != null) Column {
                                TextButton(onClick = { page = null }) { Text(if (arabic) "→ رجوع" else "← Back") }
                                when (page) {
                                    "coach" -> CoachScreenIos(social)
                                    "history" -> HistoryScreenIos(log, plan, saved, today)
                                    "progress" -> ProgressScreenIos(log, plan, saved, today, p.weightKg)
                                    "measure" -> MeasurementsScreenIos(store, today)
                                    "supps" -> SupplementsScreenIos(store, today)
                                    "admin" -> AdminScreenIos(social, onCommunity = { page = "communityadmin" }) { page = "remoteconfig" }
                                    "guide" -> GuideScreen()
                                    "coachdash" -> CoachDashboardScreen(coachApi)
                                    "community" -> {
                                        val st = avatarStateIos(log, plan, saved, today)
                                        CommunityScreen(communityApi, store.get("avatar_female")?.let { it == "1" } ?: p.female, st.stage, st.stage,
                                            store.get("nickname").orEmpty(), store.get("community_rules") == "1", onAcceptRules = { store.put("community_rules", "1") },
                                            suggestedEmail = store.get("acct_email").orEmpty(),
                                            myPhoto = remember { store.get("avatar_photo")?.let { decodeBase64Image(it) } })
                                    }
                                    "communityadmin" -> CommunityAdminScreen(communityApi)
                                    "remoteconfig" -> RemoteConfigEditor(configApi, kotlinx.datetime.LocalDate.fromEpochDays(today.toInt()).toString())
                                }
                            } else when (tab) {
                                Tab.TODAY -> TodayScreen(p, plan, today, log, saved, store, social, { page = it }, remote, { id -> featureActions[id]?.invoke() }, communityApi, { tab = Tab.FOOD }) { e -> saveLog(log - e) }
                                Tab.FOOD -> FoodScreen(ai, today, store, plan, p.style) { added -> saveLog(log + added); tab = Tab.TODAY }
                                Tab.WORKOUTS -> WorkoutsScreen(saved, today, customEx)
                                Tab.FRIENDS -> FriendsScreen(friendsApi, store, today, log, plan, saved)
                                Tab.SERVICES -> ServicesScreen(featureActions, hide = setOf("fasting"), top = { AdvertiseCard(remote); SocialLinksCard(remote) })
                                Tab.PLAN -> PlanScreen(p, plan, store, today, social, coachApi, { page = it }, { scope.launch { syncShared(social, store, saved, log, plan, today) } }, { reloadAll() }, { st -> val np = p.copy(style = st); profile = np; store.put("profile", np.encode()) }) { profile = null; store.remove("profile") }
                            }
                        } }
                    }
                }
            }
        }
    }
}

@Composable
private fun bentoDarkFor(mode: String): Boolean = mode == "dark" || (mode == "system" && androidx.compose.foundation.isSystemInDarkTheme())

@Composable
private fun Onboarding(arabic: Boolean, female: Boolean, onLang: (Boolean) -> Unit, onFemale: (Boolean) -> Unit, onDone: (Profile) -> Unit) {
    val l = LocalLang.current
    var age by remember { mutableStateOf("") }
    var h by remember { mutableStateOf("") }
    var w by remember { mutableStateOf("") }
    var g by remember { mutableStateOf("") }
    var act by remember { mutableStateOf(Activity.LIGHT) }
    val ageN = age.toIntOrNull(); val hN = h.toDoubleOrNull(); val wN = w.toDoubleOrNull(); val gN = g.toDoubleOrNull() ?: wN
    val valid = ageN != null && ageN in 13..90 && hN != null && hN in 120.0..230.0 && wN != null && wN in 30.0..300.0 && gN != null && gN in 30.0..300.0
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(l.pick("Welcome to Sahtein", "أهلاً بيك في صحتين"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { onLang(!arabic) }) { Text(if (arabic) "EN" else "عربي") }
            }
            Text(l.pick("Tell us a little about you and we'll set your daily calories.", "قولنا شوية حاجات عنك وإحنا نحسبلك سعراتك اليومية."),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item { Segmented(listOf(false to l.pick("Male", "ذكر"), true to l.pick("Female", "أنثى")), female, onFemale) }
        item { NumberField(l.pick("Age", "السن"), age, { age = it }) }
        item { NumberField(l.pick("Height (cm)", "الطول (سم)"), h, { h = it }) }
        item { NumberField(l.pick("Weight (kg)", "الوزن (كجم)"), w, { w = it }) }
        item { NumberField(l.pick("Goal weight (kg)", "الوزن اللي عايز توصله (كجم)"), g, { g = it }) }
        item { SectionTitle(l.pick("How active are you?", "حركتك عاملة إزاي؟")) }
        items(Activity.entries) { a ->
            AppCard(Modifier.clickable { act = a }, color = if (a == act) MaterialTheme.colorScheme.primaryContainer else null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(a == act, onClick = { act = a })
                    Text(l.t(a.label))
                }
            }
        }
        item {
            Button(enabled = valid, modifier = Modifier.fillMaxWidth().height(54.dp), onClick = {
                onDone(Profile(female, Platform.today().year - ageN!!, hN!!, wN!!, gN!!, act))
            }) { Text(l.pick("Calculate my plan", "احسبلي خطتي")) }
        }
    }
}

@Composable
private fun TodayScreen(
    profile: Profile, plan: Plan, today: Long, all: List<LogEntry>, saved: Saved, store: LocalStore, social: SocialApi, onPage: (String) -> Unit,
    remote: com.nourgad.sahtein.domain.RemoteConfig, onFeature: (String) -> Unit, communityApi: CommunityApi,
    onAdd: () -> Unit, onRemove: (LogEntry) -> Unit,
) {
    val l = LocalLang.current
    val entries = all.filter { it.day == today }
    var currentKg by remember { mutableStateOf(saved.weights().lastOrNull()?.kg ?: profile.weightKg) }
    val kcal = entries.sumOf { it.kcal }.roundToInt()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(tr(S.hello), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { InboxCard(social, store) } }
        item {
            val st = remember(all.size, today) { avatarStateIos(all, plan, saved, today) }
            var female by remember { mutableStateOf(store.get("avatar_female")?.let { it == "1" } ?: profile.female) }
            var photoB64 by remember { mutableStateOf(store.get("avatar_photo")) }
            val photo = remember(photoB64) { photoB64?.let { decodeBase64Image(it) } }
            val tScope = rememberCoroutineScope()
            val picker = rememberPhotoPicker { b -> if (b != null) { photoB64 = b; store.put("avatar_photo", b); tScope.launch { communityApi.uploadPhoto(b) } } }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AvatarCard(female, st, onGender = { female = it; store.put("avatar_female", if (it) "1" else "0") }, photo = photo,
                    onPhoto = { picker.pick(false) }, onRemovePhoto = { photoB64 = null; store.remove("avatar_photo"); tScope.launch { communityApi.removePhoto() } })
                OutlinedButton(onClick = { onPage("community") }, modifier = Modifier.fillMaxWidth()) {
                    Text("👥 " + LocalLang.current.pick("Community: share and cheer each other on", "المجتمع: شارك وشجّع غيرك"))
                }
            }
        }
        item {
            // Reminders are off until the user turns them on: ask once here instead of hiding it in My plan.
            var asked by remember { mutableStateOf(store.get("rem_on") != null) }
            val l = LocalLang.current
            if (!asked) AppCard(color = MaterialTheme.colorScheme.secondaryContainer) {
                Text("🔔 " + l.pick("Turn on reminders?", "تشغّل التذكيرات؟"), style = MaterialTheme.typography.titleMedium)
                Text(l.pick("Meal and water reminders help you keep logging. You can change the times in My plan.",
                    "تذكير الوجبات والماية بيساعدك تفضل تسجّل. تقدر تغيّر المواعيد من خطتي."), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    Button(onClick = {
                        store.put("rem_on", "1"); asked = true
                        Reminders.schedule(reminderList(store, l)) { ok -> if (!ok) store.put("rem_on", "0") }
                    }) { Text(l.pick("Turn on", "شغّلها")) }
                    TextButton(onClick = { store.put("rem_on", "0"); asked = true }) { Text(l.pick("Not now", "مش دلوقتي")) }
                }
            }
        }
        item {
            var dismissed by remember { mutableStateOf(store.get("season_dismissed")) }
            SeasonalCard(kotlinx.datetime.LocalDate.fromEpochDays(today.toInt()).toString(), remote, dismissed,
                onDismiss = { store.put("season_dismissed", it); dismissed = it }, onAction = onFeature)
        }
        item {
            var seen by remember { mutableStateOf(store.get("guide_seen")) }
            if (seen != GUIDE_VERSION) WhatsNewCard(
                onOpen = { store.put("guide_seen", GUIDE_VERSION); seen = GUIDE_VERSION; onPage("guide") },
                onDismiss = { store.put("guide_seen", GUIDE_VERSION); seen = GUIDE_VERSION })
        }
        item {
            HomeGoalCard(kcal, plan.targetKcal, entries.sumOf { it.p }, plan.proteinG, entries.sumOf { it.c }, plan.carbsG, entries.sumOf { it.f }, plan.fatG, onAddMeal = onAdd)
        }
        item {
            var steps by remember { mutableStateOf<Int?>(null) }
            LaunchedEffect(Unit) { if (HealthData.available && store.get("health_on") == "1") HealthData.read { st, _ -> steps = st } }
            ActivityCard(steps, (saved.workouts(today) * 40), saved.workouts(today))
        }
        item {
            var rOn by remember { mutableStateOf(store.get("ramadan_on") == "1") }
            var rCity by remember { mutableStateOf(store.get("ramadan_city") ?: "cairo") }
            if (ramadanCardVisible(today, rOn)) RamadanCard(today, rOn, rCity, plan.targetKcal,
                onToggle = { rOn = it; store.put("ramadan_on", if (it) "1" else "0"); rescheduleReminders(store, l) },
                onCity = { rCity = it; store.put("ramadan_city", it); rescheduleReminders(store, l) })
        }
        item { MotivationCard(today, all, plan, profile.weightKg, currentKg, profile.goalKg) }
        item { WaterCard(saved, today) }
        item { WeightGoalCard(saved, today, profile.weightKg, profile.goalKg, plan) { currentKg = it } }
        item { FastingCard(store) }
        item { HealthCard(saved) }
        item { ReportsCard(today, all, plan, saved) }
        if (entries.isNotEmpty()) item {
            SectionTitle(l.pick("Today's food", "أكل النهارده"))
            MealMacros(entries.sumOf { it.kcal }, entries.sumOf { it.p }, entries.sumOf { it.c }, entries.sumOf { it.f })
        }
        items(entries) { e ->
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.name(l), fontWeight = FontWeight.SemiBold)
                        Text("${e.detail} · ${e.kcal.roundToInt()} ${l.pick("kcal", "سعرة")} · " +
                            l.pick("P ${e.p.roundToInt()} · C ${e.c.roundToInt()} · F ${e.f.roundToInt()}", "ب ${e.p.roundToInt()} · ك ${e.c.roundToInt()} · د ${e.f.roundToInt()}"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onRemove(e) }) { Icon(Icons.Default.Delete, l.pick("Remove", "امسح")) }
                }
            }
        }
    }
}

@Composable
private fun FoodScreen(ai: AiApi, today: Long, store: LocalStore, plan: Plan, style: com.nourgad.sahtein.domain.DietStyle, onAdd: (List<LogEntry>) -> Unit) {
    val l = LocalLang.current
    var page by remember { mutableStateOf(0) } // 0 food, 1 recipes, 2 meal plan, 3 restaurants
    var picked by remember { mutableStateOf<Food?>(null) }
    var recipes by remember { mutableStateOf(com.nourgad.sahtein.domain.RecipeBook.decode(store.get("recipes_v1"))) }
    fun saveRecipes(list: List<com.nourgad.sahtein.domain.Recipe>) {
        recipes = list; store.put("recipes_v1", com.nourgad.sahtein.domain.RecipeBook.encode(list)); com.nourgad.sahtein.domain.RecipeBook.publish(list)
    }
    if (page != 0) {
        Column {
            TextButton(onClick = { page = 0 }, modifier = Modifier.padding(start = 8.dp)) { Text(l.pick("‹ Back to food", "‹ ارجع للأكل")) }
            if (page == 1) RecipeBookScreen(recipes, onSave = { r -> saveRecipes(recipes.filter { it.id != r.id } + r) }, onDelete = { r -> saveRecipes(recipes - r) })
            else if (page == 3) RestaurantsScreen(onPick = { picked = it; page = 0 })
            else MealPlanScreen(plan.targetKcal, style, onShare = { shareText(it) },
                initialBudget = store.get("plan_budget")?.toIntOrNull(), onBudget = { b -> if (b == null) store.remove("plan_budget") else store.put("plan_budget", "$b") })
        }
        return
    }
    var q by remember { mutableStateOf("") }
    val results = remember(q) { FoodDb.search(q, 60) }
    val scope = rememberCoroutineScope()
    var product by remember { mutableStateOf<Product?>(null) }
    var scanMsg by remember { mutableStateOf<String?>(null) }
    val scanner = rememberBarcodeScanner { code ->
        if (code != null) { scanMsg = l.pick("Looking up $code…", "بندوّر على $code…")
            scope.launch { product = OpenFoodFacts.lookup(code); scanMsg = if (product == null) l.pick("Product not found. Try the 🏷️ label photo in AI logging.", "المنتج مش موجود. جرّب تصوير الملصق 🏷️ من التسجيل بالذكاء.") else null }
        }
    }
    Column(Modifier.padding(16.dp)) {
        if (scanner.available) OutlinedButton(onClick = { scanner.scan() }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Icon(Icons.Default.QrCodeScanner, null); Spacer(Modifier.width(8.dp)); Text(l.pick("Scan a barcode", "امسح باركود"))
        }
        scanMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            OutlinedButton(onClick = { page = 1 }, Modifier.weight(1f)) { Text("🍲 " + l.pick("My recipes", "وصفاتي")) }
            OutlinedButton(onClick = { page = 2 }, Modifier.weight(1f)) { Text("📅 " + l.pick("Meal plan", "خطة الأسبوع")) }
        }
        OutlinedButton(onClick = { page = 3 }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) { Text("🍔 " + l.pick("Restaurants: McDonald's, KFC, koshary…", "المطاعم: ماكدونالدز، كنتاكي، كشري…")) }
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, null) },
            placeholder = { Text(l.pick("Search ${FoodDb.all.size} foods… e.g. foul, koshary", "دوّر في ${FoodDb.all.size} أكلة… مثلاً فول، كشري")) })
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (q.isBlank()) item { AiLogCard(ai) { items -> onAdd(items.map { LogEntry.fromAi(it, today) }) } }
            items(results, key = { it.id }) { f ->
                AppCard(Modifier.clickable { picked = f }) {
                    Text(f.name(l) + if (f.ketoFriendly()) "  🥑" else "", fontWeight = FontWeight.SemiBold)
                    val u = f.units.first()
                    val g = u.second / 100
                    Text("${(f.kcal * g).roundToInt()} ${l.pick("kcal", "سعرة")} / ${Units.label(u.first, l)} · " +
                        l.pick("P ${(f.p * g).roundToInt()} · C ${(f.c * g).roundToInt()} · F ${(f.f * g).roundToInt()}", "ب ${(f.p * g).roundToInt()} · ك ${(f.c * g).roundToInt()} · د ${(f.f * g).roundToInt()}"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    product?.let { pr ->
        var grams by remember(pr) { mutableStateOf(fmt(pr.servingG ?: 100.0)) }
        val g = grams.toDoubleOrNull() ?: 0.0
        AlertDialog(
            onDismissRequest = { product = null },
            title = { Text(pr.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(l.pick("${pr.kcal100.roundToInt()} kcal per 100 g", "${pr.kcal100.roundToInt()} سعرة لكل ١٠٠ جم"), style = MaterialTheme.typography.bodySmall)
                    NumberField(l.pick("Grams eaten", "أكلت كام جرام"), grams, { grams = it })
                    Text("= ${(pr.kcal100 * g / 100).roundToInt()} ${l.pick("kcal", "سعرة")}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
            },
            confirmButton = { Button(enabled = g > 0, onClick = {
                onAdd(listOf(LogEntry(pr.name, pr.name, "${g.roundToInt()} g", pr.kcal100 * g / 100, pr.p100 * g / 100, pr.c100 * g / 100, pr.f100 * g / 100, today)))
                product = null
            }) { Text(l.pick("Add", "ضيف")) } },
            dismissButton = { TextButton(onClick = { product = null }) { Text(l.pick("Cancel", "إلغاء")) } },
        )
    }
    picked?.let { f ->
        var unit by remember(f) { mutableStateOf(f.units.first().first) }
        var qty by remember(f) { mutableStateOf("1") }
        val qn = qty.toDoubleOrNull() ?: 0.0
        AlertDialog(
            onDismissRequest = { picked = null },
            title = { Text(f.name(l)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(l.pick("Quantity", "الكمية"), qty, { qty = it })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        f.units.take(3).forEach { (u, _) ->
                            FilterChip(unit == u, onClick = { unit = u }, label = { Text(Units.label(u, l)) })
                        }
                    }
                    Text("= ${(f.kcal * f.gramsFor(unit, qn) / 100).roundToInt()} ${l.pick("kcal", "سعرة")}", style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary)
                }
            },
            confirmButton = { Button(enabled = qn > 0, onClick = { onAdd(listOf(LogEntry.fromFood(f, unit, qn, l, today))); picked = null }) { Text(l.pick("Add", "ضيف")) } },
            dismissButton = { TextButton(onClick = { picked = null }) { Text(l.pick("Cancel", "إلغاء")) } },
        )
    }
}

@Composable
private fun WorkoutsScreen(saved: Saved, today: Long, customEx: com.nourgad.sahtein.domain.CustomExerciseStore) {
    val l = LocalLang.current
    var doneToday by remember { mutableStateOf(saved.workouts(today)) }
    val uri = LocalUriHandler.current
    var place by remember { mutableStateOf(Place.GYM) }
    var muscle by remember { mutableStateOf<Muscle?>(null) }
    var open by remember { mutableStateOf<Exercise?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Segmented(listOf(Place.GYM to "🏋️ " + tr(S.gym), Place.HOME to "🏠 " + tr(S.home)), place, { place = it }) }
        if (doneToday > 0) item { Text(l.pick("✅ $doneToday exercises done today", "✅ خلصت $doneToday تمرين النهارده"), color = MaterialTheme.colorScheme.primary) }
        item { MuscleLoadCard(com.nourgad.sahtein.domain.Progression.muscleLoad(remember(doneToday) { saved.setsOn(today) })) }
        item { MyExercisesCard(customEx, place) { id -> ExerciseDb.byId[id]?.let { e -> muscle = e.muscle; open = e } } }
        item { BodyMap(onMuscle = { muscle = it }) }
        muscle?.let { m ->
            item { SectionTitle(tr(m.label)) }
            items(ExerciseDb.all.filter { it.muscle == m && it.place == place }, key = { it.id }) { e ->
                AppCard(Modifier.clickable { open = if (open == e) null else e }) {
                    Text(l.t(e.name), fontWeight = FontWeight.SemiBold)
                    Text("${e.sets} × ${e.reps} · ${l.t(e.equipment)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (open == e) {
                        Spacer(Modifier.height(8.dp))
                        if (com.nourgad.sahtein.domain.CustomExerciseStore.isCustom(e.id)) ExercisePhoto(customEx, e.id)
                        ExerciseInfo(e)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { runCatching { uri.openUri(e.youtubeUrl()) } }) { Text("▶ " + l.pick("Video", "فيديو")) }
                            OutlinedButton(onClick = { runCatching { uri.openUri(e.arabicSearchUrl()) } }) { Text(l.pick("Arabic videos", "شرح بالعربي")) }
                        }
                        SetLogger(e, saved, today) { doneToday = saved.workouts(today) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanScreen(p: Profile, plan: Plan, store: LocalStore, today: Long, social: SocialApi, coachApi: CoachApi, onOpen: (String) -> Unit, onShareChanged: () -> Unit, onRestored: () -> Unit, onStyle: (com.nourgad.sahtein.domain.DietStyle) -> Unit, onReset: () -> Unit) {
    val l = LocalLang.current
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            AppCard {
                Text(l.pick("Your daily plan", "خطتك اليومية"), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                StatRow(l.pick("Calories", "السعرات"), "${plan.targetKcal}")
                StatRow(l.pick("Protein", "بروتين"), "${plan.proteinG} ${l.pick("g", "جم")}")
                StatRow(l.pick("Carbs", "كارب"), "${plan.carbsG} ${l.pick("g", "جم")}")
                StatRow(l.pick("Fat", "دهون"), "${plan.fatG} ${l.pick("g", "جم")}")
                StatRow(l.pick("Maintenance", "سعرات الثبات"), "${plan.tdee}")
                GoalEtaSection(plan, p.weightKg, p.goalKg)
            }
        }
        item { DietStyleCard(p.style, plan, plan.under18, onPick = onStyle) }
        if (plan.under18) item {
            AppCard { Text(l.pick("Under 18: we don't set a weight-loss plan. Talk to a doctor about healthy growth.", "تحت ١٨ سنة: مش بنعمل خطة تخسيس. اتكلم مع دكتور عن النمو الصحي.")) }
        }
        item {
            AppCard {
                StatRow(l.pick("Weight", "الوزن"), "${fmt(p.weightKg)} ${l.pick("kg", "كجم")}")
                StatRow(l.pick("Goal", "الهدف"), "${fmt(p.goalKg)} ${l.pick("kg", "كجم")}")
                StatRow(l.pick("Activity", "الحركة"), l.t(p.activity.label))
            }
        }
        item { MoreToolsCard(social, onOpen) }
        item { MyCoachCard(coachApi) { linked -> val was = store.get("coach_linked") == "1"; store.put("coach_linked", if (linked) "1" else "0"); if (linked && !was) onShareChanged() } }
        item { SharingCard(social, store, onShareChanged) }
        item { AccountCardIos(remember { AccountApi(store, AiApi(store)) }, onRestored) }
        item { RemindersCard(store) }
        item { BackupCard(store, today, onRestored) }
        item { OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) { Text(l.pick("Edit my details", "عدّل بياناتي")) } }
    }
}

private fun mealNow(): String {
    val h = Platform.hourNow()
    return when (h) { in 4..10 -> "breakfast"; in 11..16 -> "lunch"; in 17..22 -> "dinner"; else -> "snack" }
}

@Composable
private fun AiLogCard(ai: AiApi, onAdd: (List<AiItem>) -> Unit) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<String?>(null) }
    var label by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var answer by remember { mutableStateOf<AiAnswer?>(null) }
    var items by remember { mutableStateOf<List<AiItem>>(emptyList()) }
    val chosen = remember { mutableStateMapOf<String, String>() }
    val meal = remember { mealNow() }
    val picker = rememberPhotoPicker { if (it != null) { photo = it; message = null } }

    fun handle(r: AiResult) {
        busy = false
        when (r) {
            is AiResult.Ok -> { answer = r.answer; items = r.answer.items; chosen.clear()
                if (r.answer.items.isEmpty() && r.answer.questions.isEmpty()) message = l.pick("Couldn't recognise food. Try describing it.", "ماقدرناش نعرف الأكل. جرّب توصفه بالكلام.") }
            is AiResult.Resting -> message = l.pick("AI is resting for today (${r.quota.used}/${r.quota.limit}). Search the list below and come back tomorrow.", "الذكاء خلص استخدامه النهارده (${r.quota.used}/${r.quota.limit}). دوّر في القايمة وارجع بكرة.")
            AiResult.Busy -> message = l.pick("AI is busy right now, try again in a minute.", "الذكاء مشغول دلوقتي، جرّب كمان دقيقة.")
            AiResult.Offline -> message = l.pick("Can't reach AI. Check your internet.", "مش قادرين نوصل للذكاء. اتأكد من النت.")
        }
    }

    AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
        Text("✨ " + l.pick("Log with AI", "سجّل بالذكاء الاصطناعي"), style = MaterialTheme.typography.titleMedium)
        Text(l.pick("Snap your plate or describe it, e.g. \"plate of koshary and a tea with 2 sugars\". Use the keyboard mic to speak. 🏷️ reads a pack's nutrition label: write how much you ate.",
            "صوّر طبقك أو اكتب اللي أكلته، مثلاً \"طبق كشري وكوباية شاي بمعلقتين سكر\". ولو عايز تتكلم دوس المايك اللي في الكيبورد. وزرار 🏷️ بيقرا ملصق القيم الغذائية اللي على الباكو: اكتب أكلت قد إيه."),
            style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), minLines = 2,
            placeholder = { Text(l.pick("What did you eat?", "أكلت إيه؟")) })
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (picker.cameraAvailable) OutlinedButton(onClick = { label = false; picker.pick(true) }) { Icon(Icons.Default.PhotoCamera, null) }
            OutlinedButton(onClick = { label = false; picker.pick(false) }) { Icon(Icons.Default.Image, null) }
            OutlinedButton(onClick = { label = true; picker.pick(picker.cameraAvailable) }) { Text("🏷️") }
            if (photo != null) AssistChip(onClick = { photo = null }, label = {
                Text(if (label) l.pick("Label ✓  ✕", "الملصق ✓  ✕") else l.pick("Photo ✓  ✕", "الصورة ✓  ✕"))
            })
            Spacer(Modifier.weight(1f))
            Button(enabled = !busy && (photo != null || text.trim().length >= 3), onClick = {
                busy = true; message = null; answer = null
                scope.launch { handle(photo?.let { ai.analyzePhoto(it, text.trim(), meal, label) } ?: ai.analyzeText(text.trim(), meal)) }
            }) { Text(if (busy) l.pick("Thinking…", "بيفكر…") else l.pick("Analyze", "حلّل")) }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        message?.let { Text(it, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error) }

        answer?.let { a ->
            Spacer(Modifier.height(10.dp))
            a.questions.forEach { q ->
                Text(if (l.arabic) q.ar else q.en, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    q.options.take(3).forEach { o ->
                        FilterChip(chosen[q.id] == o.en, onClick = { chosen[q.id] = o.en }, label = { Text(if (l.arabic) o.ar else o.en) })
                    }
                }
            }
            if (a.questions.isNotEmpty()) {
                OutlinedButton(enabled = !busy && chosen.isNotEmpty(), onClick = {
                    busy = true; message = null
                    val answers = a.questions.mapNotNull { q -> chosen[q.id]?.let { q.en to it } }
                    scope.launch { handle(ai.refine(a.session, photo, text.trim(), meal, items, answers, label && photo != null)) }
                }) { Text(l.pick("Update with my answers", "حدّث بإجاباتي")) }
            }
            itemsColumn(items, l) { i, g -> items = items.toMutableList().also { it[i] = it[i].withGrams(g) } }
            val note = if (l.arabic) a.noteAr else a.noteEn
            if (note.isNotBlank()) Text(note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            if (items.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Button(onClick = { onAdd(items); answer = null; items = emptyList(); text = ""; photo = null }, modifier = Modifier.fillMaxWidth()) {
                    Text(l.pick("Add ${items.sumOf { it.kcal }.roundToInt()} kcal to today", "ضيف ${items.sumOf { it.kcal }.roundToInt()} سعرة للنهارده"))
                }
            }
            Text(l.pick("AI used today: ${a.quota.used}/${a.quota.limit}", "استخدام الذكاء النهارده: ${a.quota.used}/${a.quota.limit}"),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun itemsColumn(items: List<AiItem>, l: LangCtx, onGrams: (Int, Double) -> Unit) {
    items.forEachIndexed { i, it ->
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (l.arabic) it.nameAr.ifBlank { it.nameEn } else it.nameEn, fontWeight = FontWeight.SemiBold)
                Text("${it.kcal.roundToInt()} ${l.pick("kcal", "سعرة")} · P ${it.protein.roundToInt()} · C ${it.carbs.roundToInt()} · F ${it.fat.roundToInt()}",
                    style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { onGrams(i, (it.grams - 25).coerceAtLeast(5.0)) }) { Text("−", style = MaterialTheme.typography.titleLarge) }
            Text("${it.grams.roundToInt()} ${l.pick("g", "جم")}")
            IconButton(onClick = { onGrams(i, it.grams + 25) }) { Text("+", style = MaterialTheme.typography.titleLarge) }
        }
    }
}

private val defaultReminders = listOf(
    Triple("breakfast", 9 * 60, Pair("Breakfast time 🍳", "وقت الفطار 🍳")),
    Triple("lunch", 15 * 60, Pair("Lunch time 🍲", "وقت الغدا 🍲")),
    Triple("dinner", 20 * 60 + 30, Pair("Dinner time 🥗", "وقت العشا 🥗")),
)

/** Everything to schedule right now: normal meals and daytime water, or suhoor/iftar and night water in Ramadan mode. */
private fun reminderList(store: LocalStore, l: LangCtx): List<Reminder> {
    val water = store.get("rem_water") != "0"
    val ramadan = store.get("ramadan_on") == "1"
    if (ramadan) {
        val city = com.nourgad.sahtein.domain.Ramadan.city(store.get("ramadan_city"))
        val today = Platform.todayEpochDay()
        val offset = Platform.utcOffsetMinutes()
        // iPhone keeps at most 64 pending notifications: 25 days × 2 + 4 water reminders.
        val days = (today until today + 25).flatMap { d ->
            val t = com.nourgad.sahtein.domain.Ramadan.times(d, city, offset)
            listOf(
                Reminder("suhoor$d", t.suhoorReminder / 60, t.suhoorReminder % 60, l.pick("Suhoor time 🌙", "وقت السحور 🌙"),
                    l.pick("Fajr at ${com.nourgad.sahtein.domain.clockLabel(t.fajr)}. Eat something filling and drink water.", "الفجر الساعة ${com.nourgad.sahtein.domain.clockLabel(t.fajr)}. كُل حاجة تشبّعك واشرب ماية."), d),
                Reminder("iftar$d", t.maghrib / 60, t.maghrib % 60, l.pick("Iftar time 🌅", "مدفع الإفطار 🌅"),
                    l.pick("Start with water and dates, then log your iftar in Sahtein.", "افطر على ماية وتمر، وبعدين سجّل فطارك في صحتين."), d),
            )
        }
        val t0 = com.nourgad.sahtein.domain.Ramadan.times(today, city, offset)
        val nightWater = if (water) (1..4).map { i ->
            val m = (t0.maghrib + i * 75).mod(1440)
            Reminder("nwater$i", m / 60, m % 60, l.pick("Water break 💧", "اشرب ماية 💧"), l.pick("Spread your water between iftar and suhoor.", "وزّع الماية بين الفطار والسحور."))
        } else emptyList()
        return days + nightWater
    }
    val meals = defaultReminders.map { (id, def, t) ->
        val m = store.get("rem_$id")?.toIntOrNull() ?: def
        Reminder(id, m / 60, m % 60, if (l.arabic) t.second else t.first, l.pick("Log your meal in Sahtein so you stay on plan.", "سجّل وجبتك في صحتين عشان تفضل ماشي على الخطة."))
    }
    val dayWater = if (water) (10..22 step 2).map { h -> Reminder("water$h", h, 0, l.pick("Water break 💧", "اشرب ماية 💧"), l.pick("A glass of water now keeps you going.", "كوباية ماية دلوقتي هتفرق معاك.")) } else emptyList()
    return meals + dayWater
}

/** Re-schedules after Ramadan mode or city changes (only if reminders are on). */
internal fun rescheduleReminders(store: LocalStore, l: LangCtx) {
    if (store.get("rem_on") == "1") Reminders.schedule(reminderList(store, l)) {}
}

@Composable
private fun RemindersCard(store: LocalStore) {
    val l = LocalLang.current
    var on by remember { mutableStateOf(store.get("rem_on") == "1") }
    var water by remember { mutableStateOf(store.get("rem_water") != "0") }
    val times = remember { mutableStateMapOf<String, Int>().apply { defaultReminders.forEach { (id, m, _) -> put(id, store.get("rem_$id")?.toIntOrNull() ?: m) } } }
    var status by remember { mutableStateOf<String?>(null) }

    fun apply() {
        store.put("rem_on", if (on) "1" else "0"); store.put("rem_water", if (water) "1" else "0")
        times.forEach { (k, v) -> store.put("rem_$k", "$v") }
        if (!on) { Reminders.cancelAll(); status = null; return }
        Reminders.schedule(reminderList(store, l)) { ok ->
            status = if (ok) null else l.pick("Notifications are off for Sahtein. Turn them on in Settings › Sahtein › Notifications.", "الإشعارات مقفولة لصحتين. افتحها من الإعدادات › صحتين › الإشعارات.")
            if (!ok) { on = false; store.put("rem_on", "0") }
        }
    }

    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("⏰ " + l.pick("Meal & water reminders", "تذكير الوجبات والماية"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Switch(on, onCheckedChange = { on = it; apply() })
        }
        if (on) {
            defaultReminders.forEach { (id, _, t) ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Text(if (l.arabic) t.second else t.first, modifier = Modifier.weight(1f))
                    IconButton(onClick = { times[id] = ((times[id] ?: 0) - 30).mod(24 * 60); apply() }) { Text("−", style = MaterialTheme.typography.titleLarge) }
                    Text(minuteLabel(times[id] ?: 0), fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { times[id] = ((times[id] ?: 0) + 30).mod(24 * 60); apply() }) { Text("+", style = MaterialTheme.typography.titleLarge) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Text(l.pick("Water every 2 hours (10:00–22:00)", "ماية كل ساعتين (١٠ الصبح لـ ١٠ بالليل)"), modifier = Modifier.weight(1f))
                Switch(water, onCheckedChange = { water = it; apply() })
            }
        }
        status?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}


/** Character level from the last 14 days (days on target, days logged, exercises done). */
internal fun avatarStateIos(entries: List<LogEntry>, plan: com.nourgad.sahtein.domain.Plan, saved: Saved, today: Long): com.nourgad.sahtein.domain.AvatarState {
    val days = (today - 13)..today
    val logged = days.count { d -> entries.any { it.day == d } }
    val on = days.count { d -> entries.any { it.day == d } && dayFacts(d, entries, plan, saved).onTarget }
    return com.nourgad.sahtein.domain.Avatar.compute(on, logged, days.sumOf { saved.workouts(it) }.coerceAtMost(8))
}
