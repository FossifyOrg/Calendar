package org.fossify.calendar.extensions

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan

private const val SECONDARY_LINE_SCALE = 0.65f

fun String.getMonthCode() = if (length == 8) substring(0, 6) else ""

fun String.withSecondaryLine(secondary: String?, secondaryColor: Int): CharSequence {
    if (secondary.isNullOrEmpty()) {
        return this
    }

    val start = length + 1
    return SpannableStringBuilder("$this\n$secondary").apply {
        setSpan(RelativeSizeSpan(SECONDARY_LINE_SCALE), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        setSpan(ForegroundColorSpan(secondaryColor), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}
