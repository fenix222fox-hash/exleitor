package com.buddyapps.ehreader.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PublishedDateFilterTest {
    @Test fun includesBothPeriodBoundaries() {
        assertTrue(PublishedDateFilter.matches("2026-01-10", "2026-01-10", "2026-01-20"))
        assertTrue(PublishedDateFilter.matches("posted 2026-01-20 12:30", "2026-01-10", "2026-01-20"))
    }

    @Test fun excludesOutsideAndUnparseableDates() {
        assertFalse(PublishedDateFilter.matches("2026-01-09", "2026-01-10", "2026-01-20"))
        assertFalse(PublishedDateFilter.matches("not available", "2026-01-10", "2026-01-20"))
    }

    @Test fun rejectsInvalidBounds() {
        assertFalse(PublishedDateFilter.isValidBound("2026-02-30"))
        assertTrue(PublishedDateFilter.isValidBound("2026-02-28"))
    }
}
