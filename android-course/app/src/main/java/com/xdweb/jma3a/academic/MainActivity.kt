package com.xdweb.jma3a.academic

import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.xdweb.jma3a.academic.data.AppearanceMode
import com.xdweb.jma3a.academic.data.OfflineWordContentRepository
import com.xdweb.jma3a.academic.data.SharedPreferencesSettingsRepository
import com.xdweb.jma3a.academic.data.SqliteGameHistoryRepository
import com.xdweb.jma3a.academic.data.SqlitePlayerRepository
import com.xdweb.jma3a.academic.databinding.ActivityMainBinding
import com.xdweb.jma3a.academic.databinding.ScreenGameBinding
import com.xdweb.jma3a.academic.databinding.ScreenHomeBinding
import com.xdweb.jma3a.academic.databinding.ScreenModesBinding
import com.xdweb.jma3a.academic.databinding.ScreenPlayersBinding
import com.xdweb.jma3a.academic.game.RoundPhase
import com.xdweb.jma3a.academic.setup.GameMode
import com.xdweb.jma3a.academic.setup.PartySetup
import com.xdweb.jma3a.academic.ui.GameHaptics
import com.xdweb.jma3a.academic.ui.GameMotionController
import com.xdweb.jma3a.academic.ui.GameSound
import com.xdweb.jma3a.academic.ui.GameSoundManager
import com.xdweb.jma3a.academic.ui.GameplayState
import com.xdweb.jma3a.academic.ui.HapticCue
import com.xdweb.jma3a.academic.ui.HomeRenderer
import com.xdweb.jma3a.academic.ui.ModesAndOptionsRenderer
import com.xdweb.jma3a.academic.ui.PersistenceError
import com.xdweb.jma3a.academic.ui.PlayersRenderer
import com.xdweb.jma3a.academic.ui.RoundRenderer
import com.xdweb.jma3a.academic.ui.SettingsAndHistoryRenderer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    private enum class Screen { HOME, PLAYERS, MODES, OPTIONS, GAME, SETTINGS, HISTORY }

    private lateinit var game: GameplayState
    private lateinit var shell: ActivityMainBinding
    internal lateinit var motion: GameMotionController
        private set
    internal lateinit var sound: GameSoundManager
        private set
    internal lateinit var haptics: GameHaptics
        private set

    private lateinit var homeRenderer: HomeRenderer
    private lateinit var playersRenderer: PlayersRenderer
    private lateinit var modesAndOptionsRenderer: ModesAndOptionsRenderer
    private lateinit var roundRenderer: RoundRenderer
    private lateinit var settingsAndHistoryRenderer: SettingsAndHistoryRenderer

    private val setup = PartySetup()
    private var playersLoaded = false
    private var persistenceErrorJob: Job? = null
    private var screen = Screen.HOME

    private val back = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (screen == Screen.GAME) {
                if (game.session?.activeRound?.state?.phase == RoundPhase.COMPLETE) {
                    game.session?.resetForNewGame()
                    game.session = null
                    sound.play(GameSound.TAP)
                    show(Screen.HOME)
                    return
                }
                MaterialAlertDialogBuilder(this@MainActivity)
                    .setMessage(R.string.leave_round)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.end_round) { _, _ ->
                        motion.cancelAll()
                        game.session?.resetForNewGame()
                        game.session = null
                        sound.play(GameSound.TAP)
                        show(Screen.HOME)
                    }.show()
                return
            }
            sound.play(GameSound.TAP)
            if (screen == Screen.OPTIONS) {
                if (game.step > 0) {
                    game.step--
                    show(Screen.OPTIONS)
                } else {
                    show(Screen.MODES)
                }
                return
            }
            show(
                when (screen) {
                    Screen.MODES -> Screen.PLAYERS
                    Screen.SETTINGS, Screen.HISTORY -> Screen.HOME
                    else -> Screen.HOME
                },
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = ViewModelProvider(this)[GameplayState::class.java]
        if (game.settingsRepository == null) {
            game.settingsRepository = SharedPreferencesSettingsRepository(applicationContext)
            game.playerRepository = SqlitePlayerRepository(applicationContext)
            game.historyRepository = SqliteGameHistoryRepository(applicationContext)
        }
        val settingsRepo = checkNotNull(game.settingsRepository)
        motion = GameMotionController()
        sound = GameSoundManager(applicationContext, settingsRepo)
        haptics = GameHaptics(settingsRepo)

        homeRenderer = HomeRenderer(this, motion, sound, haptics)
        playersRenderer = PlayersRenderer(this, motion, sound, haptics)
        modesAndOptionsRenderer = ModesAndOptionsRenderer(this, motion, sound, haptics)
        roundRenderer = RoundRenderer(this, motion, sound, haptics)
        settingsAndHistoryRenderer = SettingsAndHistoryRenderer(this, motion, sound, haptics)

        applySavedSettings()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        shell = ActivityMainBinding.inflate(layoutInflater)
        setContentView(shell.root)

        val lightTheme = resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, shell.root).isAppearanceLightStatusBars = false
        WindowCompat.getInsetsController(window, shell.root).isAppearanceLightNavigationBars = lightTheme

        ViewCompat.setOnApplyWindowInsetsListener(shell.root) { view, insets ->
            val edges = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime(),
            )
            view.setPadding(edges.left, edges.top, edges.right, edges.bottom)
            WindowInsetsCompat.CONSUMED
        }

        shell.toolbar.setNavigationOnClickListener {
            haptics.perform(shell.toolbar, HapticCue.SELECT)
            onBackPressedDispatcher.onBackPressed()
        }
        onBackPressedDispatcher.addCallback(this, back)

        savedInstanceState?.let { state ->
            state.getStringArrayList("players")?.forEach { setup.add(it) }
            GameMode.entries.find { it.name == state.getString("mode") }?.let(setup::select)
            setup.setMrWhite(state.getBoolean("mrWhite"))
            screen = Screen.entries.find { it.name == state.getString("screen") } ?: Screen.HOME
        }

        playersLoaded = savedInstanceState != null && game.rosterHydrated
        val restoredRosterIsAuthoritative = savedInstanceState?.getBoolean("rosterHydrated", false) == true
        if (restoredRosterIsAuthoritative && !game.rosterHydrated) {
            game.rosterHydrated = true
            playersLoaded = true
        }

        loadCoreAndPlayers()
        if (restoredRosterIsAuthoritative) persistRoster()

        if (screen == Screen.GAME && game.session?.activeRound == null) {
            screen = Screen.HOME
            Toast.makeText(this, R.string.recovery, Toast.LENGTH_LONG).show()
        }
        val initialScreen = if (screen == Screen.MODES && !setup.ready) Screen.PLAYERS else screen
        show(initialScreen, animate = false)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList("players", ArrayList(setup.players))
        outState.putString("screen", screen.name)
        outState.putString("mode", setup.mode.name)
        outState.putBoolean("mrWhite", setup.includeMrWhite)
        outState.putBoolean("rosterHydrated", game.rosterHydrated)
    }

    override fun onStart() {
        super.onStart()
        observePersistenceErrors()
        if (screen == Screen.GAME) show(Screen.GAME, animate = false)
    }

    override fun onPause() {
        motion.cancelAll()
        if (::shell.isInitialized) {
            shell.confettiOverlay.stop()
            if (screen == Screen.GAME && game.session?.activeRound?.state?.phase == RoundPhase.REVEAL) {
                val mounted = shell.content.getChildAt(0)
                if (mounted != null) {
                    val gameBinding = ScreenGameBinding.bind(mounted)
                    roundRenderer.applyConcealedRevealAppearance(gameBinding)
                }
            }
        }
        super.onPause()
    }

    override fun onStop() {
        motion.cancelAll()
        if (::shell.isInitialized) {
            shell.confettiOverlay.stop()
            if (screen == Screen.GAME) {
                shell.content.removeAllViews()
            }
        }
        persistenceErrorJob?.cancel()
        persistenceErrorJob = null
        super.onStop()
    }

    override fun onDestroy() {
        if (::motion.isInitialized) motion.cancelAll()
        if (::sound.isInitialized) sound.release()
        super.onDestroy()
    }

    internal fun shouldSecureWindow(): Boolean {
        if (screen != Screen.GAME) return false
        val phase = game.session?.activeRound?.state?.phase ?: return false
        return phase != RoundPhase.COMPLETE
    }

    internal fun replaceMotionControllerForTest(testMotion: GameMotionController) {
        motion.cancelAll()
        motion = testMotion
        homeRenderer = HomeRenderer(this, motion, sound, haptics)
        playersRenderer = PlayersRenderer(this, motion, sound, haptics)
        modesAndOptionsRenderer = ModesAndOptionsRenderer(this, motion, sound, haptics)
        roundRenderer = RoundRenderer(this, motion, sound, haptics)
        settingsAndHistoryRenderer = SettingsAndHistoryRenderer(this, motion, sound, haptics)
        if (screen == Screen.GAME) show(Screen.GAME, animate = false)
    }

    private fun updateWindowPrivacy() {
        if (shouldSecureWindow()) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun applySavedSettings() {
        val settings = checkNotNull(game.settingsRepository).getSettings()
        val mode = when (settings.appearance) {
            AppearanceMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            AppearanceMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            AppearanceMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
        }
        if (AppCompatDelegate.getDefaultNightMode() != mode) AppCompatDelegate.setDefaultNightMode(mode)
        val currentLocales = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (currentLocales != settings.language.code) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(settings.language.code))
        }
    }

    private fun observePersistenceErrors() {
        if (persistenceErrorJob?.isActive == true) return
        persistenceErrorJob = lifecycleScope.launch {
            game.persistenceErrorsFlow().collect { error ->
                val message = when (error) {
                    PersistenceError.PLAYER_ROSTER -> R.string.player_save_error
                    PersistenceError.GAME_HISTORY -> R.string.history_save_error
                }
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun loadCoreAndPlayers(retryContent: Boolean = false) {
        val appContext = applicationContext
        game.loadContentIfNeeded(retryContent) {
            withContext(Dispatchers.IO) {
                OfflineWordContentRepository.fromAssets(appContext)
            }
        }?.let { contentJob ->
            lifecycleScope.launch {
                contentJob.join()
                game.contentLoadError?.let { message ->
                    Toast.makeText(
                        this@MainActivity,
                        getString(R.string.content_load_error, message),
                        Toast.LENGTH_LONG,
                    ).show()
                }
                if (screen == Screen.OPTIONS) show(Screen.OPTIONS, animate = false)
            }
        }
        if (!game.rosterHydrated) {
            lifecycleScope.launch {
                try {
                    val savedPlayers = checkNotNull(game.playerRepository).loadPlayers()
                    if (setup.players.isEmpty()) savedPlayers.forEach(setup::add)
                    game.rosterHydrated = true
                    playersLoaded = true
                    if (screen == Screen.PLAYERS) show(Screen.PLAYERS, animate = false)
                    else if (screen == Screen.HOME) show(Screen.HOME, animate = false)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    Toast.makeText(this@MainActivity, getString(R.string.player_load_error), Toast.LENGTH_LONG).show()
                    game.rosterLoadFailed = true
                    playersLoaded = true
                    if (screen == Screen.PLAYERS) show(Screen.PLAYERS, animate = false)
                }
            }
        } else {
            playersLoaded = true
        }
    }

    private fun persistRoster() {
        if (!game.rosterHydrated) return
        game.persistRoster(setup.players)
    }

    private fun show(next: Screen, animate: Boolean = true) {
        val previousScreen = screen
        screen = next
        back.isEnabled = next != Screen.HOME
        shell.toolbar.title = if (next == Screen.HOME) "" else getString(R.string.app_name)
        shell.toolbar.navigationIcon = if (back.isEnabled) {
            AppCompatResources.getDrawable(this, R.drawable.ic_back)
        } else {
            null
        }
        shell.toolbar.navigationContentDescription = if (back.isEnabled) getString(R.string.back) else null
        shell.toolbar.logo = if (next == Screen.HOME) {
            AppCompatResources.getDrawable(this, R.drawable.brand_mark)
        } else {
            null
        }

        if (next != Screen.GAME) {
            shell.confettiOverlay.stop()
        }
        updateWindowPrivacy()

        motion.cancelScreenTransition()
        shell.content.removeAllViews()

        val rootView = when (next) {
            Screen.HOME -> {
                val binding = ScreenHomeBinding.inflate(layoutInflater, shell.content, true)
                homeRenderer.bind(
                    binding = binding,
                    savedPlayerCount = setup.players.size,
                    onPlay = { show(Screen.PLAYERS) },
                    onOpenSettings = { show(Screen.SETTINGS) },
                    onOpenHistory = {
                        game.historyLoaded = false
                        show(Screen.HISTORY)
                    },
                )
                binding.root
            }
            Screen.PLAYERS -> {
                val binding = ScreenPlayersBinding.inflate(layoutInflater, shell.content, true)
                playersRenderer.bind(
                    binding = binding,
                    setup = setup,
                    playersLoaded = playersLoaded,
                    onRosterChanged = ::persistRoster,
                    onContinueToModes = {
                        WindowCompat.getInsetsController(window, binding.root).hide(WindowInsetsCompat.Type.ime())
                        show(Screen.MODES)
                    },
                )
                binding.root
            }
            Screen.MODES -> {
                val binding = ScreenModesBinding.inflate(layoutInflater, shell.content, true)
                modesAndOptionsRenderer.bindModes(
                    binding = binding,
                    setup = setup,
                    onContinueToOptions = {
                        game.step = 0
                        show(Screen.OPTIONS)
                    },
                )
                binding.root
            }
            Screen.OPTIONS -> {
                val binding = ScreenGameBinding.inflate(layoutInflater, shell.content, true)
                modesAndOptionsRenderer.bindOptions(
                    binding = binding,
                    game = game,
                    setup = setup,
                    language = activeLanguage(),
                    onRefreshStep = { show(Screen.OPTIONS, animate = false) },
                    onRetryContent = {
                        game.contentLoadError = null
                        loadCoreAndPlayers(retryContent = true)
                        show(Screen.OPTIONS, animate = false)
                    },
                    onStartRound = { startRound(binding) },
                )
                binding.root
            }
            Screen.GAME -> {
                val binding = ScreenGameBinding.inflate(layoutInflater, shell.content, true)
                roundRenderer.bind(
                    binding = binding,
                    game = game,
                    window = window,
                    confettiOverlay = shell.confettiOverlay,
                    language = activeLanguage(),
                    onRenderGame = { show(Screen.GAME, animate = true) },
                    onNewGame = {
                        game.session?.resetForNewGame()
                        game.session = null
                        show(Screen.PLAYERS)
                    },
                    onBackToHome = {
                        game.session?.resetForNewGame()
                        game.session = null
                        show(Screen.HOME)
                    },
                )
                binding.root
            }
            Screen.SETTINGS -> {
                val binding = ScreenGameBinding.inflate(layoutInflater, shell.content, true)
                settingsAndHistoryRenderer.bindSettings(binding, game)
                binding.root
            }
            Screen.HISTORY -> {
                val binding = ScreenGameBinding.inflate(layoutInflater, shell.content, true)
                bindHistoryScreen(binding)
                binding.root
            }
        }

        if (animate && previousScreen != next) {
            val direction = if (next.ordinal >= previousScreen.ordinal) 1 else -1
            motion.animateScreenEntrance(rootView, direction)
        }
    }

    private fun startRound(binding: ScreenGameBinding) {
        val bridge = game.bridge
        if (bridge == null) {
            binding.gameText.setText(R.string.content_loading)
            return
        }
        try {
            val started = bridge.startSession(
                setup = setup.snapshot(),
                playStyle = game.options.playStyle,
                selectedCategories = game.options.selectedCategories,
                outsiderCount = game.options.outsiderCount,
            )
            game.session = started.session
            show(Screen.GAME)
        } catch (error: IllegalArgumentException) {
            haptics.perform(binding.gameAction, HapticCue.REJECT)
            binding.gameText.text = getString(R.string.unavailable) + "\n" + error.message.orEmpty()
        }
    }

    private fun bindHistoryScreen(binding: ScreenGameBinding) {
        settingsAndHistoryRenderer.bindHistoryLoading(
            binding = binding,
            hasCachedEntries = game.historyEntries.isNotEmpty(),
            onBackToHome = { show(Screen.HOME) },
        )
        if (game.historyLoaded) {
            settingsAndHistoryRenderer.bindHistoryEntries(binding, game, activeLanguage())
            return
        }
        game.historyLoaded = true
        lifecycleScope.launch {
            try {
                game.awaitHistoryWrite()
                game.historyEntries = checkNotNull(game.historyRepository).listNewestFirst()
                if (screen == Screen.HISTORY) {
                    val refreshed = ScreenGameBinding.bind(shell.content.getChildAt(0))
                    settingsAndHistoryRenderer.bindHistoryEntries(refreshed, game, activeLanguage())
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                game.historyLoaded = false
                if (screen == Screen.HISTORY) binding.gameText.setText(R.string.history_load_error)
            }
        }
    }

    private fun activeLanguage(): String =
        game.bridge?.activeLanguageCode() ?: game.settingsRepository?.getLanguage()?.code ?: "ar"
}
