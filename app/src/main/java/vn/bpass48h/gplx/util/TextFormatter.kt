package vn.bpass48h.gplx.util

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan

object TextFormatter {

    private val BOLD_REGEX = Regex("\\*\\*(.+?)\\*\\*")

    /**
     * Renders **bold** markdown fragments cleanly without extra dependencies.
     */
    fun formatBold(text: String, highlightColor: Int? = null): CharSequence {
        val sb = SpannableStringBuilder()
        var cursor = 0
        for (match in BOLD_REGEX.findAll(text)) {
            if (match.range.first > cursor) {
                sb.append(text.substring(cursor, match.range.first))
            }
            val start = sb.length
            val inner = match.groupValues[1]
            sb.append(inner)
            val end = sb.length
            sb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (highlightColor != null) {
                sb.setSpan(ForegroundColorSpan(highlightColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            sb.append(text.substring(cursor))
        }
        return sb
    }

    fun formatTimer(secondsRemaining: Int): String {
        val s = secondsRemaining.coerceAtLeast(0)
        val mins = s / 60
        val secs = s % 60
        return String.format("%02d:%02d", mins, secs)
    }

    fun formatDuration(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        val m = s / 60
        val r = s % 60
        return if (m > 0) "${m}p ${r}s" else "${r}s"
    }
}
