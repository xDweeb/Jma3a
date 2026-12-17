package com.xdweb.jma3a.academic

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.RadioGroup
import androidx.lifecycle.ViewModelProvider
import com.xdweb.jma3a.academic.game.*
import com.xdweb.jma3a.academic.setup.*
import com.xdweb.jma3a.academic.ui.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import java.util.Random

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [28])
class GameplayFlowTest {
    @Test fun classicAndUndercoverCompleteThroughPrivateScreens() {
        for (mode in GameMode.entries) {
            val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
            val activity = controller.get()
            val model = ViewModelProvider(activity)[GameplayState::class.java]
            val words = WordPayload("fixture", GameLanguages.codes.associateWith { "Tea" },
                if (mode == GameMode.UNDERCOVER) GameLanguages.codes.associateWith { "Coffee" } else null)
            model.provider = object : RoundContentProvider {
                override fun nextWords(mode: GameMode, categories: Set<String>) = words
            }
            val session = GameSession(GameSetup(listOf("A", "B", "C"), mode, false), random = Random(1))
            model.session = session
            val round = session.startRound(words)
            // Restore a gameplay route onto the retained lifecycle holder.
            val saved = Bundle().apply { putString("screen", "GAME") }
            controller.pause().saveInstanceState(saved).stop()
            // Navigate using the regular setup entry point instead below.
            controller.start().resume()
            activity.findViewById<View>(R.id.play).performClick()
            for (name in listOf("A", "B", "C")) {
                activity.findViewById<android.widget.EditText>(R.id.nameInput).setText(name)
                activity.findViewById<View>(R.id.add).performClick()
            }
            activity.findViewById<View>(R.id.chooseMode).performClick()
            if (mode == GameMode.UNDERCOVER) activity.findViewById<View>(R.id.undercover).performClick()
            val content = activity.findViewById<android.widget.FrameLayout>(R.id.content)
            val scroll = content.getChildAt(0) as android.view.ViewGroup
            val column = scroll.getChildAt(0) as android.view.ViewGroup
            column.getChildAt(column.childCount - 1).performClick()
            repeat(4) { activity.findViewById<View>(R.id.gameAction).performClick() }
            val active = model.session!!.activeRound!!
            repeat(3) {
                assertEquals("", activity.findViewById<TextView>(R.id.gameText).text.toString())
                activity.findViewById<View>(R.id.gameAction).performClick()
                assertTrue(activity.findViewById<TextView>(R.id.gameText).text.isNotBlank())
                activity.findViewById<View>(R.id.gameAction).performClick()
            }
            assertEquals(RoundPhase.DISCUSSION, active.state.phase)
            activity.findViewById<View>(R.id.gameAction).performClick()
            repeat(3) {
                val voter = active.state.nextVoter!!
                activity.findViewById<View>(R.id.gameAction).performClick()
                val targets = activity.findViewById<RadioGroup>(R.id.targets)
                assertEquals(2, targets.childCount)
                for (i in 0 until targets.childCount)
                    assertNotEquals(voter, (targets.getChildAt(i) as TextView).text.toString())
                assertFalse(activity.findViewById<View>(R.id.gameAction).isEnabled)
                targets.getChildAt(0).performClick()
                activity.findViewById<View>(R.id.gameAction).performClick()
            }
            assertEquals(RoundPhase.COMPLETE, active.state.phase)
            val score = model.session!!.score
            activity.findViewById<View>(R.id.gameAction).performClick()
            assertEquals(score, model.session!!.score)
            controller.recreate()
            assertEquals("", controller.get().findViewById<TextView>(R.id.gameText).text.toString())
            controller.pause().stop().destroy()
        }
    }
}
