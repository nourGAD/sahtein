package com.nourgad.sahtein.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nourgad.sahtein.data.MealSlot
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.domain.Muscle
import com.nourgad.sahtein.domain.Place
import com.nourgad.sahtein.domain.S
import java.time.LocalTime

private val tabs = listOf("today", "services", "log", "workouts", "progress")

/** The meal closest to now: the last one whose time has come (up to 1 h early), else the first. */
fun currentSlot(slots: List<MealSlot>): MealSlot? {
    val now = LocalTime.now().let { it.hour * 60 + it.minute }
    return slots.lastOrNull { it.minuteOfDay <= now + 60 } ?: slots.firstOrNull()
}

@Composable
fun AppRoot(vm: AppVM, openRequest: String?, onOpenHandled: () -> Unit, requestNotifications: () -> Unit) {
    // The user's chosen language decides right-to-left or left-to-right everywhere.
    val dir = if (vm.isArabic()) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides dir) {
        AppRootContent(vm, openRequest, onOpenHandled, requestNotifications)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppRootContent(vm: AppVM, openRequest: String?, onOpenHandled: () -> Unit, requestNotifications: () -> Unit) {
    val state by vm.profile.collectAsStateWithLifecycle()
    if (!state.loaded) { Box(Modifier.fillMaxSize()); return }
    val profile = state.profile
    if (profile == null) {
        OnboardingScreen(vm, requestNotifications)
        return
    }
    val lang = LangCtx(vm.isArabic(), profile.female)
    val nav = rememberNavController()
    val slots by vm.slots.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "today"
    val topRoute = route.substringBefore('/')
    var place by rememberSaveable { mutableStateOf(Place.GYM) }

    // Open the AI tab first while AI is available; otherwise go straight to normal search.
    fun defaultTab(): Int = if (!vm.ai.configured || vm.aiQuota.value?.available == false) 1 else 0
    fun go(r: String) = nav.navigate(r) { launchSingleTop = true }
    fun log(tab: Int) = currentSlot(slots)?.let { go("log/${it.id}/${vm.today()}/$tab") }
    /** Feature ids shared with the Services tab and seasonal banners. */
    val featureActions: Map<String, () -> Unit> = mapOf(
                        "ai_photo" to { log(0) }, "ai_label" to { log(0) }, "ai_text" to { log(0) },
                        "search" to { log(1) }, "barcode" to { log(1) }, "restaurants" to { log(6) }, "recipes" to { go("recipes") },
                        "mealplan" to { go("mealplan") }, "plan" to { go("settings") }, "diet" to { go("settings") }, "ramadan" to { go("settings") },
                        "workouts" to { go("workouts") }, "progress" to { go("progress") }, "measurements" to { go("measurements") },
                        "history" to { go("history") }, "reports" to { go("history") }, "water" to { go("water") }, "supplements" to { go("supplements") },
                        "fasting" to { go("fasting") }, "reminders" to { go("settings") }, "health" to { go("health") }, "friends" to { go("friends") },
                        "mycoach" to { go("settings") }, "aicoach" to { go("coach") }, "coachdash" to { go("coachdash") }, "account" to { go("settings") }, "services" to { go("services") }, "community" to { go("community") }, "occasions" to { go("today") }, "social" to { go("services") },
                    )
    val appCtx = androidx.compose.ui.platform.LocalContext.current.applicationContext
    LaunchedEffect(Unit) {
        vm.refreshQuota(); vm.ping(lang.arabic)
        runCatching { com.nourgad.sahtein.data.AccountClient(appCtx).autoBackupIfDue() }
    }

    LaunchedEffect(openRequest, slots) {
        val req = openRequest ?: return@LaunchedEffect
        if (slots.isEmpty()) return@LaunchedEffect
        when {
            req == "ai" -> currentSlot(slots)?.let { nav.navigate("log/${it.id}/${vm.today()}/0") }
            req == "log" -> currentSlot(slots)?.let { nav.navigate("log/${it.id}/${vm.today()}/${defaultTab()}") }
            req.startsWith("log:") -> nav.navigate("log/${req.removePrefix("log:")}/${vm.today()}/${defaultTab()}")
            req == "summary" -> nav.navigate("summary/${vm.today()}")
            req == "water" -> nav.navigate("water")
            req == "supplements" -> nav.navigate("supplements")
            req == "measure" -> nav.navigate("measurements")
            req == "fasting" -> nav.navigate("fasting")
            req == "friends" -> nav.navigate("friends")
            req == "health" -> nav.navigate("health")
            // Deep links from Qetaatak (sahtein://...).
            req == "calories" -> currentSlot(slots)?.let { nav.navigate("log/${it.id}/${vm.today()}/${defaultTab()}") }
            req == "workout" -> nav.navigate("workouts") { launchSingleTop = true }
            req == "plan" -> nav.navigate("plan/${com.nourgad.sahtein.domain.WorkoutPlans.recommended(profile.female, place).id}")
        }
        onOpenHandled()
    }

    CompositionLocalProvider(LocalLang provides lang) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(titleFor(topRoute, lang), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    navigationIcon = {
                        if (topRoute !in tabs) IconButton(onClick = { nav.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, lang.t(S.back))
                        }
                    },
                    actions = {
                        if (topRoute == "today") {
                            val dark = bentoDark()
                            IconButton(onClick = { vm.setTheme(if (dark) "light" else "dark") }) {
                                Icon(if (dark) Icons.Default.LightMode else Icons.Default.DarkMode, lang.pick(if (dark) "Switch to Light" else "Switch to Dark", if (dark) "الوضع الفاتح" else "الوضع الداكن"))
                            }
                        }
                        if (topRoute != "settings") IconButton(onClick = { nav.navigate("settings") }) {
                            Icon(Icons.Default.Settings, lang.t(S.settings))
                        }
                    },
                )
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    navItem(nav, topRoute, "today", Icons.Default.Home, lang.t(S.today))
                    navItem(nav, topRoute, "services", Icons.Default.Apps, lang.pick("Services", "الخدمات"))
                    NavigationBarItem(
                        selected = topRoute == "log",
                        onClick = { currentSlot(slots)?.let { nav.navigate("log/${it.id}/${vm.today()}/${defaultTab()}") { launchSingleTop = true } } },
                        icon = {
                            // Big glowing AI button in the middle of the bar.
                            androidx.compose.foundation.layout.Box(
                                Modifier.size(52.dp).background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape),
                                contentAlignment = androidx.compose.ui.Alignment.Center,
                            ) { Icon(Icons.Default.AutoAwesome, lang.t(S.log), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(28.dp)) }
                        },
                        label = null,
                        colors = bentoNavColors(),
                    )
                    navItem(nav, topRoute, "workouts", Icons.Default.FitnessCenter, lang.t(S.workouts))
                    navItem(nav, topRoute, "progress", Icons.AutoMirrored.Filled.ShowChart, lang.t(S.progress))
                }
            },
        ) { padding ->
            NavHost(nav, startDestination = "today",
                enterTransition = { fadeIn(tween(180)) }, exitTransition = { fadeOut(tween(120)) },
                popEnterTransition = { fadeIn(tween(180)) }, popExitTransition = { fadeOut(tween(120)) }) {
                composable("today") {
                    TodayScreen(vm, profile, padding, onFeature = { id -> featureActions[id]?.invoke() },
                        onLog = { nav.navigate("log/$it/${vm.today()}/${defaultTab()}") },
                        onQuick = { tab -> currentSlot(slots)?.let { nav.navigate("log/${it.id}/${vm.today()}/$tab") } },
                        onSummary = { nav.navigate("summary/${vm.today()}") },
                        onOpen = { destination ->
                            nav.navigate(destination) {
                                if (destination in tabs) { popUpTo("today") { saveState = true }; restoreState = true }
                                launchSingleTop = true
                            }
                        })
                }
                composable("log/{slot}/{day}/{tab}") { e ->
                    val a = e.arguments
                    LogScreen(vm, profile, a?.getString("slot")?.toLongOrNull() ?: 0, a?.getString("day")?.toLongOrNull() ?: vm.today(),
                        padding, startTab = a?.getString("tab")?.toIntOrNull() ?: 1)
                }
                composable("summary/{day}") { e ->
                    SummaryScreen(vm, profile, e.arguments?.getString("day")?.toLongOrNull() ?: vm.today(), padding)
                }
                composable("history") {
                    HistoryScreen(vm, profile, padding, onDay = { nav.navigate("day/$it") }, onWeek = { nav.navigate("week/$it") })
                }
                composable("day/{day}") { e ->
                    val day = e.arguments?.getString("day")?.toLongOrNull() ?: vm.today()
                    DayScreen(vm, profile, day, padding, onLog = { slot -> nav.navigate("log/$slot/$day/${defaultTab()}") })
                }
                composable("week/{start}") { e ->
                    WeekScreen(vm, profile, e.arguments?.getString("start")?.toLongOrNull() ?: vm.today(), padding)
                }
                composable("workouts") {
                    val allSets by vm.sets.collectAsStateWithLifecycle()
                    val trained = androidx.compose.runtime.remember(allSets) {
                        val from = vm.today() - 6
                        allSets.filter { it.epochDay >= from }.mapNotNull { com.nourgad.sahtein.domain.ExerciseDb.byId[it.exerciseId]?.muscle }.toSet()
                    }
                    WorkoutsScreen(profile, padding, place, { place = it }, trained = trained,
                        onMuscle = { nav.navigate("muscle/${it.name}/${place.name}") },
                        onPlan = { nav.navigate("plan/$it") },
                        hasActive = vm.activeSets.isNotEmpty(),
                        onResume = { nav.navigate("active") }, onCustom = { nav.navigate("customWorkout") },
                        custom = vm.customExercises, onExercise = { nav.navigate("exercise/$it") })
                }
                composable("muscle/{m}/{p}") { e ->
                    val m = Muscle.valueOf(e.arguments?.getString("m") ?: Muscle.CHEST.name)
                    val p = Place.valueOf(e.arguments?.getString("p") ?: Place.GYM.name)
                    MuscleScreen(m, p, padding, onExercise = { nav.navigate("exercise/$it") })
                }
                composable("exercise/{id}") { e ->
                    ExerciseScreen(e.arguments?.getString("id") ?: "", padding, onLogThis = { ex ->
                        vm.startWorkout(lang.t(ex.name), listOf(ex.id)) { ex.sets }
                        nav.navigate("active")
                    }, custom = vm.customExercises)
                }
                composable("plan/{id}") { e ->
                    PlanScreen(e.arguments?.getString("id") ?: "", padding,
                        onStart = { title, ids ->
                            vm.startWorkout(title, ids) { id -> com.nourgad.sahtein.domain.ExerciseDb.byId[id]?.sets ?: 3 }
                            nav.navigate("active")
                        },
                        onExercise = { nav.navigate("exercise/$it") })
                }
                composable("active") {
                    ActiveWorkoutScreen(vm, padding, onDone = { if (!nav.popBackStack("workouts", inclusive = false)) nav.popBackStack() })
                }
                composable("progress") { ProgressScreen(vm, profile, padding, onOpen = { nav.navigate(it) }) }
                composable("settings") { SettingsScreen(vm, profile, padding, onOpen = { nav.navigate(it) }) }
                composable("studio") { StudioScreen(vm, padding, onOpen = { nav.navigate(it) }) }
                composable("coach") { CoachScreen(vm, padding) }
                composable("health") { HealthScreen(padding) }
                composable("customWorkout") { CustomWorkoutScreen(vm, padding, onStart = { nav.navigate("active") }) }
                composable("pro") { ProScreen(vm, padding) }
                composable("water") { WaterScreen(vm, profile, padding) }
                composable("supplements") { SupplementsScreen(vm, padding) }
                composable("measurements") { MeasurementsScreen(vm, padding) }
                composable("fasting") { FastingScreen(vm, padding) }
                composable("friends") { FriendsScreen(vm, padding) }
                composable("admin") { AdminScreen(vm, padding, onUser = { nav.navigate("admin/$it") }, onRemoteConfig = { nav.navigate("remoteconfig") }, onCommunity = { nav.navigate("communityadmin") }) }
                composable("admin/{code}") { e -> AdminUserScreen(vm, e.arguments?.getString("code") ?: "", padding) }
                composable("mealplan") {
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    val planPrefs = androidx.compose.runtime.remember { ctx.getSharedPreferences("sahtein_plan", android.content.Context.MODE_PRIVATE) }
                    MealPlanScreen(dayTargetNow(vm, profile), com.nourgad.sahtein.domain.DietStyle.from(profile.dietStyle),
                        initialBudget = planPrefs.getInt("budget", 0).takeIf { it > 0 },
                        onBudget = { b -> planPrefs.edit().putInt("budget", b ?: 0).apply() }, onShare = { text ->
                        ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(android.content.Intent.EXTRA_TEXT, text), null))
                    }, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp))
                }
                composable("services") {
                    val remote by rememberRemoteConfig(vm.configApi)
                    ServicesScreen(featureActions, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp)) {
                        AdvertiseCard(remote)
                        SocialLinksCard(remote)
                    }
                }
                composable("community") {
                    CommunityScreen(vm.communityApi, vm.avatarFemale(), vm.avatarState().stage, vm.avatarState().stage,
                        com.nourgad.sahtein.data.Prefs.nickname(androidx.compose.ui.platform.LocalContext.current), vm.communityRulesAccepted,
                        onAcceptRules = { vm.communityRulesAccepted = true },
                        suggestedEmail = com.nourgad.sahtein.data.AccountClient(androidx.compose.ui.platform.LocalContext.current).cached()?.email.orEmpty(),
                        myPhoto = androidx.compose.runtime.remember { vm.avatarPhoto()?.let { com.nourgad.sahtein.shared.decodeBase64Image(it) } },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp))
                }
                composable("communityadmin") {
                    CommunityAdminScreen(vm.communityApi, androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp))
                }
                composable("remoteconfig") {
                    RemoteConfigEditor(vm.configApi, java.time.LocalDate.now().toString(), androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp))
                }
                composable("guide") { GuideScreen(androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp)) }
                composable("coachdash") { CoachDashboardScreen(vm.coachApi, androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp)) }
                composable("recipes") { RecipesScreen(vm, padding, onEdit = { nav.navigate("recipe/$it") }) }
                composable("recipe/{id}") { e ->
                    RecipeEditor(vm, e.arguments?.getString("id")?.toLongOrNull() ?: 0L, padding, onDone = { nav.popBackStack() })
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.navItem(
    nav: NavHostController, current: String, route: String, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String,
) {
    NavigationBarItem(
        selected = current == route,
        onClick = {
            nav.navigate(route) {
                popUpTo("today") { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        },
        icon = { Icon(icon, null) },
        label = { Text(label, maxLines = 1) },
        colors = bentoNavColors(),
    )
}

@Composable
private fun bentoNavColors() = NavigationBarItemDefaults.colors(
    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedTextColor = MaterialTheme.colorScheme.primary,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

private fun titleFor(route: String, lang: LangCtx): String = when (route) {
    "studio" -> lang.pick("Sahtein Studio", "استوديو صحتين")
    "coach" -> lang.pick("AI wellness coach", "مدرب صحتين الذكي")
    "health" -> lang.pick("Health Connect", "ربط الصحة")
    "customWorkout" -> lang.pick("My workout", "تماريني")
    "pro" -> "Sahtein Pro"
    "today" -> lang.t(S.appName)
    "water" -> lang.t(S.water)
    "supplements" -> lang.t(S.supplements)
    "measurements" -> lang.t(S.measurements)
    "fasting" -> lang.t(S.fasting)
    "friends" -> lang.t(S.friendsTitle)
    "admin" -> lang.t(S.adminPanel)
    "recipes", "recipe" -> lang.t(S.recipes)
    "mealplan" -> lang.pick("Meal plan", "خطة الأسبوع")
    "guide" -> lang.pick("Sahtein guide", "دليل صحتين")
    "services" -> lang.pick("Services", "الخدمات")
    "remoteconfig" -> lang.pick("Seasons & social", "المناسبات والسوشيال")
    "community" -> lang.pick("Community", "المجتمع")
    "communityadmin" -> lang.pick("Community review", "مراجعة المجتمع")
    "coachdash" -> lang.pick("Coach dashboard", "لوحة الكوتش")
    "history", "day" -> lang.t(S.history)
    "week" -> lang.t(S.weeklyReport)
    "log" -> lang.t(S.log)
    "summary" -> lang.t(S.dailySummary)
    "workouts", "muscle", "exercise", "plan", "active" -> lang.t(S.workouts)
    "progress" -> lang.t(S.progress)
    "settings" -> lang.t(S.settings)
    else -> lang.t(S.appName)
}

/** Today's calorie target (plan target; workouts added back are handled on the Today screen). */
private fun dayTargetNow(vm: AppVM, profile: com.nourgad.sahtein.data.Profile): Int = profile.plan().targetKcal
