package com.nourgad.sahtein.ui

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nourgad.sahtein.data.AiClient
import com.nourgad.sahtein.data.AiItem
import com.nourgad.sahtein.data.AiQuota
import com.nourgad.sahtein.data.AppSettings
import com.nourgad.sahtein.data.Extra
import com.nourgad.sahtein.data.Measurement
import com.nourgad.sahtein.data.Prefs
import com.nourgad.sahtein.data.Recipe
import com.nourgad.sahtein.data.RecipeItem
import com.nourgad.sahtein.data.Supplement
import com.nourgad.sahtein.data.SupplementLog
import com.nourgad.sahtein.data.WaterLog
import com.nourgad.sahtein.data.FoodLog
import com.nourgad.sahtein.data.MealSlot
import com.nourgad.sahtein.data.Profile
import com.nourgad.sahtein.data.Repo
import com.nourgad.sahtein.data.SetDraft
import com.nourgad.sahtein.data.SetLog
import com.nourgad.sahtein.data.WeightEntry
import com.nourgad.sahtein.data.WorkoutSession
import com.nourgad.sahtein.data.todayEpoch
import com.nourgad.sahtein.domain.Food
import com.nourgad.sahtein.notify.Alarms
import com.nourgad.sahtein.widget.TodayWidget
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileState(val loaded: Boolean, val profile: Profile?)

/** One row of the active workout. */
class ActiveSet(val exerciseId: String, reps: String, kg: String, done: Boolean = false) {
    val reps = mutableStateOf(reps)
    val kg = mutableStateOf(kg)
    val done = mutableStateOf(done)
}

class AppVM(app: Application) : AndroidViewModel(app) {
    val repo = Repo(app)
    private val dao = repo.dao

    val profile: StateFlow<ProfileState> = repo.profile.map { ProfileState(true, it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProfileState(false, null))
    val slots: StateFlow<List<MealSlot>> = repo.slots.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val allLogs: StateFlow<List<FoodLog>> = dao.logsBetween(0, Long.MAX_VALUE).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recent: StateFlow<List<FoodLog>> = dao.recentLogs().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val weights: StateFlow<List<WeightEntry>> = dao.weights().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sessions: StateFlow<List<WorkoutSession>> = dao.sessions().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sets: StateFlow<List<SetLog>> = dao.allSets().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val themeMode = mutableStateOf(app.getSharedPreferences("sahtein", 0).getString("theme_mode", "system") ?: "system")
    fun setTheme(mode: String) { if (mode in setOf("system", "light", "dark")) { themeMode.value = mode; getApplication<Application>().getSharedPreferences("sahtein", 0).edit().putString("theme_mode", mode).apply() } }
    val ai = AiClient(app)
    val language = mutableStateOf(com.nourgad.sahtein.data.Prefs.language(app))

    fun isArabic(): Boolean = when (language.value) {
        "ar" -> true
        "en" -> false
        else -> com.nourgad.sahtein.domain.LangCtx.deviceIsArabic()
    }

    fun setLanguage(code: String) {
        language.value = code
        com.nourgad.sahtein.data.Prefs.setLanguage(getApplication(), code)
        viewModelScope.launch { TodayWidget.refresh(getApplication()) }
    }
    val aiQuota = mutableStateOf<AiQuota?>(null)

    // ---------- v0.3: extras ----------
    val settings = mutableStateOf(Prefs.settings(app))
    val water: StateFlow<List<WaterLog>> = dao.water().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val supplements: StateFlow<List<Supplement>> = dao.supplements().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val supplementLogs: StateFlow<List<SupplementLog>> = dao.supplementLogs().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val measurements: StateFlow<List<Measurement>> = dao.measurements().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recipes: StateFlow<List<Recipe>> = dao.recipes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recipeItems: StateFlow<List<RecipeItem>> = dao.recipeItems().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Change settings, save them and re-plan every reminder. */
    fun updateSettings(change: (AppSettings) -> AppSettings) {
        val new = change(settings.value)
        settings.value = new
        Prefs.saveSettings(getApplication(), new)
        viewModelScope.launch { Alarms.scheduleAll(getApplication()) }
    }

    fun setRamadan(on: Boolean, names: Triple<String, String, String>) {
        updateSettings { it.copy(ramadanOn = on) }
        viewModelScope.launch { repo.setRamadan(on, settings.value, names) }
    }

    fun turnOn(extra: Extra) = when (extra) {
        Extra.WATER -> updateSettings { it.copy(waterOn = true) }
        Extra.TIPS -> updateSettings { it.copy(tipsOn = true) }
        Extra.CHALLENGES -> updateSettings { it.copy(challengesOn = true) }
        Extra.SUPPLEMENTS -> updateSettings { it.copy(supplementsOn = true) }
        Extra.MEASUREMENTS -> updateSettings { it.copy(measurementsOn = true) }
        Extra.RAMADAN -> Unit // needs the iftar time: handled in Settings
        Extra.FASTING -> updateSettings { it.copy(fastingOn = true) }
        Extra.MOTIVATION -> updateSettings { it.copy(motivationOn = true) }
    }

    // ---------- v0.4: fasting ----------
    val fastStartedAt = mutableStateOf(Prefs.fastStartedAt(app))
    val fastHistory = mutableStateOf(Prefs.fastHistory(app))

    fun startFast(at: Long = System.currentTimeMillis()) {
        Prefs.setFastStartedAt(getApplication(), at)
        fastStartedAt.value = at
        Alarms.scheduleFasting(getApplication())
    }

    fun endFast() {
        val start = fastStartedAt.value
        if (start > 0) {
            val hours = (System.currentTimeMillis() - start) / 3_600_000.0
            if (hours >= 1) Prefs.addFast(getApplication(), System.currentTimeMillis(), hours)
        }
        Prefs.setFastStartedAt(getApplication(), 0)
        fastStartedAt.value = 0
        fastHistory.value = Prefs.fastHistory(getApplication())
        Alarms.scheduleFasting(getApplication())
    }

    // ---------- v0.4: friends' challenge ----------
    val friends = com.nourgad.sahtein.data.FriendsClient(app)
    val nickname = mutableStateOf(Prefs.nickname(app))
    val groupCodes = mutableStateOf(Prefs.groups(app))
    val groupData = mutableStateOf<Map<String, com.nourgad.sahtein.data.FriendGroup>>(emptyMap())
    val friendsBusy = mutableStateOf(false)
    val friendsError = mutableStateOf<String?>(null)

    fun setNickname(name: String) {
        Prefs.setNickname(getApplication(), name)
        nickname.value = Prefs.nickname(getApplication())
    }

    private fun weekKey() = com.nourgad.sahtein.data.Weekly.weekStart(java.time.LocalDate.now()).toString()

    private fun myPoints(): Pair<Int, Int> {
        val p = profile.value.profile ?: return 0 to 0
        val pts = ChallengeCalc.weekPoints(allLogs.value, slots.value, p, sessions.value, water.value, settings.value)
        val st = com.nourgad.sahtein.data.Stats.allDays(allLogs.value, slots.value, p.plan(), p, sessions.value)
        val streak = com.nourgad.sahtein.data.Stats.streak(st.filter { it.slotsLogged > 0 }.map { it.day }.toSet(), today())
        return pts to streak
    }

    /** Push my points, then reload every group. */
    fun refreshGroups() = viewModelScope.launch {
        val codes = groupCodes.value
        if (codes.isEmpty()) return@launch
        friendsBusy.value = true
        val (pts, streak) = myPoints()
        friends.pushScore(codes, weekKey(), pts, streak, nickname.value)
        syncNow()
        val out = mutableMapOf<String, com.nourgad.sahtein.data.FriendGroup>()
        var offline = false
        for (c in codes) {
            when (val r = friends.group(c, weekKey())) {
                is com.nourgad.sahtein.data.FriendsResult.Ok -> out[c] = r.value
                com.nourgad.sahtein.data.FriendsResult.NotFound -> removeCode(c)
                else -> offline = true
            }
        }
        groupData.value = out
        friendsError.value = if (offline) "offline" else null
        friendsBusy.value = false
    }

    private fun removeCode(code: String) {
        groupCodes.value = groupCodes.value - code
        Prefs.setGroups(getApplication(), groupCodes.value)
    }

    fun createGroup(title: String) = groupAction { friends.create(nickname.value, title) }
    fun joinGroup(code: String) = groupAction { friends.join(code.trim().uppercase(), nickname.value) }

    fun leaveGroup(code: String) = viewModelScope.launch {
        friends.leave(code)
        removeCode(code)
        groupData.value = groupData.value - code
    }

    private fun groupAction(call: suspend () -> com.nourgad.sahtein.data.FriendsResult<com.nourgad.sahtein.data.FriendGroup>) =
        viewModelScope.launch {
            friendsBusy.value = true
            friendsError.value = null
            when (val r = call()) {
                is com.nourgad.sahtein.data.FriendsResult.Ok -> {
                    if (groupCodes.value.size < 5) {
                        groupCodes.value = (groupCodes.value + r.value.code).distinct()
                        Prefs.setGroups(getApplication(), groupCodes.value)
                    }
                    friendsBusy.value = false
                    refreshGroups()
                    return@launch
                }
                com.nourgad.sahtein.data.FriendsResult.NotFound -> friendsError.value = "not_found"
                com.nourgad.sahtein.data.FriendsResult.Full -> friendsError.value = "full"
                com.nourgad.sahtein.data.FriendsResult.Offline -> friendsError.value = "offline"
            }
            friendsBusy.value = false
        }

    // ---------- v0.4: rating ----------
    val rateTick = mutableStateOf(0)

    /** Show the "rate us" card after a week of use, unless already rated or hidden recently. */
    fun showRateCard(daysLogged: Int): Boolean {
        @Suppress("UNUSED_VARIABLE") val t = rateTick.value
        val app = getApplication<Application>()
        return daysLogged >= 5 && !Prefs.rated(app) && Prefs.rateHiddenUntil(app) <= today()
    }

    fun rateLater() {
        Prefs.hideRate(getApplication(), today() + 14)
        rateTick.value++
    }

    fun markRated() {
        Prefs.setRated(getApplication())
        rateTick.value++
    }

    /** Hide a "try this" suggestion for a week. */
    fun snoozeSuggestion(extra: Extra) {
        Prefs.hideSuggestion(getApplication(), extra, todayEpoch() + 7)
        suggestionTick.value++
    }
    val suggestionTick = mutableStateOf(0)
    fun suggestionHidden(extra: Extra): Boolean = Prefs.suggestionHiddenUntil(getApplication(), extra) > todayEpoch()

    fun addWater(ml: Int) = viewModelScope.launch { repo.addWater(ml); TodayWidget.refresh(getApplication()) }
    fun deleteWater(w: WaterLog) = viewModelScope.launch { repo.deleteWater(w) }

    fun saveSupplement(s: Supplement) = viewModelScope.launch { repo.saveSupplement(s) }
    fun deleteSupplement(s: Supplement) = viewModelScope.launch { repo.deleteSupplement(s) }
    fun toggleSupplement(id: Long, taken: Boolean) = viewModelScope.launch {
        if (taken) repo.takeSupplement(id) else repo.untakeSupplement(id)
    }

    fun saveMeasurement(m: Measurement) = viewModelScope.launch { repo.saveMeasurement(m) }
    fun deleteMeasurement(m: Measurement) = viewModelScope.launch { repo.deleteMeasurement(m) }

    fun saveRecipe(r: Recipe, items: List<RecipeItem>, onSaved: (Long) -> Unit = {}) =
        viewModelScope.launch { onSaved(repo.saveRecipe(r, items)) }
    fun deleteRecipe(id: Long) = viewModelScope.launch { repo.deleteRecipe(id) }

    /** Logs [servings] of a saved recipe into a meal. */
    fun logRecipe(day: Long, slotId: Long, recipe: Recipe, items: List<RecipeItem>, servings: Double) = viewModelScope.launch {
        val k = servings / recipe.servings.coerceAtLeast(1)
        repo.addLogs(listOf(FoodLog(
            epochDay = day, slotId = slotId, foodId = "recipe:${recipe.id}", name = "${recipe.name}|${recipe.name}",
            qty = servings, unit = "serving", grams = items.sumOf { it.grams } * k,
            kcal = items.sumOf { it.kcal } * k, protein = items.sumOf { it.protein } * k,
            carbs = items.sumOf { it.carbs } * k, fat = items.sumOf { it.fat } * k, method = "recipe",
        )))
        Alarms.cancelFollowUp(getApplication(), slotId)
    }

    fun logIdea(day: Long, slotId: Long, idea: com.nourgad.sahtein.domain.MealIdea) = viewModelScope.launch {
        repo.addLogs(idea.items.mapNotNull { i ->
            com.nourgad.sahtein.domain.FoodDb.byId[i.foodId]?.let { repo.foodLog(day, slotId, it, i.qty, i.unit, "idea") }
        })
        Alarms.cancelFollowUp(getApplication(), slotId)
    }

    // ---------- automatic backup to a folder ----------
    val backupFolder = mutableStateOf(com.nourgad.sahtein.data.AutoBackup.folderName(app))
    val lastBackup = mutableStateOf(com.nourgad.sahtein.data.AutoBackup.lastAt(app))

    fun setBackupFolder(uri: android.net.Uri?) = viewModelScope.launch {
        val saved = runCatching { com.nourgad.sahtein.data.AutoBackup.setFolder(getApplication(), uri) }.isSuccess
        backupFolder.value = com.nourgad.sahtein.data.AutoBackup.folderName(getApplication())
        if (saved && uri != null) backupNow {}
        lastBackup.value = com.nourgad.sahtein.data.AutoBackup.lastAt(getApplication())
    }

    fun backupNow(done: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = com.nourgad.sahtein.data.AutoBackup.runIfDue(getApplication(), force = true)
        lastBackup.value = com.nourgad.sahtein.data.AutoBackup.lastAt(getApplication())
        done(ok)
    }

    /** Restore from the backup inside a folder (new install / new phone). */
    fun restoreFromFolder(tree: android.net.Uri, done: (Boolean) -> Unit) {
        val file = runCatching { com.nourgad.sahtein.data.AutoBackup.existing(getApplication(), tree) }.getOrNull()
        if (file == null) { done(false); return }
        importBackup(file) { ok ->
            if (ok) setBackupFolder(tree)
            done(ok)
        }
    }

    fun exportBackup(uri: android.net.Uri, done: (Boolean) -> Unit) = viewModelScope.launch {
        done(runCatching { com.nourgad.sahtein.data.Backup.export(getApplication(), uri) }.isSuccess)
    }

    fun importBackup(uri: android.net.Uri, done: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = runCatching { com.nourgad.sahtein.data.Backup.import(getApplication(), uri) }.getOrDefault(false)
        if (ok) {
            settings.value = Prefs.settings(getApplication())
            language.value = Prefs.language(getApplication())
        }
        done(ok)
    }

    init {
        // Keep the home-screen widget in sync with what's logged.
        viewModelScope.launch { allLogs.collect { TodayWidget.refresh(getApplication()) } }
        // Opt-in sharing: send a summary a little after things change (and once at start).
        viewModelScope.launch {
            kotlinx.coroutines.delay(4_000)
            if (com.nourgad.sahtein.data.AutoBackup.runIfDue(getApplication())) {
                lastBackup.value = com.nourgad.sahtein.data.AutoBackup.lastAt(getApplication())
            }
            refreshMe()
            allLogs.collect { scheduleSync() }
        }
    }

    // ---------- v0.5: sharing, group feed, coach messages, admin ----------
    val social = com.nourgad.sahtein.data.SocialClient(app)
    /** Same install id as SocialClient (prefs "sahtein"/install_id). */
    private fun installIdNow(): String {
        val prefs = getApplication<Application>().getSharedPreferences("sahtein", android.content.Context.MODE_PRIVATE)
        return prefs.getString("install_id", null) ?: java.util.UUID.randomUUID().toString().also { prefs.edit().putString("install_id", it).apply() }
    }
    val coachApi = com.nourgad.sahtein.shared.CoachApi { installIdNow() }
    val cheersApi = com.nourgad.sahtein.ui.CheersApi { installIdNow() }
    val communityApi = com.nourgad.sahtein.shared.CommunityApi { installIdNow() }
    private val avatarPrefs get() = getApplication<Application>().getSharedPreferences("sahtein_avatar", android.content.Context.MODE_PRIVATE)
    /** Character look: girl or boy (defaults to the profile's sex). */
    fun avatarFemale(): Boolean = if (avatarPrefs.contains("female")) avatarPrefs.getBoolean("female", false) else profile.value.profile?.female == true
    fun setAvatarFemale(f: Boolean) = avatarPrefs.edit().putBoolean("female", f).apply()
    /** The user's face on their character (base64 JPEG), kept on the phone and uploaded for the community. */
    fun avatarPhoto(): String? = avatarPrefs.getString("photo", null)
    fun setAvatarPhoto(b64: String?) {
        avatarPrefs.edit().apply { if (b64 == null) remove("photo") else putString("photo", b64) }.apply()
        viewModelScope.launch { runCatching { if (b64 == null) communityApi.removePhoto() else communityApi.uploadPhoto(b64) } }
    }
    var communityRulesAccepted: Boolean
        get() = avatarPrefs.getBoolean("rules", false)
        set(v) { avatarPrefs.edit().putBoolean("rules", v).apply() }
    /** Character level from the last 14 days: days on target, days logged, workouts. */
    fun avatarState(): com.nourgad.sahtein.domain.AvatarState {
        val p = profile.value.profile ?: return com.nourgad.sahtein.domain.Avatar.compute(0, 0, 0)
        val plan = p.plan(); val t = today(); val days = (t - 13)..t
        var on = 0; var logged = 0
        val byDay = allLogs.value.filter { it.epochDay in days }.groupBy { it.epochDay }
        for ((_, logs) in byDay) {
            logged++
            if (logs.sumOf { it.kcal } in plan.targetKcal * 0.9..plan.targetKcal * 1.1) on++
        }
        return com.nourgad.sahtein.domain.Avatar.compute(on, logged, sessions.value.count { it.epochDay in days })
    }
    private val customPrefs get() = getApplication<Application>().getSharedPreferences("sahtein_custom", android.content.Context.MODE_PRIVATE)
    /** The user's own exercises (with machine photos); applied at start so they show up everywhere. */
    val customExercises = com.nourgad.sahtein.domain.CustomExerciseStore(
        get = { customPrefs.getString(it, null) },
        put = { k, v -> customPrefs.edit().apply { if (v == null) remove(k) else putString(k, v) }.apply() },
    ).also { it.apply() }
    private val remotePrefs get() = getApplication<Application>().getSharedPreferences("sahtein_remote", android.content.Context.MODE_PRIVATE)
    val configApi = com.nourgad.sahtein.shared.ConfigApi({ installIdNow() },
        load = { remotePrefs.getString("json", null) }, save = { remotePrefs.edit().putString("json", it).apply() })
    var seasonDismissed: String?
        get() = remotePrefs.getString("dismissed", null)
        set(v) { remotePrefs.edit().putString("dismissed", v).apply() }
    fun setCoachLinked(on: Boolean) {
        val ctx = getApplication<Application>()
        val was = Prefs.coachLinked(ctx); Prefs.setCoachLinked(ctx, on)
        if (on && !was) viewModelScope.launch { runCatching { syncNow() } }
    }
    val shareAdmin = mutableStateOf(Prefs.shareAdmin(app))
    val shareMeals = mutableStateOf(Prefs.shareMeals(app))
    val me = mutableStateOf<com.nourgad.sahtein.data.MeInfo?>(null)
    val seenAnnouncement = mutableStateOf(Prefs.seenAnnouncement(app))
    private var syncJob: kotlinx.coroutines.Job? = null

    private var pinged = false
    fun ping(arabic: Boolean) {
        if (pinged) return
        pinged = true
        viewModelScope.launch { social.ping(com.nourgad.sahtein.BuildConfig.VERSION_NAME, arabic) }
        viewModelScope.launch { runCatching { com.nourgad.sahtein.data.Attest.refreshIfNeeded(getApplication()) } }
    }

    fun refreshMe() = viewModelScope.launch {
        social.me()?.let { info ->
            me.value = info
            aiQuota.value = aiQuota.value?.copy(limit = info.aiLimit)
        }
    }

    fun setSharing(admin: Boolean, meals: Boolean) {
        Prefs.setSharing(getApplication(), admin, meals)
        shareAdmin.value = admin
        shareMeals.value = meals
        viewModelScope.launch {
            if (!admin && !meals) social.deleteShared()
            syncNow()
        }
    }

    private fun scheduleSync() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            kotlinx.coroutines.delay(15_000)
            syncNow()
        }
    }

    /** Sends the last 7 days. Food and weight only when the user turned sharing on. */
    suspend fun syncNow() {
        val p = profile.value.profile ?: return
        val coached = Prefs.coachLinked(getApplication<Application>())
        val sharing = shareAdmin.value || shareMeals.value || coached
        if (!sharing && groupCodes.value.isEmpty() && me.value?.admin != true) return
        val plan = p.plan()
        val today = today()
        val slotById = slots.value.associateBy { it.id }
        val days = org.json.JSONArray()
        for (d in (today - 6)..today) {
            val logs = allLogs.value.filter { it.epochDay == d }
            val kcal = logs.sumOf { it.kcal }
            val daySessions = sessions.value.filter { it.epochDay == d }
            val o = org.json.JSONObject()
                .put("d", java.time.LocalDate.ofEpochDay(d).toString())
                .put("kcal", kcal.toInt()).put("target", plan.targetKcal)
                .put("protein", logs.sumOf { it.protein }.toInt()).put("proteinTarget", plan.proteinG)
                .put("water", water.value.filter { it.epochDay == d }.sumOf { it.ml })
                .put("onTarget", logs.isNotEmpty() && kcal in plan.targetKcal * 0.9..plan.targetKcal * 1.1)
                .put("workouts", org.json.JSONArray(daySessions.map { ss ->
                    org.json.JSONObject().put("n", ss.title).put("sets", sets.value.count { it.sessionId == ss.id })
                }))
            if (sharing) {
                o.put("meals", org.json.JSONArray(logs.groupBy { it.slotId }.map { (sid, items) ->
                    org.json.JSONObject().put("slot", slotById[sid]?.name ?: "")
                        .put("kcal", items.sumOf { it.kcal }.toInt())
                        .put("items", org.json.JSONArray(items.map { org.json.JSONObject().put("n", it.name).put("k", it.kcal.toInt()) }))
                }))
            }
            if (shareAdmin.value || coached) weights.value.firstOrNull { it.epochDay == d }?.let { o.put("weight", it.kg) }
            days.put(o)
        }
        val xp = ChallengeCalc.totalXp(allLogs.value, slots.value, p, sessions.value, water.value, settings.value)
        val st = com.nourgad.sahtein.data.Stats.allDays(allLogs.value, slots.value, plan, p, sessions.value)
        val body = org.json.JSONObject()
            .put("name", nickname.value.ifBlank { "🙂" })
            .put("level", com.nourgad.sahtein.data.Stats.level(xp)).put("xp", xp)
            .put("streak", com.nourgad.sahtein.data.Stats.streak(st.filter { it.slotsLogged > 0 }.map { it.day }.toSet(), today))
            .put("shareAdmin", shareAdmin.value).put("shareMeals", shareMeals.value)
            .put("days", days)
        social.sync(body)
    }

    fun dismissAnnouncement(id: String) {
        Prefs.setSeenAnnouncement(getApplication(), id)
        seenAnnouncement.value = id
    }

    fun readMessages() = viewModelScope.launch {
        val ids = me.value?.messages?.map { it.id }.orEmpty()
        if (ids.isEmpty()) return@launch
        social.markRead(ids)
        me.value = me.value?.copy(messages = emptyList())
    }

    // Group feed
    val feeds = mutableStateOf<Map<String, List<com.nourgad.sahtein.data.FeedMeal>>>(emptyMap())
    fun loadFeed(code: String) = viewModelScope.launch {
        syncNow()
        social.feed(code)?.let { feeds.value = feeds.value + (code to it) }
    }

    // Admin
    val adminStats = mutableStateOf<com.nourgad.sahtein.data.AdminStats?>(null)
    val adminUsers = mutableStateOf<List<com.nourgad.sahtein.data.AdminUser>>(emptyList())
    val adminUser = mutableStateOf<com.nourgad.sahtein.data.AdminUserDetail?>(null)
    val adminBusy = mutableStateOf(false)

    fun claimAdmin(code: String, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = social.claimAdmin(code.trim())
        if (ok) { refreshMe().join(); syncNow() }
        onResult(ok)
    }

    fun loadAdmin(q: String = "") = viewModelScope.launch {
        adminBusy.value = true
        social.stats()?.let { adminStats.value = it }
        social.users(q)?.let { adminUsers.value = it }
        adminBusy.value = false
    }

    private var adminSearchJob: kotlinx.coroutines.Job? = null
    fun searchUsers(q: String) {
        adminSearchJob?.cancel()
        adminSearchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(250)
            social.users(q.take(100))?.let { adminUsers.value = it }
        }
    }

    fun loadAdminUser(code: String) = viewModelScope.launch {
        adminUser.value = null
        adminUser.value = social.user(code)
    }

    fun updateAdminUser(code: String, aiBonus: Int? = null, admin: Boolean? = null, message: String? = null, coachDays: Int? = null, onDone: (Boolean) -> Unit = {}) =
        viewModelScope.launch {
            val ok = social.updateUser(code, aiBonus, admin, message, coachDays)
            if (ok) adminUser.value = social.user(code)
            onDone(ok)
        }

    fun announce(ar: String, en: String, onDone: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = social.announce(ar, en)
        if (ok) refreshMe()
        onDone(ok)
    }

    fun refreshQuota() = viewModelScope.launch { ai.quota()?.let { aiQuota.value = it } }

    fun addAiItems(day: Long, slotId: Long, items: List<AiItem>, method: String) = viewModelScope.launch {
        repo.addLogs(items.map {
            FoodLog(
                epochDay = day, slotId = slotId, foodId = it.foodId.ifBlank { "ai" },
                name = "${it.nameAr.ifBlank { it.nameEn }}|${it.nameEn.ifBlank { it.nameAr }}",
                qty = it.grams, unit = "g", grams = it.grams,
                kcal = it.kcal, protein = it.protein, carbs = it.carbs, fat = it.fat, method = method,
            )
        })
        Alarms.cancelFollowUp(getApplication(), slotId)
    }

    fun addPer100(day: Long, slotId: Long, name: String, grams: Double, kcal100: Double, p100: Double, c100: Double, f100: Double) =
        viewModelScope.launch {
            val k = grams / 100.0
            repo.addLogs(listOf(FoodLog(
                epochDay = day, slotId = slotId, foodId = "barcode", name = "$name|$name", qty = grams, unit = "g", grams = grams,
                kcal = kcal100 * k, protein = p100 * k, carbs = c100 * k, fat = f100 * k, method = "barcode",
            )))
            Alarms.cancelFollowUp(getApplication(), slotId)
        }

    fun completeOnboarding(p: Profile, slots: List<MealSlot>) = viewModelScope.launch { repo.completeOnboarding(p, slots) }
    fun rescheduleAlarms() = viewModelScope.launch { Alarms.scheduleAll(getApplication()) }

    fun saveProfile(p: Profile) = viewModelScope.launch { repo.saveProfile(p); Alarms.scheduleAll(getApplication()) }
    fun saveSlots(s: List<MealSlot>) = viewModelScope.launch { repo.saveSlots(s) }

    fun addFood(day: Long, slotId: Long, food: Food, qty: Double, unit: String, method: String) = viewModelScope.launch {
        repo.addLogs(listOf(repo.foodLog(day, slotId, food, qty, unit, method)))
        Alarms.cancelFollowUp(getApplication(), slotId)
    }

    fun addMany(day: Long, slotId: Long, items: List<Triple<Food, Double, String>>, method: String) = viewModelScope.launch {
        repo.addLogs(items.map { (f, q, u) -> repo.foodLog(day, slotId, f, q, u, method) })
        Alarms.cancelFollowUp(getApplication(), slotId)
    }

    fun readd(day: Long, slotId: Long, log: FoodLog) = viewModelScope.launch {
        repo.addLogs(listOf(log.copy(id = 0, epochDay = day, slotId = slotId, method = "recent", createdAt = System.currentTimeMillis())))
    }

    fun addCustom(day: Long, slotId: Long, name: String, kcal: Double, p: Double, c: Double, f: Double) =
        viewModelScope.launch { repo.addCustom(day, slotId, name, kcal, p, c, f) }

    fun copyYesterday(day: Long, slotId: Long) = viewModelScope.launch { repo.copyFromDay(day - 1, day, slotId) }
    fun deleteLog(log: FoodLog) = viewModelScope.launch { repo.deleteLog(log) }
    fun logWeight(kg: Double) = viewModelScope.launch { repo.logWeight(kg) }
    fun wipe() = viewModelScope.launch { clearWorkoutDraft(); getApplication<Application>().getSharedPreferences("sahtein_studio", 0).edit().clear().apply(); repo.wipe(); Prefs.saveSettings(getApplication(), AppSettings()); settings.value = AppSettings() }

    // ---------- Active workout ----------
    val activeTitle = mutableStateOf("")
    val activeSets = mutableStateListOf<ActiveSet>()
    val activeStart = mutableStateOf(0L)
    val lastSets = mutableStateOf<Map<String, List<SetLog>>>(emptyMap())

    private val draftPrefs = app.getSharedPreferences("sahtein_studio", 0)
    init {
        runCatching {
            val draft = org.json.JSONObject(draftPrefs.getString("draft", "") ?: "")
            val rows = draft.getJSONArray("sets")
            val restored = (0 until minOf(rows.length(), 200)).mapNotNull { i ->
                val row = rows.getJSONObject(i)
                val id = row.getString("id")
                if (id !in com.nourgad.sahtein.domain.ExerciseDb.byId) null else ActiveSet(id, row.optString("reps"), row.optString("kg"), row.optBoolean("done"))
            }
            if (restored.isNotEmpty()) {
                activeTitle.value = draft.optString("title").take(100)
                activeStart.value = draft.optLong("start").coerceIn(1, System.currentTimeMillis())
                activeSets.addAll(restored)
            }
        }
    }
    fun persistWorkoutDraft() {
        if (activeSets.isEmpty()) { clearWorkoutDraft(); return }
        val rows = org.json.JSONArray()
        activeSets.take(200).forEach { row ->
            rows.put(org.json.JSONObject().put("id", row.exerciseId).put("reps", row.reps.value).put("kg", row.kg.value).put("done", row.done.value))
        }
        draftPrefs.edit().putString("draft", org.json.JSONObject().put("title", activeTitle.value).put("start", activeStart.value).put("sets", rows).toString()).apply()
    }
    private fun clearWorkoutDraft() { draftPrefs.edit().remove("draft").apply(); activeSets.clear(); activeTitle.value = "" }

    fun startWorkout(title: String, exerciseIds: List<String>, defaultSets: (String) -> Int) {
        if (activeSets.isNotEmpty()) return
        activeTitle.value = title
        activeSets.clear()
        activeStart.value = System.currentTimeMillis()
        viewModelScope.launch {
            val last = exerciseIds.associateWith { repo.lastSets(it) }
            lastSets.value = last
            exerciseIds.forEach { id ->
                val prev = last[id].orEmpty()
                repeat(defaultSets(id).coerceIn(1, 10)) { i ->
                    val p = prev.getOrNull(i)
                    activeSets += ActiveSet(id, p?.reps?.toString() ?: "", p?.weightKg?.let { if (it > 0) fmt(it) else "" } ?: "")
                }
            }
            persistWorkoutDraft()
        }
    }

    fun addSet(exerciseId: String) {
        if (activeSets.size >= 200) return
        val idx = activeSets.indexOfLast { it.exerciseId == exerciseId }
        val prev = activeSets.getOrNull(idx)
        activeSets.add(idx + 1, ActiveSet(exerciseId, prev?.reps?.value ?: "", prev?.kg?.value ?: ""))
        persistWorkoutDraft()
    }

    fun finishWorkout(onSaved: (Double) -> Unit) {
        val done = activeSets.filter { it.done.value }.map {
            SetDraft(it.exerciseId, it.reps.value.toIntOrNull() ?: 0, it.kg.value.toDoubleOrNull() ?: 0.0)
        }
        val minutes = ((System.currentTimeMillis() - activeStart.value) / 60_000L).toInt().coerceIn(1, 240)
        val title = activeTitle.value
        viewModelScope.launch {
            val kcal = if (done.isEmpty()) 0.0 else repo.saveWorkout(title, minutes, done)
            clearWorkoutDraft()
            onSaved(kcal)
        }
    }

    fun today() = todayEpoch()
}
