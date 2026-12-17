package com.xdweb.jma3a.academic

import android.content.res.Configuration
import android.view.View
import android.widget.EditText
import android.widget.RadioButton
import android.widget.TextView
import com.google.android.material.textfield.TextInputLayout
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.materialswitch.MaterialSwitch
import com.xdweb.jma3a.academic.ui.WesternDigits
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [28])
class SetupFlowTest {
    @Test fun setupSurvivesRecreationAndBackNavigation() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        fun view(id: Int) = controller.get().findViewById<View>(id)
        view(R.id.play).performClick()
        assertFalse(view(R.id.chooseMode).isEnabled)
        view(R.id.add).performClick()
        val field = view(R.id.nameField) as TextInputLayout
        assertEquals(controller.get().getString(R.string.empty), field.error)
        for (name in listOf("Rim", "Amal", "Ali", "Jad")) {
            (view(R.id.nameInput) as EditText).setText(name)
            view(R.id.add).performClick()
        }
        (view(R.id.nameInput) as EditText).setText(" rim ")
        view(R.id.add).performClick()
        assertEquals(controller.get().getString(R.string.duplicate), field.error)
        assertTrue(view(R.id.chooseMode).isEnabled)
        view(R.id.chooseMode).performClick()
        assertEquals(View.GONE, view(R.id.option).visibility)
        view(R.id.undercover).performClick()
        view(R.id.mrWhite).performClick()
        controller.recreate()
        assertTrue((view(R.id.undercover) as RadioButton).isChecked)
        assertTrue((view(R.id.mrWhite) as MaterialSwitch).isChecked)
        controller.get().onBackPressedDispatcher.onBackPressed()
        assertEquals(WesternDigits.formatPlayerRoster(controller.get(), 4), (view(R.id.count) as TextView).text)
        controller.get().onBackPressedDispatcher.onBackPressed()
        assertTrue(view(R.id.play).isShown)
        controller.pause().stop().destroy()
    }

    @Test
    @Config(sdk = [28], qualifiers = "ar-rMA-ldrtl-night")
    fun removingTheThirdPlayerClosesTheGateInArabic() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertEquals(View.LAYOUT_DIRECTION_RTL, activity.resources.configuration.layoutDirection)
        assertEquals(Configuration.UI_MODE_NIGHT_YES,
            activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK)
        activity.findViewById<View>(R.id.play).performClick()
        for (name in listOf("ريم", "أمل", "علي")) {
            activity.findViewById<EditText>(R.id.nameInput).setText(name)
            activity.findViewById<View>(R.id.add).performClick()
        }
        activity.findViewById<View>(R.id.chooseMode).performClick()
        activity.findViewById<View>(R.id.undercover).performClick()
        assertFalse(activity.findViewById<View>(R.id.mrWhite).isEnabled)
        activity.onBackPressedDispatcher.onBackPressed()

        val list = activity.findViewById<RecyclerView>(R.id.playerList)
        val width = View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY)
        list.measure(width, View.MeasureSpec.UNSPECIFIED)
        list.layout(0, 0, 720, list.measuredHeight)
        list.getChildAt(0).findViewById<View>(R.id.remove).performClick()
        assertFalse(activity.findViewById<View>(R.id.chooseMode).isEnabled)
        controller.pause().stop().destroy()
    }
}
