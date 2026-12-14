package com.sms.studentmanagement.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** DB-02: search term থেকে LIKE wildcard বাদ যাওয়া। */
class SearchTermsTest {

    @Test
    void trimsAndCollapsesSpaces() {
        assertEquals("Rahim Uddin", SearchTerms.clean("  Rahim   Uddin "));
    }

    @Test
    void removesLikeWildcardsSoPercentDoesNotMatchEverything() {
        assertEquals("01711223344", SearchTerms.clean("017%1122_3344"));
        assertEquals("AB", SearchTerms.clean("A\\B"));
    }

    @Test
    void blankOrOnlyWildcardsMeansNoFilter() {
        assertNull(SearchTerms.clean(null));
        assertNull(SearchTerms.clean("   "));
        assertNull(SearchTerms.clean("%%%"));
        assertNull(SearchTerms.clean(" _ \\ "));
    }
}
