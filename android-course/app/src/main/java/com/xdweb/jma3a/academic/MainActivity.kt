package com.xdweb.jma3a.academic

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
    private enum class Screen { HOME, PLAYERS, MODES }

    private lateinit var shell: ActivityMainBinding
    private val setup = PartySetup()
    private var screen = Screen.HOME
    private val back = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            show(if (screen == Screen.MODES) Screen.PLAYERS else Screen.HOME)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        mrWhite.setOnCheckedChangeListener { _, enabled -> setup.setMrWhite(enabled) }
    }
}
