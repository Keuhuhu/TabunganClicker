package com.example.tabunganpintar

import android.Manifest
import android.animation.ValueAnimator
import android.graphics.Color
import android.media.AudioManager
import android.os.SystemClock
import android.view.animation.DecelerateInterpolator
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.tabunganpintar.data.GameDatabase
import com.example.tabunganpintar.data.GameRepository
import com.example.tabunganpintar.data.PetEntity
import com.example.tabunganpintar.data.ProducerEntity
import com.example.tabunganpintar.data.AchievementEntity
import com.example.tabunganpintar.data.AchievementRepository
import com.example.tabunganpintar.online.OnlineAccount
import com.example.tabunganpintar.online.SessionManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainActivity : AppCompatActivity() {
    /** Room access; the Rekor screen also observes saved progress through it. */
    lateinit var repository: GameRepository
        private set
    /** Pencapaian in Room (Praktek 13); written here as the game reaches them, read by Rekor and its screen. */
    lateinit var achievements: AchievementRepository
        private set
    /** SoundPool effects, created in onCreate and released in onDestroy. */
    lateinit var sounds: GameSounds
        private set
    /** Looping background music, created in onCreate and released in onDestroy. */
    lateinit var music: GameMusic
        private set
    private lateinit var bottomNav: BottomNavigationView
    /** Menu item ids of the four tabs, in bar order (also the order of the saved tab index). */
    private val tabIds = listOf(R.id.nav_home, R.id.nav_game, R.id.nav_history, R.id.nav_learn)
    private var selectedTabId = R.id.nav_home
    /** Presses of the Rekor tab in a row, for the secret achievement. */
    private var secretPresses = 0
    private var lastSecretPressAt = 0L
    private var secretToast: android.widget.Toast? = null
    private lateinit var hudBalance: TextView
    private lateinit var hudRate: TextView
    private lateinit var hudBoostBadge: TextView
    private lateinit var hudCoin: CoinSpinView
    private lateinit var tabBarBackground: TabBarDrawable
    /** Full-screen effects overlay shared by every screen. */
    lateinit var fx: FxLayer
        private set
    private var shownBalance = -1L
    private var balanceAnimator: ValueAnimator? = null
    private var hudHoldUntil = 0L
    private var heldSnapshot: GameSnapshot? = null
    private val releaseHeldHud = Runnable { heldSnapshot?.let { heldSnapshot = null; updateHud(it) } }
    private var milestoneLevel = -1
    /** Ids unlocked in Room or being unlocked; null until the catalog sync after loading the save. */
    private var unlockedAchievements: MutableSet<String>? = null
    /** Unlocked during a gacha pull (the Legendary); celebrated once its reveal has closed. */
    private val heldAchievementCelebrations = mutableListOf<AchievementSpec>()
    private var currentTabIndex = -1
    /** An auth email link arrived before the save finished loading: open Rekor once it has. */
    private var openStatsAfterLoad = false
    /** A tab named by a tapped notification before the save finished loading; opened once it has. */
    private var pendingTab: String? = null
    private lateinit var campusLocationMonitor: CampusLocationMonitor
    var campusLocationStatus: CampusLocationCheck = CampusLocationCheck.Off
        private set
    private val databaseDispatcher = Dispatchers.IO.limitedParallelism(1)
    private var lastPersistedStateAtMillis = 0L
    var gameState: IncrementalGameState? = null
        private set
    private var producerCounts: Map<String, Int> = emptyMap()
    var gameReady: Boolean = false
        private set
    private val mutableGameSnapshot = MutableStateFlow<GameSnapshot?>(null)
    val gameSnapshots = mutableGameSnapshot.asStateFlow()

    val ownedProducers: Map<String, Int> get() = producerCounts
    /** The campus multiplier only; the bonus-coin buffs below never change it (Kejar Koin and Shop use it). */
    val incomeMultiplier: Int
        get() = if (campusLocationStatus is CampusLocationCheck.OnCampus) 2 else 1
    val campusLocationMonitoring: Boolean get() = campusLocationMonitor.isRunning
    val passiveIncomePerSecond: Long
        get() = gameState?.let {
            IncrementalGame.multiplyIncome(IncrementalGame.passiveIncomePerSecond(producerCounts, it), incomeMultiplier)
        } ?: 0L

    // Golden-coin buffs (LEMBUR, GAJIAN): end times in millis, 0 when off. Held in memory only: never saved, and
    // dropped when the app goes to the background, so offline income and the away gap are never multiplied.
    private var tapBoostUntil = 0L
    private var passiveBoostUntil = 0L
    /** When this Activity's foreground session started and when the last Hujan Koin appeared (bonus-coin pacing). */
    val sessionStartedAtMillis = System.currentTimeMillis()
    var lastRushCoinAtMillis = 0L

    /** A piggy-bank tap: the campus multiplier, times LEMBUR while it lasts. */
    val tapMultiplier: Int
        get() = incomeMultiplier * if (tapBoostUntil != 0L) IncrementalGame.OVERTIME_TAP_MULTIPLIER else 1
    /** Recurring income: the campus multiplier, times GAJIAN while it lasts. */
    private val passiveMultiplier: Int
        get() = incomeMultiplier * if (passiveBoostUntil != 0L) IncrementalGame.PAYDAY_PASSIVE_MULTIPLIER else 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GamePreferences.syncLanguage(this)
        MoneyText.configure(resources)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        campusLocationMonitor = CampusLocationMonitor(this, ::onCampusLocationStatusChanged)
        repository = GameRepository(GameDatabase.get(this).gameDao())
        achievements = AchievementRepository(GameDatabase.get(this).achievementDao())
        sounds = GameSounds(this).also { it.load(lifecycleScope) }
        music = GameMusic(this)
        // Hardware volume keys adjust the game's (media) volume even between sounds.
        volumeControlStream = AudioManager.STREAM_MUSIC
        val restoredTab = savedInstanceState?.getInt(KEY_TAB_INDEX, -1) ?: -1
        // An app started from an auth email link. Not on recreation or from Recents: that link was already used.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) {
            handleAuthLink(intent)
            // A tapped notification may name a tab (Teori 11: the extra travels with the PendingIntent).
            pendingTab = intent.getStringExtra(GameNotifications.EXTRA_OPEN_TAB)
        }

        fx = findViewById(R.id.fxLayer)
        fx.setShakeTarget(findViewById(R.id.main))
        hudCoin = findViewById(R.id.hudCoin)
        hudBalance = findViewById(R.id.hudBalance)
        hudRate = findViewById(R.id.hudRate)
        findViewById<View>(R.id.hudBar).background = HudDrawable(this)
        findViewById<View>(R.id.hudDisplay).background = insetFrame(this, getColor(R.color.gold_dark))
        findViewById<View>(R.id.hudRateChip).background =
            panelFrame(this, getColor(R.color.green), getColor(R.color.green_dark)).apply { corner = 1 }
        findViewById<PixelSpriteView>(R.id.hudRateIcon).sprite = Sprites.ARROW_UP
        hudBoostBadge = findViewById<TextView>(R.id.hudBoostBadge).apply {
            background = PixelFrameDrawable(this@MainActivity).apply {
                val green = getColor(R.color.green)
                fillColor = green
                borderColor = PixelPalette.darken(green, 0.55f)
                bevel = 1
                gloss = true
            }
            (this as PixelTextView).pixelShadowColor = PixelPalette.engrave(getColor(R.color.green), getColor(R.color.key_ink))
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                gameSnapshots.collect { snapshot -> if (snapshot != null) updateHud(snapshot) }
            }
        }

        setUpBottomNavigation()
        // One tick loop for the Activity's life: it runs while started and pauses while stopped.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    tick()
                    delay(1_000)
                }
            }
        }
        lifecycleScope.launch {
            val loadedPets = withContext(databaseDispatcher) { repository.loadPets() }.associate { it.petId to it.copies }
            val loaded = withContext(databaseDispatcher) {
                Triple(repository.loadIncrementalState(), repository.loadProducers(), System.currentTimeMillis())
            }
            producerCounts = loaded.second.associate { it.producerId to it.count }
            gameState = loaded.first?.let { IncrementalGameState.from(it, loadedPets) }
                ?: IncrementalGameState(lastUpdatedAtMillis = loaded.third)
            val awayMillis = loaded.third - gameState!!.lastUpdatedAtMillis
            val (updated, offlineIncome) = IncrementalGame.accrue(gameState!!, producerCounts, loaded.third)
            gameState = updated
            saveGame()
            gameReady = true
            publishSnapshot()
            // A language change recreates the Activity a few seconds after the last save; that is not "offline".
            val reallyAway = savedInstanceState == null || awayMillis >= OFFLINE_NOTICE_MS
            if (offlineIncome > 0 && reallyAway) {
                android.widget.Toast.makeText(
                    this@MainActivity,
                    getString(R.string.offline_income_toast, formatMoney(offlineIncome)),
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
            // After a recreation (language change, rotation) return to the tab the player was on.
            val requestedTab = pendingTab
            pendingTab = null
            when {
                openStatsAfterLoad -> showStats()
                requestedTab != null && openTab(requestedTab) -> Unit
                restoredTab == 1 -> showShop()
                restoredTab == 2 -> showStats()
                restoredTab == 3 -> showGacha()
                else -> showGame()
            }
            // After the first screen is up: Pencapaian's catalog and the save's already reached achievements.
            syncAchievements()
        }
    }

    /** singleTask: an auth link opened from the mail app reaches the running game here. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthLink(intent)
        intent.getStringExtra(GameNotifications.EXTRA_OPEN_TAB)?.let { tab ->
            if (gameReady) openTab(tab) else pendingTab = tab
        }
    }

    /**
     * Opens the tab a notification names: "main", "shop", "rekor" or "gacha" (the "tab" data key of an
     * FCM message). Returns false for anything else, which leaves the current screen as it is.
     */
    private fun openTab(name: String): Boolean {
        when (name.trim().lowercase(java.util.Locale.ROOT)) {
            GameNotifications.TAB_MAIN -> showGame()
            GameNotifications.TAB_SHOP -> showShop()
            GameNotifications.TAB_STATS -> showStats()
            GameNotifications.TAB_GACHA, GameNotifications.TAB_GACHA_OLD -> showGacha()
            else -> return false
        }
        return true
    }

    /**
     * BottomNavigationView (Teori 9 / Praktek 10) dressed as the arcade tab bar: TabBarDrawable behind
     * the items with a gold key that slides to the selected tab, pixel sprites as icons (dimmed when
     * not selected), and pixel-font labels.
     */
    private fun setUpBottomNavigation() {
        bottomNav = findViewById(R.id.bottomNav)
        // The content column already pads for the system bars. Without this, Material would add the
        // navigation bar height to the tab bar's own padding a second time.
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { _, insets -> insets }
        bottomNav.isItemActiveIndicatorEnabled = false
        // The sprites carry their own colors; a tint would flatten them to one color.
        bottomNav.itemIconTintList = null
        tabBarBackground = TabBarDrawable(this)
        bottomNav.background = tabBarBackground
        val font = pixelFont(this)
        listOf(Sprites.TAB_MAIN, Sprites.TAB_SHOP, Sprites.TAB_STATS, Sprites.TAB_GACHA).forEachIndexed { index, sprite ->
            bottomNav.menu.findItem(tabIds[index]).icon = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_checked), PixelSpriteDrawable(this@MainActivity, sprite))
                addState(intArrayOf(), PixelSpriteDrawable(this@MainActivity, sprite, dim = 0.6f))
            }
            // The text appearance names the pixel font too; setting it here also covers older Android versions.
            bottomNav.findViewById<View>(tabIds[index])?.let { item ->
                listOf(
                    com.google.android.material.R.id.navigation_bar_item_large_label_view,
                    com.google.android.material.R.id.navigation_bar_item_small_label_view
                ).forEach { label -> item.findViewById<TextView>(label)?.typeface = font }
            }
        }
        fitTabsInKey()
        bottomNav.setOnItemSelectedListener { item ->
            bottomNav.findViewById<View>(item.itemId)?.performHapticFeedback(Haptics.TAP)
            when (item.itemId) {
                R.id.nav_home -> showGame()
                R.id.nav_game -> showShop()
                R.id.nav_history -> showStats()
                R.id.nav_learn -> showGacha()
                else -> return@setOnItemSelectedListener false
            }
            countSecretPress(item.itemId)
            true
        }
        // Peta Kampus, Kejar Koin, a Shop detail or Pencapaian open over this tab: tapping the tab again goes back to the tab.
        bottomNav.setOnItemReselectedListener { item ->
            countSecretPress(item.itemId)
            if (supportFragmentManager.backStackEntryCount == 0) return@setOnItemReselectedListener
            bottomNav.findViewById<View>(item.itemId)?.performHapticFeedback(Haptics.TAP)
            supportFragmentManager.popBackStack()
        }
        // Keep the sliding key under the selected tab when the bar is laid out again.
        bottomNav.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> placeTabKey(animate = false) }
    }

    /** Rekor Online email links (confirm sign-up, reset password): exchange the code, then show Rekor. */
    private fun handleAuthLink(intent: Intent) {
        if (!OnlineAccount.handleAuthLink(intent, ::onAuthLinkResult)) return
        if (gameReady) showStats() else openStatsAfterLoad = true
    }

    private fun onAuthLinkResult(result: OnlineAccount.LinkResult) {
        // An email link signed the account in: note it like a sign-in, keeping the last Ingat saya choice.
        if (result == OnlineAccount.LinkResult.SignedIn || result == OnlineAccount.LinkResult.PasswordRecovery) {
            SessionManager.saveLogin(this, SessionManager.remember(this))
        }
        if (isFinishing || isDestroyed) return
        when (result) {
            // A sign that the tap worked, since the exchange can take a few seconds on a slow network.
            OnlineAccount.LinkResult.Exchanging ->
                android.widget.Toast.makeText(this, R.string.online_link_processing, android.widget.Toast.LENGTH_SHORT).show()
            OnlineAccount.LinkResult.SignedIn ->
                android.widget.Toast.makeText(this, R.string.online_link_signed_in, android.widget.Toast.LENGTH_LONG).show()
            OnlineAccount.LinkResult.PasswordRecovery -> AccountDialogs.showNewPassword(this)
            is OnlineAccount.LinkResult.Failed -> AccountDialogs.showLinkProblem(this, result.message)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB_INDEX, currentTabIndex)
    }

    override fun onStart() {
        super.onStart()
        if (GamePreferences.campusBoostEnabled(this)) {
            val fineGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            if (fineGranted) campusLocationMonitor.start()
            else onCampusLocationStatusChanged(CampusLocationCheck.PermissionUnavailable)
        }
        sounds.resume()
    }

    override fun onResume() {
        super.onResume()
        // Not in onStart: newer Android versions grant audio focus only to the app on top.
        music.resume()
    }

    override fun onStop() {
        // Pays up to now at the buffed rate, then drops the bonus-coin buffs before the away gap begins.
        if (tapBoostUntil != 0L || passiveBoostUntil != 0L) {
            gameState?.let {
                gameState = IncrementalGame.accrue(it, producerCounts, System.currentTimeMillis(), passiveMultiplier).first
            }
            tapBoostUntil = 0L
            passiveBoostUntil = 0L
            publishSnapshot()
            if (gameReady) lifecycleScope.launch { saveStateOnly() }
        }
        if (campusLocationMonitor.isRunning) campusLocationMonitor.stop()
        sounds.pause()
        music.pause()
        super.onStop()
    }

    override fun onDestroy() {
        sounds.release()
        music.release()
        super.onDestroy()
    }

    suspend fun tick() {
        gameState ?: return
        val now = System.currentTimeMillis()
        val expired = expireBoosts(now)
        val old = gameState ?: return
        val (updated, income) = IncrementalGame.accrue(old, producerCounts, now, passiveMultiplier)
        if (expired || updated.lastUpdatedAtMillis != old.lastUpdatedAtMillis) {
            gameState = updated
            if (income > 0 && now - lastPersistedStateAtMillis >= STATE_SAVE_INTERVAL_MS) saveStateOnly()
            publishSnapshot()
        }
    }

    /** Applies one tap; [comboBonus] adds the combo bonus (see IncrementalGame.isComboBonus). */
    suspend fun tapWork(comboBonus: Boolean = false) {
        accrueBeforeAction()
        gameState = IncrementalGame.click(gameState ?: return, tapMultiplier, comboBonus)
        saveStateOnly()
        publishSnapshot()
    }

    /** Pays one coin caught in Kejar Koin and returns what it paid, or null before the save has loaded. */
    suspend fun collectRushCoin(): Long? {
        accrueBeforeAction()
        val state = gameState ?: return null
        val reward = IncrementalGame.coinRushReward(state, incomeMultiplier)
        gameState = IncrementalGame.collectRushCoin(state, incomeMultiplier)
        saveStateOnly()
        publishSnapshot()
        return reward
    }

    /** Pays one plain bonus coin from the Main screen; null before the save has loaded. */
    suspend fun collectBonusCoin(): Long? {
        accrueBeforeAction()
        val state = gameState ?: return null
        val reward = IncrementalGame.bonusCoinReward(state, incomeMultiplier)
        gameState = IncrementalGame.collectBonus(state, reward)
        saveStateOnly()
        publishSnapshot()
        return reward
    }

    /**
     * A golden coin: LEMBUR, GAJIAN or REZEKI NOMPLOK, drawn evenly. Another coin of a running buff starts its
     * time again. Null before the save has loaded.
     */
    suspend fun collectGoldenCoin(): GoldenCoinResult? {
        accrueBeforeAction()
        val state = gameState ?: return null
        val now = System.currentTimeMillis()
        val result = when (val buff = GoldenBuff.entries.random()) {
            GoldenBuff.OVERTIME -> {
                tapBoostUntil = now + IncrementalGame.OVERTIME_MILLIS
                GoldenCoinResult(buff, 0L, tapBoostUntil)
            }
            GoldenBuff.PAYDAY -> {
                passiveBoostUntil = now + IncrementalGame.PAYDAY_MILLIS
                GoldenCoinResult(buff, 0L, passiveBoostUntil)
            }
            GoldenBuff.WINDFALL -> {
                val reward = IncrementalGame.windfallReward(state, producerCounts, incomeMultiplier)
                gameState = IncrementalGame.collectBonus(state, reward)
                GoldenCoinResult(buff, reward, 0L)
            }
        }
        saveStateOnly()
        publishSnapshot()
        return result
    }

    suspend fun buyProducer(id: String): Boolean {
        accrueBeforeAction()
        val result = IncrementalGame.buyProducer(gameState ?: return false, producerCounts, id) ?: return false
        gameState = result.first
        producerCounts = result.second
        saveGame()
        publishSnapshot()
        return true
    }

    suspend fun buyUpgrade(id: String): Boolean {
        accrueBeforeAction()
        gameState = IncrementalGame.buyUpgrade(gameState ?: return false, id) ?: return false
        saveStateOnly()
        publishSnapshot()
        return true
    }

    /** Pays for and draws [count] gacha pulls (1 or 10); null when they cannot be paid. Saved before anything is shown. */
    suspend fun pullGacha(count: Int): List<PetPull>? {
        accrueBeforeAction()
        val (state, pulls) = Pets.pull(gameState ?: return null, count) ?: return null
        gameState = state
        // Must finish even when the screen goes away (rotation), or the pull would be paid without its pets.
        withContext(NonCancellable + databaseDispatcher) {
            repository.saveGacha(state.toEntity(), state.pets.map { (id, copies) -> PetEntity(id, copies) })
        }
        lastPersistedStateAtMillis = state.lastUpdatedAtMillis
        if (pulls.any { Pets.find(it.petId)?.rarity == PetRarity.LEGENDARY }) unlockEventAchievement(Achievements.JACKPOT)
        publishSnapshot()
        return pulls
    }

    /** Puts an owned pet beside the piggy bank, or none with null. Income so far is paid at the old bonus first. */
    suspend fun setCompanion(petId: String?) {
        accrueBeforeAction()
        val state = gameState ?: return
        if (petId != null && (state.pets[petId] ?: 0) <= 0) return
        gameState = state.copy(activePet = petId)
        saveStateOnly()
        publishSnapshot()
    }

    fun startCampusIncomeBoost(): Boolean {
        GamePreferences.setCampusBoostEnabled(this, true)
        return campusLocationMonitor.start()
    }

    fun stopCampusIncomeBoost() {
        GamePreferences.setCampusBoostEnabled(this, false)
        campusLocationMonitor.stop()
    }

    private fun onCampusLocationStatusChanged(status: CampusLocationCheck) {
        if (campusLocationStatus == status) return
        expireBoosts(System.currentTimeMillis())
        val previousMultiplier = passiveMultiplier
        val oldState = gameState
        if (oldState != null) {
            gameState = IncrementalGame.accrue(
                oldState,
                producerCounts,
                System.currentTimeMillis(),
                previousMultiplier
            ).first
        }
        campusLocationStatus = status
        publishSnapshot()
        if (gameReady) lifecycleScope.launch { saveStateOnly() }
    }

    private suspend fun accrueBeforeAction() {
        gameState ?: return
        val now = System.currentTimeMillis()
        expireBoosts(now)
        val old = gameState ?: return
        val (updated, _) = IncrementalGame.accrue(old, producerCounts, now, passiveMultiplier)
        gameState = updated
    }

    /**
     * Ends the buffs whose time is up; GAJIAN's last seconds are paid at its rate first, so it lasts exactly
     * [IncrementalGame.PAYDAY_MILLIS]. Returns true when a buff ended.
     */
    private fun expireBoosts(now: Long): Boolean {
        var ended = false
        if (tapBoostUntil != 0L && now >= tapBoostUntil) {
            tapBoostUntil = 0L
            ended = true
        }
        if (passiveBoostUntil != 0L && now >= passiveBoostUntil) {
            val old = gameState
            if (old != null && passiveBoostUntil > old.lastUpdatedAtMillis) {
                gameState = IncrementalGame.accrue(old, producerCounts, passiveBoostUntil, passiveMultiplier).first
            }
            passiveBoostUntil = 0L
            ended = true
        }
        return ended
    }

    private suspend fun saveGame() {
        val state = gameState ?: return
        val producers = producerCounts.map { (id, count) -> ProducerEntity(id, count) }
        withContext(databaseDispatcher) { repository.saveIncrementalGame(state.toEntity(), producers) }
        lastPersistedStateAtMillis = state.lastUpdatedAtMillis
    }

    private suspend fun saveStateOnly() {
        val state = gameState ?: return
        withContext(databaseDispatcher) { repository.saveIncrementalState(state.toEntity()) }
        lastPersistedStateAtMillis = state.lastUpdatedAtMillis
    }

    private fun publishSnapshot() {
        val state = gameState ?: return
        mutableGameSnapshot.value = GameSnapshot(
            state = state,
            producerCounts = producerCounts.toMap(),
            passiveIncomePerSecond = passiveIncomePerSecond,
            incomeMultiplier = incomeMultiplier,
            campusLocationStatus = campusLocationStatus,
            tapMultiplier = tapMultiplier,
            currentIncomePerSecond = gameState?.let {
                IncrementalGame.multiplyIncome(IncrementalGame.passiveIncomePerSecond(producerCounts, it), passiveMultiplier)
            } ?: 0L,
            tapBoostUntil = tapBoostUntil,
            passiveBoostUntil = passiveBoostUntil
        )
    }

    fun showGame() = showFragment(GameFragment(), R.id.nav_home)
    fun showShop() = showFragment(ShopFragment(), R.id.nav_game)
    fun showStats() = showFragment(StatsFragment(), R.id.nav_history)
    fun showGacha() = showFragment(GachaFragment(), R.id.nav_learn)

    /**
     * Opens Peta Kampus over the Main tab (Praktek 11). It goes on the back stack, so the device Back
     * button or KEMBALI returns to Main; the game keeps running underneath in this Activity.
     */
    fun showCampusMap() {
        if (canPush(CAMPUS_MAP_ENTRY) { it is CampusMapFragment }) push(CampusMapFragment(), CAMPUS_MAP_ENTRY)
    }

    /**
     * Opens the detail of one Shop item (Praktek 10): the fragment is made with newInstance, which puts
     * the item id into its arguments, and goes on the back stack like DetailTugasFragment, so Back or
     * KEMBALI returns to the list.
     */
    fun showShopItemDetail(itemId: String, isUpgrade: Boolean) {
        if (canPush(SHOP_DETAIL_ENTRY) { it is ShopItemDetailFragment }) {
            push(ShopItemDetailFragment.newInstance(itemId, isUpgrade), SHOP_DETAIL_ENTRY)
        }
    }

    /**
     * Opens Kejar Koin over the Main tab (Praktek 5) on the back stack, like Peta Kampus: Back or KELUAR
     * returns to Main. The rare Hujan Koin bonus coin on Main is its only way in.
     */
    fun showCoinRush() {
        if (canOpenCoinRush()) push(CoinRushFragment(), COIN_RUSH_ENTRY)
    }

    /** True when Kejar Koin could open now; the Main screen offers a Hujan Koin coin only then. */
    fun canOpenCoinRush(): Boolean = canPush(COIN_RUSH_ENTRY) { it is CoinRushFragment }

    /**
     * Opens Pencapaian over the Rekor tab (Praktek 13) on the back stack, like Peta Kampus: Back or
     * KEMBALI returns to Rekor.
     */
    fun showAchievements() {
        if (canPush(ACHIEVEMENTS_ENTRY) { it is AchievementsFragment }) push(AchievementsFragment(), ACHIEVEMENTS_ENTRY)
    }

    /**
     * False while the state is saved, or when the screen named [entry] is already open or opening:
     * a second tap then does nothing.
     */
    private fun canPush(entry: String, isOpen: (Fragment?) -> Boolean): Boolean {
        val manager = supportFragmentManager
        if (manager.isStateSaved) return false
        if (isOpen(manager.findFragmentById(R.id.fragmentContainer))) return false
        return (0 until manager.backStackEntryCount).none { manager.getBackStackEntryAt(it).name == entry }
    }

    /** Replaces the current screen with [fragment] and puts it on the back stack as [entry]. */
    private fun push(fragment: Fragment, entry: String) {
        val transaction = supportFragmentManager.beginTransaction().setReorderingAllowed(true)
        // A screen over a tab rises up and drops away on Back; tabs themselves slide sideways (showFragment).
        if (motionEnabled(this)) {
            transaction.setCustomAnimations(
                R.anim.screen_push_enter,
                R.anim.screen_push_exit,
                R.anim.screen_pop_enter,
                R.anim.screen_pop_exit
            )
        }
        transaction.replace(R.id.fragmentContainer, fragment)
            .addToBackStack(entry)
            .commit()
    }

    /**
     * Keeps the money HUD from changing for [millis], so a gacha pull does not give its result away.
     * Snapshots that arrive meanwhile are applied when the hold ends or [releaseHud] is called.
     */
    fun holdHud(millis: Long) {
        hudHoldUntil = SystemClock.uptimeMillis() + millis
    }

    fun releaseHud() {
        hudHoldUntil = 0L
        hudBalance.removeCallbacks(releaseHeldHud)
        releaseHeldHud.run()
    }

    /** Money HUD above every screen: compact values on screen, full values for screen readers. */
    private fun updateHud(snapshot: GameSnapshot) {
        val wait = hudHoldUntil - SystemClock.uptimeMillis()
        if (wait > 0) {
            heldSnapshot = snapshot
            hudBalance.removeCallbacks(releaseHeldHud)
            hudBalance.postDelayed(releaseHeldHud, wait)
            return
        }
        hudRate.text = getString(R.string.hud_rate, formatCompactMoney(snapshot.currentIncomePerSecond))
        hudRate.contentDescription = getString(R.string.hud_rate_description, formatMoney(snapshot.currentIncomePerSecond))
        val onCampus = snapshot.campusLocationStatus is CampusLocationCheck.OnCampus
        val badgeWasVisible = hudBoostBadge.visibility == View.VISIBLE
        hudBoostBadge.visibility = if (onCampus) View.VISIBLE else View.GONE
        if (onCampus && !badgeWasVisible && motionEnabled(this)) popView(hudBoostBadge, 1.4f, 90, 220)
        hudBoostBadge.contentDescription = getString(R.string.hud_boost_description)
        showBalance(snapshot.state.balance, snapshot.currentIncomePerSecond)
        checkMilestone(snapshot.state.balance)
        checkAchievements(snapshot)
    }

    private fun setShownBalance(value: Long) {
        shownBalance = value
        hudBalance.text = formatCompactMoney(value)
    }

    /** Rolls the HUD balance toward [target] instead of jumping; a big gain also flips the coin. */
    private fun showBalance(target: Long, ratePerSecond: Long) {
        hudBalance.contentDescription = getString(R.string.hud_balance_description, formatMoney(target))
        val from = shownBalance
        if (from < 0 || from == target || !motionEnabled(this)) {
            balanceAnimator?.cancel()
            setShownBalance(target)
            return
        }
        val diff = target - from
        balanceAnimator?.cancel()
        balanceAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (kotlin.math.abs(diff) > ratePerSecond * 2) 450 else 280
            interpolator = DecelerateInterpolator()
            addUpdateListener { setShownBalance(from + (diff.toDouble() * it.animatedFraction).toLong()) }
            start()
        }
        when {
            diff > 0 && diff > ratePerSecond * 2 -> hudGain()
            diff < 0 -> hudSpend()
        }
    }

    /** Coin spins, balance bumps and flashes (white at night, black by day): a gain bigger than normal passive income. */
    private fun hudGain() {
        hudCoin.spinFast()
        hudBalance.pivotX = 0f
        hudBalance.pivotY = hudBalance.height / 2f
        popView(hudBalance, 1.1f, 60, 140)
        hudBalance.setTextColor(getColor(R.color.bright_text))
        hudBalance.removeCallbacks(restoreBalanceColor)
        hudBalance.postDelayed(restoreBalanceColor, 120)
    }

    /** Spending tints the balance orange for a moment while it rolls down. */
    private fun hudSpend() {
        hudBalance.setTextColor(getColor(R.color.orange))
        hudBalance.removeCallbacks(restoreBalanceColor)
        hudBalance.postDelayed(restoreBalanceColor, 260)
    }

    private val restoreBalanceColor = Runnable { hudBalance.setTextColor(getColor(R.color.gold)) }

    /**
     * Celebrates the first time the balance reaches a new power of ten from Rp1 juta up during this session.
     * The first snapshot only sets the baseline, so opening the app never fires a celebration.
     */
    private fun checkMilestone(balance: Long) {
        val level = if (balance < 1_000_000L) 0 else kotlin.math.floor(kotlin.math.log10(balance.toDouble())).toInt()
        if (milestoneLevel < 0) {
            milestoneLevel = level
            return
        }
        if (level <= milestoneLevel) return
        milestoneLevel = level
        if (level >= 6) {
            sounds.play(Sfx.MILESTONE)
            celebrateMilestone(Math.pow(10.0, level.toDouble()).toLong())
        }
    }

    private fun celebrateMilestone(threshold: Long) {
        if (!motionEnabled(this)) return
        val cx = fx.width / 2f
        val cy = fx.height * 0.4f
        val big = resources.getDimension(R.dimen.text_balance) * 1.3f
        val small = resources.getDimension(R.dimen.text_heading)
        hudBalance.performHapticFeedback(Haptics.HEAVY)
        fx.flash(getColor(R.color.gold), 0.35f, 420)
        fx.rays(cx, cy, getColor(R.color.gold), life = 1.8f)
        fx.shake(6f, 450)
        fx.ring(cx, cy, getColor(R.color.gold), fx.width * 0.6f)
        fx.ring(cx, cy, Color.WHITE, fx.width * 0.45f, delay = 0.12f)
        fx.confetti(cx, cy, 90, 1.2f)
        fx.coinBurst(cx, cy, 24, power = 1.3f)
        fx.popText(cx, cy - big, getString(R.string.milestone_title), getColor(R.color.ink), small, life = 1.8f, rise = big)
        fx.popText(cx, cy, formatCompactMoney(threshold) + "!", getColor(R.color.gold), big, life = 1.8f, rise = big)
    }

    /**
     * Pencapaian: writes the catalog to Room with titles in the language in use (so the LIKE search
     * follows the language), then loads which ones are unlocked. Achievements the loaded save has already
     * reached open silently, with one Toast, instead of a burst of celebrations for an old save.
     */
    private suspend fun syncAchievements() {
        val rows = Achievements.all.mapIndexed { index, spec ->
            AchievementEntity(spec.id, index, getString(spec.titleRes), unlockedAtMillis = null)
        }
        achievements.sync(rows)
        val unlocked = achievements.unlockedIds().toMutableSet()
        val snapshot = gameSnapshots.value
        var caughtUp = 0
        if (snapshot != null) {
            for (spec in Achievements.all) {
                if (spec.id !in unlocked && spec.reached(snapshot)) {
                    unlocked += spec.id
                    if (achievements.unlock(spec.id)) caughtUp++
                }
            }
        }
        unlockedAchievements = unlocked
        if (caughtUp > 0) {
            android.widget.Toast.makeText(
                this,
                resources.getQuantityString(
                    R.plurals.ach_caught_up_toast,
                    caughtUp,
                    java.text.NumberFormat.getIntegerInstance(appLocale()).format(caughtUp.toLong())
                ),
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun appLocale(): java.util.Locale =
        androidx.core.os.ConfigurationCompat.getLocales(resources.configuration)[0] ?: java.util.Locale.getDefault()

    /**
     * Runs with the HUD, after a gacha hold, so an achievement never gives a pull's result away. Newly
     * reached achievements are marked at once (no double unlock) and written to Room; only a row this call
     * really unlocked is celebrated.
     */
    private fun checkAchievements(snapshot: GameSnapshot) {
        val unlocked = unlockedAchievements ?: return
        val reached = Achievements.all.filter { it.id !in unlocked && it.reached(snapshot) }
        val held = heldAchievementCelebrations.toList()
        heldAchievementCelebrations.clear()
        if (reached.isEmpty()) {
            if (held.isNotEmpty()) celebrateAchievements(held)
            return
        }
        reached.forEach { unlocked += it.id }
        lifecycleScope.launch {
            val fresh = reached.filter { achievements.unlock(it.id) }
            if (held.isNotEmpty() || fresh.isNotEmpty()) celebrateAchievements(held + fresh)
        }
    }

    /**
     * An achievement that is an event rather than a value (a Legendary pet): saved right away, celebrated
     * when the HUD next updates, which during a pull is after the reveal closes.
     */
    private suspend fun unlockEventAchievement(id: String) {
        val unlocked = unlockedAchievements ?: return
        val spec = Achievements.find(id) ?: return
        if (id in unlocked) return
        unlocked += id
        if (achievements.unlock(id)) heldAchievementCelebrations += spec
    }

    /**
     * The secret achievement, opened like Android's developer options: [SECRET_PRESSES] presses of the Rekor
     * tab in a row, after [SECRET_PULLS] gacha pulls. Another tab or a pause starts the count again. Before
     * enough pulls nothing shows, so the secret stays one. It unlocks the secret song in Rekor's settings.
     */
    private fun countSecretPress(tabId: Int) {
        val now = SystemClock.uptimeMillis()
        if (tabId != R.id.nav_history || now - lastSecretPressAt > SECRET_PRESS_GAP_MS) secretPresses = 0
        if (tabId != R.id.nav_history) return
        lastSecretPressAt = now
        if (GamePreferences.secretUnlocked(this) || (gameState?.gachaPulls ?: 0L) < SECRET_PULLS) return
        secretPresses++
        val left = SECRET_PRESSES - secretPresses
        secretToast?.cancel()
        secretToast = null
        if (left > 0) {
            if (left <= SECRET_HINTS) {
                secretToast = android.widget.Toast.makeText(
                    this, resources.getQuantityString(R.plurals.secret_steps_toast, left, left), android.widget.Toast.LENGTH_SHORT
                ).also { it.show() }
            }
            return
        }
        secretPresses = 0
        GamePreferences.setSecretUnlocked(this)
        // Rekor is on screen: its settings show the secret song at once.
        music.onSongChange?.invoke()
        celebrate(getString(R.string.secret_title), getString(R.string.secret_unlocked_toast))
    }

    private fun celebrateAchievements(specs: List<AchievementSpec>) {
        if (specs.isEmpty()) return
        val titles = specs.joinToString(", ") { getString(it.titleRes) }
        celebrate(getString(specs.first().titleRes), getString(R.string.ach_unlocked_toast, titles))
    }

    /** A Toast for everyone, the milestone sound, and, with animations on, a short burst of pixel effects. */
    private fun celebrate(title: String, message: String) {
        if (isFinishing || isDestroyed) return
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show()
        sounds.play(Sfx.MILESTONE)
        if (!motionEnabled(this)) return
        val cx = fx.width / 2f
        val cy = fx.height * 0.25f
        val big = resources.getDimension(R.dimen.text_heading)
        val small = resources.getDimension(R.dimen.text_body)
        hudBalance.performHapticFeedback(Haptics.HEAVY)
        fx.ring(cx, cy, getColor(R.color.orange), fx.width * 0.45f)
        fx.confetti(cx, cy, 40, 0.9f)
        fx.popText(cx, cy - big, getString(R.string.ach_popup_title), getColor(R.color.orange), small, life = 1.6f, rise = big)
        fx.popText(cx, cy, title, getColor(R.color.ink), big, life = 1.6f, rise = big)
    }

    /** Marks [itemId] as the selected tab without calling the item listener again, and moves the gold key there. */
    private fun selectTab(itemId: Int) {
        selectedTabId = itemId
        bottomNav.menu.findItem(itemId)?.isChecked = true
        placeTabKey(animate = motionEnabled(this))
    }

    /** The gold key covers the selected item view, in the bar's own coordinates, a little narrower than the item. */
    private fun placeTabKey(animate: Boolean) {
        val item = bottomNav.findViewById<View>(selectedTabId) ?: return
        if (item.width == 0) return
        val rect = Rect(0, 0, item.width, item.height)
        bottomNav.offsetDescendantRectToMyCoords(item, rect)
        val inset = dp(2)
        tabBarBackground.moveTo(
            (rect.left + inset).toFloat(),
            rect.top.toFloat(),
            (rect.right - inset).toFloat(),
            rect.bottom.toFloat(),
            animate
        )
    }

    /**
     * Sizes the tab items so the icon and label sit inside the gold key's face. The key covers a whole item;
     * Material puts the icon itemPaddingTop below the item's top and the label itemPaddingBottom above its
     * bottom, and the item is as tall as the bar's minimum height. So both paddings clear the key's frame
     * (border on top; border and key side below), and the height follows the label's real line height,
     * which grows with the system font size.
     */
    private fun fitTabsInKey() {
        val label = bottomNav.findViewById<View>(selectedTabId)
            ?.findViewById<TextView>(com.google.android.material.R.id.navigation_bar_item_large_label_view)
            ?: return
        val metrics = label.paint.fontMetricsInt
        // Silkscreen's line ascent is taller than its glyph box, so take whichever of the two is larger.
        val labelHeight = maxOf(metrics.bottom - metrics.top, metrics.descent - metrics.ascent)
        val top = tabBarBackground.keyFrameTop + dp(4)
        val bottom = tabBarBackground.keyFrameBottom + dp(3)
        bottomNav.itemPaddingTop = top
        bottomNav.itemPaddingBottom = bottom
        bottomNav.minimumHeight = top + bottomNav.itemIconSize + dp(3) + labelHeight + bottom
    }

    /** The sprite inside a tab item, for the small hop on selection; the whole item if Material changes its ids. */
    private fun tabIcon(itemId: Int): View? {
        val item = bottomNav.findViewById<View>(itemId) ?: return null
        return item.findViewById(com.google.android.material.R.id.navigation_bar_item_icon_view) ?: item
    }

    companion object {
        private const val STATE_SAVE_INTERVAL_MS = 5_000L
        private const val KEY_TAB_INDEX = "tab_index"
        /** Shorter gaps than this between the last save and a restart are not reported as offline income. */
        private const val OFFLINE_NOTICE_MS = 60_000L
        /**
         * Back stack entries: Peta Kampus and Kejar Koin over Main, a Shop item detail over Usaha, and
         * Pencapaian over Rekor. Tabs are never on it.
         */
        private const val CAMPUS_MAP_ENTRY = "campus_map"
        private const val SHOP_DETAIL_ENTRY = "shop_detail"
        private const val ACHIEVEMENTS_ENTRY = "achievements"
        private const val SECRET_PULLS = 100L
        private const val SECRET_PRESSES = 7
        private const val SECRET_HINTS = 3
        private const val SECRET_PRESS_GAP_MS = 2_000L
        private const val COIN_RUSH_ENTRY = "coin_rush"
    }

    private fun showFragment(fragment: Fragment, selectedItemId: Int) {
        // Tabs are destinations, not history (Praktek 10): close Peta Kampus, Kejar Koin, a Shop detail or Pencapaian first, so
        // Back from a tab never brings them back. This also drops one restored after a rotation or
        // language change.
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        selectTab(selectedItemId)
        val newIndex = tabIds.indexOf(selectedItemId)
        val motion = motionEnabled(this)
        val transaction = supportFragmentManager.beginTransaction().setReorderingAllowed(true)
        // Screens slide in from the side of the tab you moved toward; skipped on the first screen and when motion is off.
        val hasScreen = supportFragmentManager.findFragmentById(R.id.fragmentContainer) != null
        if (motion && hasScreen && currentTabIndex >= 0 && newIndex != currentTabIndex) {
            if (newIndex > currentTabIndex) {
                transaction.setCustomAnimations(R.anim.tab_enter_from_right, R.anim.tab_exit_to_left)
            } else {
                transaction.setCustomAnimations(R.anim.tab_enter_from_left, R.anim.tab_exit_to_right)
            }
        }
        if (motion && newIndex != currentTabIndex && newIndex >= 0) tabIcon(selectedItemId)?.let(::hop)
        currentTabIndex = newIndex
        transaction.replace(R.id.fragmentContainer, fragment).commit()
    }
}

data class GameSnapshot(
    val state: IncrementalGameState,
    val producerCounts: Map<String, Int>,
    val passiveIncomePerSecond: Long,
    val incomeMultiplier: Int,
    val campusLocationStatus: CampusLocationCheck,
    /** Piggy-bank tap multiplier: campus × LEMBUR. */
    val tapMultiplier: Int = incomeMultiplier,
    /** What recurring income pays right now (campus × GAJIAN); the HUD shows it. Stats keep [passiveIncomePerSecond]. */
    val currentIncomePerSecond: Long = passiveIncomePerSecond,
    /** End times of LEMBUR and GAJIAN in millis, 0 when off. */
    val tapBoostUntil: Long = 0L,
    val passiveBoostUntil: Long = 0L
)
