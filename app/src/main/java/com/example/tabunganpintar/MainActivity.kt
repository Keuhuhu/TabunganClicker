package com.example.tabunganpintar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.tabunganpintar.data.GameDatabase
import com.example.tabunganpintar.data.GameRepository
import com.example.tabunganpintar.data.ProducerEntity
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainActivity : AppCompatActivity() {
    private lateinit var repository: GameRepository
    private lateinit var bottomNavigation: BottomNavigationView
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
    val incomeMultiplier: Int
        get() = if (campusLocationStatus is CampusLocationCheck.OnCampus) 2 else 1
    val campusLocationMonitoring: Boolean get() = campusLocationMonitor.isRunning
    val passiveIncomePerSecond: Long
        get() = gameState?.let {
            IncrementalGame.multiplyIncome(IncrementalGame.passiveIncomePerSecond(producerCounts, it), incomeMultiplier)
        } ?: 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        bottomNavigation = findViewById(R.id.bottomNavigation)
        campusLocationMonitor = CampusLocationMonitor(this, ::onCampusLocationStatusChanged)
        repository = GameRepository(GameDatabase.get(this).gameDao())
        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> { showGame(); true }
                R.id.nav_game -> { showShop(); true }
                R.id.nav_history -> { showStats(); true }
                R.id.nav_learn -> { showGambling(); true }
                else -> false
            }
        }
        lifecycleScope.launch {
            val loaded = withContext(databaseDispatcher) {
                Triple(repository.loadIncrementalState(), repository.loadProducers(), System.currentTimeMillis())
            }
            producerCounts = loaded.second.associate { it.producerId to it.count }
            gameState = loaded.first?.let(IncrementalGameState::from)
                ?: IncrementalGameState(lastUpdatedAtMillis = loaded.third)
            val (updated, offlineIncome) = IncrementalGame.accrue(gameState!!, producerCounts, loaded.third)
            gameState = updated
            saveGame()
            gameReady = true
            publishSnapshot()
            if (offlineIncome > 0) {
                android.widget.Toast.makeText(
                    this@MainActivity,
                    "Pendapatan saat offline ${formatMoney(offlineIncome)}",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
            showGame()
        }
    }

    override fun onStart() {
        super.onStart()
        if (GamePreferences.campusBoostEnabled(this)) {
            val fineGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            if (fineGranted) campusLocationMonitor.start()
            else onCampusLocationStatusChanged(CampusLocationCheck.PermissionUnavailable)
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    tick()
                    delay(1_000)
                }
            }
        }
    }

    override fun onStop() {
        if (campusLocationMonitor.isRunning) campusLocationMonitor.stop()
        super.onStop()
    }

    suspend fun tick() {
        val old = gameState ?: return
        val now = System.currentTimeMillis()
        val (updated, income) = IncrementalGame.accrue(old, producerCounts, now, incomeMultiplier)
        if (updated.lastUpdatedAtMillis != old.lastUpdatedAtMillis) {
            gameState = updated
            if (income > 0 && now - lastPersistedStateAtMillis >= STATE_SAVE_INTERVAL_MS) saveStateOnly()
            publishSnapshot()
        }
    }

    suspend fun tapWork() {
        accrueBeforeAction()
        gameState = IncrementalGame.click(gameState ?: return, incomeMultiplier)
        saveStateOnly()
        publishSnapshot()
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

    suspend fun placeBet(stake: Long): GambleResult? {
        accrueBeforeAction()
        val result = IncrementalGame.gamble(
            gameState ?: return null,
            stake,
            incomeMultiplier = incomeMultiplier
        ) ?: return null
        gameState = result.first
        saveStateOnly()
        publishSnapshot()
        return result.second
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
        val previousMultiplier = incomeMultiplier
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
        val old = gameState ?: return
        val (updated, _) = IncrementalGame.accrue(old, producerCounts, System.currentTimeMillis(), incomeMultiplier)
        gameState = updated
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
            campusLocationStatus = campusLocationStatus
        )
    }

    fun showGame() = showFragment(GameFragment(), R.id.nav_home)
    fun showShop() = showFragment(ShopFragment(), R.id.nav_game)
    fun showStats() = showFragment(StatsFragment(), R.id.nav_history)
    fun showGambling() = showFragment(GamblingFragment(), R.id.nav_learn)

    fun bottomNavigationSelect(itemId: Int) {
        bottomNavigation.selectedItemId = itemId
    }

    companion object { private const val STATE_SAVE_INTERVAL_MS = 5_000L }

    private fun showFragment(fragment: androidx.fragment.app.Fragment, selectedItemId: Int) {
        bottomNavigation.visibility = View.VISIBLE
        bottomNavigation.menu.findItem(selectedItemId)?.isChecked = true
        supportFragmentManager.beginTransaction()
            .setReorderingAllowed(true)
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }
}

data class GameSnapshot(
    val state: IncrementalGameState,
    val producerCounts: Map<String, Int>,
    val passiveIncomePerSecond: Long,
    val incomeMultiplier: Int,
    val campusLocationStatus: CampusLocationCheck
)
