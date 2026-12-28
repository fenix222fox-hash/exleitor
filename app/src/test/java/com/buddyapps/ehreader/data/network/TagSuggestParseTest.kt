package com.buddyapps.ehreader.data.network

import org.junit.Assert.assertEquals
import org.junit.Test

class TagSuggestParseTest {
    @Test
    fun parsesNamespaceAndName() {
        val raw = """{"tags":{"1":{"ns":"female","tn":"schoolgirl uniform"}}}"""
        assertEquals(listOf("female:schoolgirl uniform"), TagSuggestClient.parse(raw))
    }
}
