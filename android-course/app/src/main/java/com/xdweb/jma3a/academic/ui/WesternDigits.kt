package com.xdweb.jma3a.academic.ui

import android.content.Context
import android.text.format.DateFormat
import android.view.View
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.core.os.ConfigurationCompat
import androidx.core.text.BidiFormatter
import androidx.core.text.TextDirectionHeuristicsCompat
import com.xdweb.jma3a.academic.R
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Date
import java.util.Locale

/**
 * Locale-safe numeric, progress, score, date, and bidirectional text formatter.
 *
 * Ensures all digits render as Western ASCII (`0123456789`) across Arabic/Darija, French,
 * English, and Italian while keeping natural RTL layout direction and word order.
 */
object WesternDigits {
    private val WESTERN_LOCALE: Locale = Locale.US
    private val WESTERN_SYMBOLS: DecimalFormatSymbols = DecimalFormatSymbols.getInstance(WESTERN_LOCALE)

    /**
     * Converts Arabic-Indic (`٠`..`٩`, U+0660..U+0669) and Eastern Arabic-Indic
     * (`۰`..`۹`, U+06F0..U+06F9) digits into Western ASCII digits (`0`..`9`).
     * Preserves surrounding text, whitespace, and punctuation.
     */
    fun normalize(input: CharSequence): String {
        if (input.isEmpty()) return ""
        val out = StringBuilder(input.length)
        for (i in 0 until input.length) {
            val ch = input[i]
            when (ch) {
                in '\u0660'..'\u0669' -> out.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
                in '\u06F0'..'\u06F9' -> out.append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
                '\u066B' -> out.append('.') // Arabic decimal separator
                '\u066C' -> out.append(',') // Arabic thousands separator
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    fun formatInt(value: Int): String = String.format(WESTERN_LOCALE, "%d", value)

    fun formatLong(value: Long): String = String.format(WESTERN_LOCALE, "%d", value)

    fun formatDecimal(value: Double, fractionDigits: Int = 1): String {
        require(fractionDigits >= 0) { "fractionDigits must be non-negative" }
        val pattern = if (fractionDigits == 0) "0" else "0.${"0".repeat(fractionDigits)}"
        val formatter = DecimalFormat(pattern, WESTERN_SYMBOLS)
        return normalize(formatter.format(value))
    }

    /**
     * Formats a score pair such as `"3 - 1"` using Western digits and wraps it as an LTR token
     * when embedded in RTL contexts so `"3 - 1"` is never visually reversed to `"1 - 3"`.
     */
    fun formatScorePair(
        left: Int,
        right: Int,
        isRtlContext: Boolean = false,
        separator: String = " - ",
    ): String {
        val raw = "${formatInt(left)}$separator${formatInt(right)}"
        return if (isRtlContext) {
            BidiFormatter.getInstance(true)
                .unicodeWrap(raw, TextDirectionHeuristicsCompat.LTR)
        } else {
            raw
        }
    }

    fun formatStepCounter(context: Context, current: Int, total: Int = 4): String {
        val safeTotal = total.coerceAtLeast(1)
        val safeCurrent = current.coerceIn(1, safeTotal)
        return formatString(context, R.string.setup_step_progress, safeCurrent, safeTotal)
    }

    fun formatSetupStep(context: Context, stepIndexZeroBased: Int): String =
        formatString(context, R.string.setup_step, stepIndexZeroBased + 1)

    fun formatPlayerRoster(context: Context, count: Int): String =
        formatString(context, R.string.roster, count)

    fun formatPlayersCount(context: Context, count: Int): String =
        formatQuantityString(context, R.plurals.players_count, count, count)

    fun formatPlayersNeeded(context: Context, missing: Int): String =
        formatString(context, R.string.players_need_more, missing)

    fun formatRevealProgress(context: Context, current: Int, total: Int): String =
        formatString(context, R.string.reveal_progress, current, total)

    fun formatVoterProgress(context: Context, current: Int, total: Int): String =
        formatString(context, R.string.voter_progress, current, total)

    fun formatVotesCount(context: Context, votes: Int): String =
        formatQuantityString(context, R.plurals.vote_count, votes, votes)

    fun formatSelectedCategoriesCount(context: Context, count: Int): String =
        formatQuantityString(context, R.plurals.selected_categories, count, count)

    fun formatOutsiderSummary(context: Context, count: Int): String =
        formatString(context, R.string.outsider_summary, count)

    fun formatScoreLine(context: Context, groupScore: Int, hiddenScore: Int): String =
        formatString(context, R.string.score_line, groupScore, hiddenScore)

    /**
     * Formats an epoch timestamp using the active context's localized date pattern while
     * normalizing any Arabic-Indic or Eastern Arabic-Indic digits to Western `0123456789`.
     */
    fun formatMediumDate(context: Context, epochMillis: Long): String {
        val formatted = DateFormat.getMediumDateFormat(context).format(Date(epochMillis))
        return normalize(formatted)
    }

    /**
     * Formats a string resource using the active context's localized template, formatting
     * numeric arguments with [Locale.US] (Western digits) and normalizing any localized digits.
     */
    fun formatString(context: Context, @StringRes resId: Int, vararg args: Any): String {
        if (args.isEmpty()) {
            return normalize(context.getString(resId))
        }
        val template = context.getString(resId)
        val normalizedArgs = args.map { arg ->
            if (arg is CharSequence) normalize(arg) else arg
        }.toTypedArray()
        return normalize(String.format(WESTERN_LOCALE, template, *normalizedArgs))
    }

    /**
     * Formats a `<plurals>` resource using the active context's plural rules and Western digits.
     */
    fun formatQuantityString(
        context: Context,
        @PluralsRes resId: Int,
        quantity: Int,
        vararg args: Any,
    ): String {
        val template = context.resources.getQuantityString(resId, quantity)
        if (args.isEmpty()) {
            return normalize(template)
        }
        val normalizedArgs = args.map { arg ->
            if (arg is CharSequence) normalize(arg) else arg
        }.toTypedArray()
        return normalize(String.format(WESTERN_LOCALE, template, *normalizedArgs))
    }

    /**
     * Isolates embedded text (e.g., mixed Latin/Arabic player names or category labels) for the
     * active context's layout direction via [BidiFormatter].
     */
    fun isolateForContext(context: Context, text: CharSequence): String {
        val isRtl = isContextRtl(context)
        return isolateBidi(text, isRtl)
    }

    fun isolateBidi(text: CharSequence, isRtlContext: Boolean): String {
        val formatter = BidiFormatter.getInstance(isRtlContext)
        val heuristic = if (isRtlContext) {
            TextDirectionHeuristicsCompat.FIRSTSTRONG_RTL
        } else {
            TextDirectionHeuristicsCompat.FIRSTSTRONG_LTR
        }
        return formatter.unicodeWrap(text.toString(), heuristic)
    }

    fun isContextRtl(context: Context): Boolean {
        val config = context.resources.configuration
        if (config.layoutDirection == View.LAYOUT_DIRECTION_RTL) return true
        val locales = ConfigurationCompat.getLocales(config)
        val primaryLocale = if (!locales.isEmpty) locales[0] else Locale.getDefault()
        return primaryLocale?.language.equals("ar", ignoreCase = true)
    }
}
