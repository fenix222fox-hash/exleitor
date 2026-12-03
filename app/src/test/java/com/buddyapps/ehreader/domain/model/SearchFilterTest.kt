package com.buddyapps.ehreader.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchFilterTest {
    @Test fun languageAndTextAreCombinedAsSearchTerms() {
        assertEquals("artist:sample language:japanese", SearchFilter(
            query = " artist:sample ", language = "Japanese"
        ).effectiveQuery())
    }

    @Test fun translatedFilterCanBeCombinedWithLanguage() {
        assertEquals("language:portuguese language:translated", SearchFilter(
            translatedOnly = true, language = "portuguese"
        ).effectiveQuery())
    }

    @Test fun selectingAllDoesNotAddLanguageTerm() {
        assertEquals("manga", SearchFilter(query = "manga", language = "all").effectiveQuery())
    }
}
