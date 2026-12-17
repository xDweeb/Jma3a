package com.xdweb.jma3a.academic

import com.xdweb.jma3a.academic.game.*
import com.xdweb.jma3a.academic.databinding.ScreenGameBinding
import android.content.res.Configuration
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import com.xdweb.jma3a.academic.databinding.ActivityMainBinding
import com.xdweb.jma3a.academic.databinding.ScreenHomeBinding
import com.xdweb.jma3a.academic.databinding.ScreenModesBinding
import com.xdweb.jma3a.academic.databinding.ScreenPlayersBinding
import com.xdweb.jma3a.academic.setup.GameMode
import com.xdweb.jma3a.academic.setup.NameError
import com.xdweb.jma3a.academic.setup.PartySetup
import com.xdweb.jma3a.academic.ui.PlayerAdapter
import com.xdweb.jma3a.academic.data.AppearanceMode
import com.xdweb.jma3a.academic.data.AppLanguage
import com.xdweb.jma3a.academic.data.GameHistoryEntry
import com.xdweb.jma3a.academic.data.OfflineWordContentRepository
import com.xdweb.jma3a.academic.data.SharedPreferencesSettingsRepository
import com.xdweb.jma3a.academic.data.SqliteGameHistoryRepository
import com.xdweb.jma3a.academic.data.SqlitePlayerRepository
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    private enum class Screen { HOME, PLAYERS, MODES, OPTIONS, GAME, SETTINGS, HISTORY }
    private lateinit var game: com.xdweb.jma3a.academic.ui.GameplayState

    private lateinit var shell: ActivityMainBinding
    private val setup = PartySetup()
    private var playersLoaded = false
    private var persistenceErrorJob: Job? = null
    private var screen = Screen.HOME
    private val back = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (screen == Screen.GAME) {
                com.google.android.material.dialog.MaterialAlertDialogBuilder(this@MainActivity)
                    .setMessage(R.string.leave_round)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.end_round) { _, _ ->
                        game.session?.resetForNewGame()
                        game.session = null
                        show(Screen.HOME)
                    }.show()
                return
            }
            if (screen == Screen.OPTIONS) {
                if (game.step > 0) { game.step--; show(Screen.OPTIONS) }
                else show(Screen.MODES)
                return
            }
            show(when (screen) {
                Screen.MODES -> Screen.PLAYERS
                Screen.SETTINGS, Screen.HISTORY -> Screen.HOME
                else -> Screen.HOME
            })
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = androidx.lifecycle.ViewModelProvider(this)[com.xdweb.jma3a.academic.ui.GameplayState::class.java]
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        if (game.settingsRepository == null) {
            game.settingsRepository = SharedPreferencesSettingsRepository(applicationContext)
            game.playerRepository = SqlitePlayerRepository(applicationContext)
            game.historyRepository = SqliteGameHistoryRepository(applicationContext)
        }
        applySavedSettings()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        shell = ActivityMainBinding.inflate(layoutInflater)
        setContentView(shell.root)
        val lightTheme = resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, shell.root).isAppearanceLightStatusBars = false
        WindowCompat.getInsetsController(window, shell.root).isAppearanceLightNavigationBars = lightTheme
        ViewCompat.setOnApplyWindowInsetsListener(shell.root) { view, insets ->
            val edges = insets.getInsets(WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            view.setPadding(edges.left, edges.top, edges.right, edges.bottom)
            WindowInsetsCompat.CONSUMED
        }
        shell.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        onBackPressedDispatcher.addCallback(this, back)
        savedInstanceState?.let { state ->
            state.getStringArrayList("players")?.forEach { setup.add(it) }
            GameMode.entries.find { it.name == state.getString("mode") }?.let(setup::select)
            setup.setMrWhite(state.getBoolean("mrWhite"))
            screen = Screen.entries.find { it.name == state.getString("screen") } ?: Screen.HOME
        }
        playersLoaded = savedInstanceState != null && game.rosterHydrated
        val restoredRosterIsAuthoritative =
            savedInstanceState?.getBoolean("rosterHydrated", false) == true
        if (restoredRosterIsAuthoritative && !game.rosterHydrated) {
            game.rosterHydrated = true
            playersLoaded = true
        }
        loadCoreAndPlayers()
        if (restoredRosterIsAuthoritative) persistRoster()
        if (screen == Screen.GAME && game.session?.activeRound == null) {
            screen = Screen.HOME
            android.widget.Toast.makeText(this, R.string.recovery, android.widget.Toast.LENGTH_LONG).show()
        }
        show(if (screen == Screen.MODES && !setup.ready) Screen.PLAYERS else screen)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList("players", ArrayList(setup.players))
        outState.putString("screen", screen.name)
        outState.putString("mode", setup.mode.name)
        outState.putBoolean("mrWhite", setup.includeMrWhite)
        outState.putBoolean("rosterHydrated", game.rosterHydrated)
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
                    com.xdweb.jma3a.academic.ui.PersistenceError.PLAYER_ROSTER ->
                        R.string.player_save_error
                    com.xdweb.jma3a.academic.ui.PersistenceError.GAME_HISTORY ->
                        R.string.history_save_error
                }
                android.widget.Toast.makeText(this@MainActivity, message, android.widget.Toast.LENGTH_LONG).show()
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
                    android.widget.Toast.makeText(
                        this@MainActivity,
                        getString(R.string.content_load_error, message),
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                }
                if (screen == Screen.OPTIONS) show(Screen.OPTIONS)
            }
        }
        if (!game.rosterHydrated) {
            lifecycleScope.launch {
                try {
                    val savedPlayers = checkNotNull(game.playerRepository).loadPlayers()
                    if (setup.players.isEmpty()) savedPlayers.forEach(setup::add)
                    game.rosterHydrated = true
                    playersLoaded = true
                    if (screen == Screen.PLAYERS) show(Screen.PLAYERS)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    android.widget.Toast.makeText(
                        this@MainActivity,
                        getString(R.string.player_load_error),
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                    game.rosterLoadFailed = true
                    playersLoaded = true
                    if (screen == Screen.PLAYERS) show(Screen.PLAYERS)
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

    private fun show(next: Screen) {
        screen = next
        back.isEnabled = next != Screen.HOME
        shell.toolbar.title = if (next == Screen.HOME) "" else getString(R.string.app_name)
        shell.toolbar.navigationIcon = if (back.isEnabled) {
            AppCompatResources.getDrawable(this, R.drawable.ic_back)
        } else null
        shell.toolbar.navigationContentDescription = if (back.isEnabled) getString(R.string.back) else null
        shell.toolbar.logo = if (next == Screen.HOME) {
            AppCompatResources.getDrawable(this, R.drawable.brand_mark)
        } else null
        shell.content.removeAllViews()
        when (next) {
            Screen.OPTIONS -> renderOptions()
            Screen.GAME -> renderGame()
            Screen.SETTINGS -> renderSettings()
            Screen.HISTORY -> renderHistory()
            Screen.HOME -> {
                val home = ScreenHomeBinding.inflate(layoutInflater, shell.content, true)
                home.play.setOnClickListener { show(Screen.PLAYERS) }
                home.settingsButton.setOnClickListener { show(Screen.SETTINGS) }
                home.historyButton.setOnClickListener {
                    game.historyLoaded = false
                    show(Screen.HISTORY)
                }
            }
            Screen.PLAYERS -> bindPlayers(ScreenPlayersBinding.inflate(layoutInflater, shell.content, true))
            Screen.MODES -> bindModes(ScreenModesBinding.inflate(layoutInflater, shell.content, true))
        }
    }

    private fun bindPlayers(view: ScreenPlayersBinding) = with(view) {
        lateinit var adapter: PlayerAdapter
        fun refresh() {
            val names = setup.players
            adapter.submitList(names)
            count.text = getString(R.string.roster, names.size)
            chooseMode.isEnabled = playersLoaded && setup.ready
            add.isEnabled = playersLoaded
            nameInput.isEnabled = playersLoaded
        }
        adapter = PlayerAdapter { name ->
            setup.remove(name)
            refresh()
            persistRoster()
        }
        playerList.layoutManager = LinearLayoutManager(this@MainActivity)
        playerList.adapter = adapter
        refresh()
        fun addName() {
            nameField.error = when (setup.add(nameInput.text.toString())) {
                NameError.EMPTY -> getString(R.string.empty)
                NameError.DUPLICATE -> getString(R.string.duplicate)
                null -> {
                    nameInput.text?.clear()
                    refresh()
                    persistRoster()
                    null
                }
            }
        }
        nameInput.doAfterTextChanged { nameField.error = null }
        add.setOnClickListener { addName() }
        nameInput.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) {
                addName()
                true
            } else false
        }
        chooseMode.setOnClickListener {
            WindowCompat.getInsetsController(window, root).hide(WindowInsetsCompat.Type.ime())
            show(Screen.MODES)
        }
    }

    private fun bindModes(view: ScreenModesBinding) = with(view) {
        fun refreshOption() {
            option.isVisible = setup.mode == GameMode.UNDERCOVER
            mrWhite.isEnabled = setup.canIncludeMrWhite
            mrWhite.isChecked = setup.includeMrWhite
        }
        modeGroup.check(if (setup.mode == GameMode.CLASSIC) R.id.classic else R.id.undercover)
        refreshOption()
        modeGroup.setOnCheckedChangeListener { _, id ->
            setup.select(if (id == R.id.undercover) GameMode.UNDERCOVER else GameMode.CLASSIC)
            refreshOption()
        }
        val start = com.google.android.material.button.MaterialButton(this@MainActivity)
        start.layoutParams = android.widget.LinearLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
            topMargin = dp(20)
        }
        start.setText(R.string.continue_game)
        start.minHeight = dp(56)
        start.cornerRadius = dp(24)
        start.setTextColor(getColor(R.color.on_secondary))
        start.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(R.color.secondary))
        (root.getChildAt(0) as android.view.ViewGroup).addView(start)
        start.setOnClickListener { game.step = 0; show(Screen.OPTIONS) }
        mrWhite.setOnCheckedChangeListener { _, enabled -> setup.setMrWhite(enabled) }
    }


    private fun renderOptions() {
        val view = ScreenGameBinding.inflate(layoutInflater, shell.content, true)
        with(view) {
            guess.isVisible = false
            gameSecondary.isVisible = false
            gameHub.isVisible = false
            gameArt.isVisible = false
            gameProgress.isVisible = true
            gameProgress.progress = game.step + 1
            gameTitle.text = getString(R.string.setup_step, game.step + 1)
            if (game.step == 1) {
                root.post { root.scrollTo(0, game.optionsScrollY) }
            }
            fun choice(label: String, checked: Boolean, enabled: Boolean = true, change: () -> Unit) {
                val item = com.google.android.material.checkbox.MaterialCheckBox(this@MainActivity)
                item.text = label
                item.isChecked = checked
                item.isEnabled = enabled
                item.minHeight = dp(58)
                item.textSize = 16f
                item.setPadding(dp(16), dp(10), dp(16), dp(10))
                item.buttonTintList = android.content.res.ColorStateList.valueOf(getColor(R.color.primary))
                item.setBackgroundResource(R.drawable.bg_choice_card)
                item.layoutParams = android.widget.RadioGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = dp(8)
                }
                item.setOnClickListener {
                    if (game.step == 1) game.optionsScrollY = root.scrollY
                    change()
                    show(Screen.OPTIONS)
                }
                targets.addView(item)
            }
            when (game.step) {
                0 -> {
                    gameText.setText(R.string.discussion_style)
                    choice(getString(R.string.questions), game.options.playStyle == PlayStyle.QUESTIONS) {
                        game.options = game.options.copy(playStyle = PlayStyle.QUESTIONS)
                    }
                    choice(getString(R.string.one_word), game.options.playStyle == PlayStyle.ONE_WORD) {
                        game.options = game.options.copy(playStyle = PlayStyle.ONE_WORD)
                    }
                }
                1 -> {
                    gameText.setText(R.string.categories_label)
                    val content = game.contentRepository
                    val categoryIds = content?.getCategories()?.map { it.id }.orEmpty()
                    val selectedAll = game.options.selectedCategories.isEmpty() ||
                        game.options.selectedCategories.contains("global")
                    val allCategory = content?.getAllCategory()
                    val allLabel = allCategory?.let {
                        "${it.emoji} ${it.labelFor(activeLanguage())}"
                    } ?: getString(R.string.all_categories)
                    choice(allLabel, selectedAll) {
                        game.options = game.options.copy(selectedCategories = emptySet())
                    }
                    for (categoryId in categoryIds) {
                        val category = checkNotNull(content).getCategory(categoryId)
                        val label = "${category.emoji} ${category.labelFor(activeLanguage())}"
                        choice(label, categoryId in game.options.selectedCategories) {
                            val selected = game.options.selectedCategories
                            game.options = game.options.copy(selectedCategories =
                                if (categoryId in selected) selected - categoryId else selected + categoryId)
                        }
                    }
                }
                2 -> {
                    if (setup.includeMrWhite || setup.players.size < 6)
                        game.options = game.options.copy(outsiderCount = 1)
                    gameText.setText(R.string.outsider_count)
                    choice(getString(R.string.outsider_summary, 1), game.options.outsiderCount == 1) {
                        game.options = game.options.copy(outsiderCount = 1)
                    }
                    choice(getString(R.string.outsider_summary, 2), game.options.outsiderCount == 2,
                        setup.players.size >= 6 && !setup.includeMrWhite) {
                        game.options = game.options.copy(outsiderCount = 2)
                    }
                }
                3 -> {
                    val categorySummary = if (game.options.selectedCategories.isEmpty()) {
                        game.contentRepository?.getAllCategory()?.let {
                            "${it.emoji} ${it.labelFor(activeLanguage())}"
                        } ?: getString(R.string.all_categories)
                    } else {
                        game.options.selectedCategories.joinToString(", ") { categoryId ->
                            val category = checkNotNull(game.contentRepository).getCategory(categoryId)
                            "${category.emoji} ${category.labelFor(activeLanguage())}"
                        }
                    }
                    gameText.text = getString(R.string.roster, setup.players.size) + "\n" +
                        getString(if (setup.mode == GameMode.CLASSIC) R.string.classic else R.string.undercover) +
                        (if (setup.includeMrWhite) " + " + getString(R.string.mr_white) else "") +
                        "\n" + getString(if (game.options.playStyle == PlayStyle.QUESTIONS) R.string.questions else R.string.one_word) +
                        "\n" + categorySummary +
                        "\n" + getString(R.string.outsider_summary, game.options.outsiderCount) +
                        "\n\n" + getString(
                            if (game.contentRepository != null) R.string.content_ready
                            else R.string.content_loading,
                        )
                }
            }
            game.contentLoadError?.let { message ->
                gameText.text = getString(R.string.content_load_error, message)
                gameSecondary.isVisible = true
                gameSecondary.setText(R.string.retry)
                gameSecondary.setOnClickListener {
                    game.contentLoadError = null
                    loadCoreAndPlayers(retryContent = true)
                    show(Screen.OPTIONS)
                }
            }
            gameAction.setText(if (game.step == 3) R.string.start_round else R.string.continue_game)
            gameAction.isEnabled = game.step < 3 || game.bridge != null
            gameAction.setOnClickListener {
                if (game.step < 3) { game.step++; show(Screen.OPTIONS) }
                else {
                    val bridge = game.bridge
                    if (bridge == null) {
                        gameText.setText(R.string.content_loading)
                    } else {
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
                            gameText.text = getString(R.string.unavailable) + "\n" + error.message.orEmpty()
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        persistenceErrorJob?.cancel()
        persistenceErrorJob = null
        super.onStop()
        if (screen == Screen.GAME) {
            shell.content.removeAllViews()
        }
    }

    override fun onStart() {
        super.onStart()
        observePersistenceErrors()
        if (screen == Screen.GAME) show(Screen.GAME)
    }

    private fun renderGame() {
        val session = game.session ?: return
        val round = session.activeRound ?: return
        val state = round.state
        val language = activeLanguage()
        val view = ScreenGameBinding.inflate(layoutInflater, shell.content, true)
        with(view) {
            guess.isVisible = false
            gameSecondary.isVisible = false
            gameHub.isVisible = false
            gameProgress.isVisible = false
            gameArt.isVisible = false
            gameCard.setCardBackgroundColor(getColor(R.color.card))
            gameCard.strokeColor = getColor(R.color.outline)
            gameText.setTextColor(getColor(R.color.ink))
            gameText.textSize = 18f
            gameTitle.setTextColor(getColor(R.color.ink))
            fun action(label: Int, callback: () -> Unit) {
                gameAction.setText(label)
                gameAction.setOnClickListener {
                    gameAction.isEnabled = false
                    callback()
                }
            }
            when (state.phase) {
                RoundPhase.REVEAL -> {
                    gameTitle.text = getString(R.string.pass_phone, state.currentPlayer)
                    gameText.setText(R.string.reveal_prompt)
                    gameText.textSize = 21f
                    gameText.setTextColor(getColor(R.color.on_primary))
                    gameCard.setCardBackgroundColor(getColor(R.color.primary))
                    gameCard.strokeColor = getColor(R.color.primary)
                    gameArt.isVisible = true
                    action(R.string.reveal_secret) {
                        val reveal = round.showCurrentReveal(language)
                        gameText.text = reveal.word ?: getString(
                            if (reveal.role == RevealedRole.MR_WHITE) R.string.white_message
                            else R.string.outsider_message)
                        gameAction.isEnabled = true
                        action(R.string.hide_next) { round.advanceReveal(); show(Screen.GAME) }
                    }
                }
                RoundPhase.DISCUSSION -> {
                    gameTitle.setText(R.string.discussion_title)
                    val pair = state.questionPair
                    gameText.text = if (pair != null) {
                        getString(R.string.discussion_prompt) + "\n\n" + pair.asker + "  →  " + pair.target
                    } else {
                        getString(R.string.discussion_prompt) + "\n\n" +
                            getString(R.string.hint_order) + "\n\n" + state.players.joinToString("\n")
                    }
                    gameArt.isVisible = true
                    if (pair != null) {
                        gameSecondary.isVisible = true
                        gameSecondary.setText(R.string.next_question)
                        gameSecondary.setOnClickListener { round.nextQuestionPair(); show(Screen.GAME) }
                    }
                    action(R.string.start_voting) { round.beginVoting(); show(Screen.GAME) }
                }
                RoundPhase.VOTING -> {
                    val voter = state.nextVoter!!
                    gameTitle.text = getString(R.string.pass_phone, voter)
                    gameText.setText(R.string.vote_prompt)
                    action(R.string.ready_vote) {
                        var selected: String? = null
                        for (player in state.players.filter { it != voter }) {
                            val choice = com.google.android.material.radiobutton.MaterialRadioButton(this@MainActivity)
                            choice.id = android.view.View.generateViewId()
                            choice.text = player
                            choice.minHeight = dp(60)
                            choice.textSize = 17f
                            choice.setPadding(dp(16), dp(10), dp(16), dp(10))
                            choice.buttonTintList =
                                android.content.res.ColorStateList.valueOf(getColor(R.color.primary))
                            choice.setBackgroundResource(R.drawable.bg_choice_card)
                            choice.layoutParams = android.widget.RadioGroup.LayoutParams(
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                            ).apply {
                                bottomMargin = dp(8)
                            }
                            choice.setOnCheckedChangeListener { _, checked ->
                                if (checked) { selected = player; gameAction.isEnabled = true }
                            }
                            targets.addView(choice)
                        }
                        action(R.string.confirm_vote) {
                            round.submitVote(voter, requireNotNull(selected)); show(Screen.GAME)
                        }
                    }
                }
                RoundPhase.MR_WHITE_GUESS -> {
                    gameTitle.text = state.guessingPlayer
                    gameText.setText(R.string.white_message)
                    gameText.setTextColor(getColor(R.color.on_tertiary))
                    gameCard.setCardBackgroundColor(getColor(R.color.tertiary))
                    gameCard.strokeColor = getColor(R.color.tertiary)
                    gameArt.isVisible = true
                    guess.isVisible = true
                    gameAction.isEnabled = false
                    guess.doAfterTextChanged { gameAction.isEnabled = !it.isNullOrBlank() }
                    action(R.string.confirm_guess) {
                        round.submitMrWhiteGuess(guess.text.toString(), language)
                        WindowCompat.getInsetsController(window, root).hide(WindowInsetsCompat.Type.ime())
                        show(Screen.GAME)
                    }
                }
                RoundPhase.COMPLETE -> {
                    game.recordCompletedRound(round)
                    val result = state.outcome!!
                    val resultSurface = when (result.winner) {
                        WinningSide.GROUP -> R.color.primary
                        WinningSide.HIDDEN -> R.color.tertiary
                        null -> R.color.secondary
                    }
                    gameCard.setCardBackgroundColor(getColor(resultSurface))
                    gameCard.strokeColor = getColor(resultSurface)
                    val resultText = when (result.winner) {
                        WinningSide.GROUP -> R.color.on_primary
                        WinningSide.HIDDEN -> R.color.on_tertiary
                        null -> R.color.on_secondary
                    }
                    gameText.setTextColor(getColor(resultText))
                    gameArt.isVisible = true
                    gameTitle.setText(when (result.winner) {
                        WinningSide.GROUP -> R.string.group_win
                        WinningSide.HIDDEN -> R.string.hidden_win
                        null -> R.string.tie_result
                    })
                    val reason = when (result.reason) {
                        ResultReason.CAUGHT_CLASSIC -> R.string.caught_classic
                        ResultReason.CAUGHT_UNDERCOVER -> R.string.caught_undercover
                        ResultReason.WRONG_VOTE -> R.string.wrong_vote
                        ResultReason.TIE -> R.string.tie
                        ResultReason.MR_WHITE_CORRECT -> R.string.mr_white_correct
                        ResultReason.MR_WHITE_WRONG -> R.string.mr_white_wrong
                    }
                    val words = round.resultWords(language)
                    gameText.text = getString(reason) + "\n\n" +
                        getString(R.string.result_words) + "\n" +
                        listOfNotNull(words.first, words.second).joinToString("  /  ") +
                        "\n\n" + getString(R.string.score_line, session.score.group, session.score.hidden)
                    targets.removeAllViews()
                    result.roles.entries.sortedBy { state.players.indexOf(it.key) }.forEach { (player, role) ->
                        val label = when (role) {
                            RevealedRole.CIVILIAN -> R.string.civilian
                            RevealedRole.OUTSIDER -> R.string.outsider
                            RevealedRole.UNDERCOVER -> R.string.undercover_role
                            RevealedRole.MR_WHITE -> R.string.mr_white_role
                        }
                        val row = android.widget.TextView(this@MainActivity).apply {
                            text = getString(
                                R.string.result_player_line,
                                player,
                                getString(label),
                                result.voteTotals.getValue(player),
                            )
                            textSize = 16f
                            setTextColor(getColor(R.color.ink))
                            setPadding(dp(16), dp(14), dp(16), dp(14))
                            setBackgroundResource(R.drawable.bg_choice_card)
                        }
                        targets.addView(
                            row,
                            android.widget.RadioGroup.LayoutParams(
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                            ).apply {
                                bottomMargin = dp(8)
                            },
                        )
                    }
                    action(R.string.replay) {
                        try {
                            checkNotNull(game.bridge).replayRound(session)
                            show(Screen.GAME)
                        } catch (error: Exception) {
                            gameAction.isEnabled = true
                            gameText.text = getString(R.string.unavailable) + "\n" + error.message.orEmpty()
                        }
                    }
                    gameSecondary.isVisible = true
                    gameSecondary.setText(R.string.new_game)
                    gameSecondary.setOnClickListener {
                        session.resetForNewGame(); game.session = null; show(Screen.PLAYERS)
                    }
                    gameHub.isVisible = true
                    gameHub.setText(R.string.back_to_home)
                    gameHub.setOnClickListener {
                        session.resetForNewGame(); game.session = null; show(Screen.HOME)
                    }
                }
            }
        }
    }

    private fun activeLanguage(): String =
        game.bridge?.activeLanguageCode() ?: game.settingsRepository?.getLanguage()?.code ?: "ar"

    private fun renderSettings() {
        val view = ScreenGameBinding.inflate(layoutInflater, shell.content, true)
        with(view) {
            gameTitle.setText(R.string.settings)
            gameText.setText(R.string.settings_description)
            guess.isVisible = false
            gameSecondary.isVisible = false
            gameHub.isVisible = false
            gameAction.isVisible = false
            gameProgress.isVisible = false
            gameArt.isVisible = false
            targets.removeAllViews()
            val settings = checkNotNull(game.settingsRepository)
            val currentLanguage = settings.getLanguage()
            val languageLabels = mapOf(
                AppLanguage.AR to "العربية",
                AppLanguage.FR to "Français",
                AppLanguage.EN to "English",
                AppLanguage.IT to "Italiano",
            )
            fun section(title: String): android.widget.RadioGroup {
                val heading = android.widget.TextView(this@MainActivity).apply {
                    text = title
                    textSize = 17f
                    setTextColor(getColor(R.color.primary))
                    setPadding(dp(4), dp(14), dp(4), dp(6))
                }
                targets.addView(heading)
                return android.widget.RadioGroup(this@MainActivity).apply {
                    orientation = android.widget.RadioGroup.VERTICAL
                    targets.addView(
                        this,
                        android.widget.RadioGroup.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                        ),
                    )
                }
            }
            val languageGroup = section(getString(R.string.language))
            AppLanguage.entries.forEach { language ->
                val item = com.google.android.material.radiobutton.MaterialRadioButton(this@MainActivity)
                item.id = android.view.View.generateViewId()
                item.text = languageLabels.getValue(language)
                item.isChecked = language == currentLanguage
                item.minHeight = dp(56)
                item.textSize = 16f
                item.setPadding(dp(14), dp(8), dp(14), dp(8))
                item.setBackgroundResource(R.drawable.bg_choice_card)
                item.setOnClickListener {
                    settings.setLanguage(language)
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.code))
                }
                languageGroup.addView(item)
            }
            val appearance = settings.getAppearance()
            val appearanceGroup = section(getString(R.string.appearance))
            listOf(
                AppearanceMode.SYSTEM to R.string.theme_system,
                AppearanceMode.LIGHT to R.string.theme_light,
                AppearanceMode.DARK to R.string.theme_dark,
            ).forEach { (mode, label) ->
                val item = com.google.android.material.radiobutton.MaterialRadioButton(this@MainActivity)
                item.id = android.view.View.generateViewId()
                item.setText(label)
                item.isChecked = mode == appearance
                item.minHeight = dp(56)
                item.textSize = 16f
                item.setPadding(dp(14), dp(8), dp(14), dp(8))
                item.setBackgroundResource(R.drawable.bg_choice_card)
                item.setOnClickListener {
                    settings.setAppearance(mode)
                    val nightMode = when (mode) {
                        AppearanceMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                        AppearanceMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                        AppearanceMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                    }
                    AppCompatDelegate.setDefaultNightMode(nightMode)
                }
                appearanceGroup.addView(item)
            }
        }
    }

    private fun renderHistory() {
        val view = ScreenGameBinding.inflate(layoutInflater, shell.content, true)
        with(view) {
            gameTitle.setText(R.string.history)
            guess.isVisible = false
            targets.isVisible = false
            gameAction.isVisible = false
            gameSecondary.isVisible = false
            gameProgress.isVisible = false
            gameArt.isVisible = false
            gameCard.isVisible = true
            gameHub.isVisible = true
            gameHub.setText(R.string.back_to_home)
            gameHub.setOnClickListener { show(Screen.HOME) }
            gameText.setText(if (game.historyEntries.isEmpty()) R.string.history_empty else R.string.history_loading)
        }
        if (game.historyLoaded) {
            renderHistoryEntries(view)
            return
        }
        game.historyLoaded = true
        lifecycleScope.launch {
            try {
                game.awaitHistoryWrite()
                game.historyEntries = checkNotNull(game.historyRepository).listNewestFirst()
                if (screen == Screen.HISTORY) {
                    val refreshed = ScreenGameBinding.bind(shell.content.getChildAt(0))
                    renderHistoryEntries(refreshed)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                game.historyLoaded = false
                if (screen == Screen.HISTORY) view.gameText.setText(R.string.history_load_error)
            }
        }
    }

    private fun renderHistoryEntries(view: ScreenGameBinding) {
        if (game.historyEntries.isEmpty()) {
            view.targets.isVisible = false
            view.gameCard.isVisible = true
            view.gameText.setText(R.string.history_empty)
            return
        }
        val locale = activeLanguage()
        val categoryLabels = checkNotNull(game.contentRepository)
        view.targets.removeAllViews()
        view.targets.isVisible = true
        view.gameCard.isVisible = false
        game.historyEntries.forEach { entry: GameHistoryEntry ->
            val date = android.text.format.DateFormat.getMediumDateFormat(this@MainActivity)
                .format(entry.playedAtEpochMillis)
            val mode = getString(if (entry.mode == GameMode.CLASSIC) R.string.classic else R.string.undercover)
            val result = when (entry.winningSide) {
                com.xdweb.jma3a.academic.data.WinningSide.GROUP -> getString(R.string.group_win)
                com.xdweb.jma3a.academic.data.WinningSide.HIDDEN -> getString(R.string.hidden_win)
                com.xdweb.jma3a.academic.data.WinningSide.TIE -> getString(R.string.tie_result)
            }
            val summary = getString(
                R.string.history_entry,
                date,
                mode,
                entry.playerCount,
                categoryLabels.getCategoryLabel(entry.selectedCategoryId, locale),
                result,
            )
            val rowText = android.widget.TextView(this@MainActivity).apply {
                text = summary
                textSize = 16f
                setTextColor(getColor(R.color.ink))
                setPadding(dp(16), dp(16), dp(16), dp(16))
            }
            val card = com.google.android.material.card.MaterialCardView(this@MainActivity).apply {
                setCardBackgroundColor(getColor(R.color.card))
                strokeColor = getColor(R.color.outline)
                radius = dp(20).toFloat()
                addView(rowText)
            }
            view.targets.addView(
                card,
                android.widget.RadioGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = dp(10)
                },
            )
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
