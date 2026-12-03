package com.buddyapps.ehreader.domain.model

import java.time.LocalDate

object PublishedDateFilter {
    private val isoDate = Regex("\\d{4}-\\d{2}-\\d{2}")

    fun isValidBound(value: String): Boolean = runCatching { LocalDate.parse(value) }.isSuccess

    fun matches(postedAt: String, from: String?, through: String?): Boolean {
        val value = isoDate.find(postedAt)?.value ?: return false
        val date = runCatching { LocalDate.parse(value) }.getOrNull() ?: return false
        val lower = from?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: if (from == null) null else return false
        val upper = through?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: if (through == null) null else return false
        return (lower == null || !date.isBefore(lower)) && (upper == null || !date.isAfter(upper))
    }
}
