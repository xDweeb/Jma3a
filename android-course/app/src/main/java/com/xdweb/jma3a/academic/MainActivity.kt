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

class MainActivity : AppCompatActivity() {
    private enum class Screen { HOME, PLAYERS, MODES, OPTIONS, GAME }
    private lateinit var game: com.xdweb.jma3a.academic.ui.GameplayState

    private lateinit var shell: ActivityMainBinding
    private val setup = PartySetup()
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
            show(if (screen == Screen.MODES) Screen.PLAYERS else Screen.HOME)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = androidx.lifecycle.ViewModelProvider(this)[com.xdweb.jma3a.academic.ui.GameplayState::class.java]
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        shell = ActivityMainBinding.inflate(layoutInflater)
        setContentView(shell.root)
        val lightTheme = resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, shell.root).isAppearanceLightStatusBars = lightTheme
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
    }

    private fun show(next: Screen) {
        screen = next
        back.isEnabled = next != Screen.HOME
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
            Screen.HOME -> {
                val home = ScreenHomeBinding.inflate(layoutInflater, shell.content, true)
                home.play.setOnClickListener { show(Screen.PLAYERS) }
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
            chooseMode.isEnabled = setup.ready
        }
        adapter = PlayerAdapter { name ->
            setup.remove(name)
            refresh()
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
        start.setText(R.string.continue_game)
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
            gameTitle.text = getString(R.string.setup_step, game.step + 1)
            fun choice(label: String, checked: Boolean, enabled: Boolean = true, change: () -> Unit) {
                val item = com.google.android.material.checkbox.MaterialCheckBox(this@MainActivity)
                item.text = label
                item.isChecked = checked
                item.isEnabled = enabled
                item.minHeight = (48 * resources.displayMetrics.density).toInt()
                item.setOnClickListener { change(); show(Screen.OPTIONS) }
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
                    choice(getString(R.string.all_categories), game.options.selectedCategories.isEmpty()) {
                        game.options = game.options.copy(selectedCategories = emptySet())
                    }
                    for (category in game.provider.categories()) {
                        choice(category, category in game.options.selectedCategories) {
                            val selected = game.options.selectedCategories
                            game.options = game.options.copy(selectedCategories =
                                if (category in selected) selected - category else selected + category)
                        }
                    }
                }
                2 -> {
                    if (setup.includeMrWhite || setup.players.size < 6)
                        game.options = game.options.copy(outsiderCount = 1)
                    gameText.setText(R.string.outsider_count)
                    choice("1", game.options.outsiderCount == 1) {
                        game.options = game.options.copy(outsiderCount = 1)
                    }
                    choice("2", game.options.outsiderCount == 2,
                        setup.players.size >= 6 && !setup.includeMrWhite) {
                        game.options = game.options.copy(outsiderCount = 2)
                    }
                }
                3 -> {
                    gameText.text = getString(R.string.roster, setup.players.size) + "\n" +
                        getString(if (setup.mode == GameMode.CLASSIC) R.string.classic else R.string.undercover) +
                        (if (setup.includeMrWhite) " + " + getString(R.string.mr_white) else "") +
                        "\n" + getString(if (game.options.playStyle == PlayStyle.QUESTIONS) R.string.questions else R.string.one_word) +
                        "\n" + game.options.selectedCategories.ifEmpty { setOf(getString(R.string.all_categories)) }.joinToString(", ") +
                        "\n" + getString(R.string.outsider_summary, game.options.outsiderCount) +
                        "\n\n" + getString(R.string.content_status)
                }
            }
            gameAction.setText(if (game.step == 3) R.string.start_round else R.string.continue_game)
            gameAction.setOnClickListener {
                if (game.step < 3) { game.step++; show(Screen.OPTIONS) }
                else {
                    val words = game.provider.nextWords(setup.mode, game.options.selectedCategories)
                    if (words == null) gameText.setText(R.string.unavailable)
                    else {
                        game.session = GameSession(setup.snapshot(), game.options)
                        game.session!!.startRound(words)
                        show(Screen.GAME)
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (screen == Screen.GAME) {
            shell.content.removeAllViews()
        }
    }

    override fun onStart() {
        super.onStart()
        if (screen == Screen.GAME) show(Screen.GAME)
    }

    private fun renderGame() {
        val session = game.session ?: return
        val round = session.activeRound ?: return
        val state = round.state
        val language = androidx.core.os.ConfigurationCompat.getLocales(resources.configuration)[0]!!.language.let {
            if (it in GameLanguages.codes) it else "en"
        }
        val view = ScreenGameBinding.inflate(layoutInflater, shell.content, true)
        with(view) {
            guess.isVisible = false
            gameSecondary.isVisible = false
            gameHub.isVisible = false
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
                    gameText.text = if (pair != null) pair.asker + " → " + pair.target
                        else getString(R.string.hint_order) + "\n" + state.players.joinToString("\n")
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
                    action(R.string.ready_vote) {
                        var selected: String? = null
                        for (player in state.players.filter { it != voter }) {
                            val choice = com.google.android.material.radiobutton.MaterialRadioButton(this@MainActivity)
                            choice.id = android.view.View.generateViewId()
                            choice.text = player
                            choice.minHeight = (48 * resources.displayMetrics.density).toInt()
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
                    val result = state.outcome!!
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
                    gameText.text = getString(reason) + "\n\n" + listOfNotNull(words.first, words.second).joinToString(" / ") +
                        "\n\n" + result.roles.entries.joinToString("\n") { (player, role) ->
                            val label = when (role) {
                                RevealedRole.CIVILIAN -> R.string.civilian
                                RevealedRole.OUTSIDER -> R.string.outsider
                                RevealedRole.UNDERCOVER -> R.string.undercover_role
                                RevealedRole.MR_WHITE -> R.string.mr_white_role
                            }
                            player + " · " + getString(label) + " · " + result.voteTotals.getValue(player)
                        } + "\n\n" + getString(R.string.score_line, session.score.group, session.score.hidden)
                    action(R.string.replay) {
                        val words = game.provider.nextWords(session.setup.mode, session.options.selectedCategories)
                        if (words != null) { session.replay(words); show(Screen.GAME) }
                        else { gameAction.isEnabled = true; gameText.setText(R.string.unavailable) }
                    }
                    gameSecondary.isVisible = true
                    gameSecondary.setText(R.string.new_game)
                    gameSecondary.setOnClickListener {
                        session.resetForNewGame(); game.session = null; show(Screen.PLAYERS)
                    }
                    gameHub.isVisible = true
                    gameHub.setOnClickListener {
                        session.resetForNewGame(); game.session = null; show(Screen.HOME)
                    }
                }
            }
        }
    }
}
