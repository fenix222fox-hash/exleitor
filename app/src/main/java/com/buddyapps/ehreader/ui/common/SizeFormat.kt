package com.buddyapps.ehreader.ui.common

import java.text.NumberFormat
import java.util.Locale

fun formatStorageSize(bytes: Long, locale: Locale = Locale.getDefault()): String {
    val safe = bytes.coerceAtLeast(0L)
    val mb = safe / (1024.0 * 1024.0)
    val format = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }
    return if (mb >= 1024.0) {
        "${format.format(mb / 1024.0)} GB"
    } else {
        "${format.format(mb)} MB"
    }
}

/** Reformats E-Hentai sizes such as `292.3 MiB` with the device locale. */
fun formatGalleryFileSize(raw: String, locale: Locale = Locale.getDefault()): String {
    val match = Regex("""([\d.,]+)\s*([KMGT]?i?B)""", RegexOption.IGNORE_CASE).find(raw.trim()) ?: return raw
    val number = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return raw
    val unit = match.groupValues[2]
    val decimals = if (number >= 100 || number % 1.0 == 0.0) 0 else 1
    val format = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = if (decimals == 0 && number % 1.0 == 0.0) 0 else 1
        maximumFractionDigits = 2
    }
    return "${format.format(number)} $unit"
}
