package com.harborview.member.service;

import com.harborview.member.service.impl.NicknameResolverImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure unit test — no Spring context, just the resolver logic.
 */
class NicknameResolverTest {

    private NicknameResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new NicknameResolverImpl();
    }

    // These three are the exact nickname pairs we found in the Corvana export data.
    // If any of these fail, the fuzzy merge pipeline will miss real duplicates.

    @Test
    void billAndWilliam_sameCanonical() {
        assertTrue(resolver.areSamePerson("Bill", "William"));
        assertTrue(resolver.areSamePerson("BILL", "william")); // case shouldn't matter
    }

    @Test
    void lizAndElizabeth_sameCanonical() {
        assertTrue(resolver.areSamePerson("Liz", "Elizabeth"));
    }

    @Test
    void alexAndAlejandro_sameCanonical() {
        assertTrue(resolver.areSamePerson("Alex", "Alejandro"));
    }

    @ParameterizedTest
    @CsvSource({
            "William,  william",
            "Bill,     william",
            "Robert,   robert",
            "Bob,      robert",
            "Katherine, katherine",
            "Kate,     katherine"
    })
    void normalize_knownNicknames(String input, String expected) {
        assertEquals(expected, resolver.normalize(input));
    }

    @Test
    void normalize_unknownName_returnsLowered() {
        assertEquals("zarathon", resolver.normalize("Zarathon"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "\t"})
    void normalize_blankInput_returnsEmpty(String input) {
        assertEquals("", resolver.normalize(input));
    }

    @ParameterizedTest
    @CsvSource({
            "William, Robert",
            "Elizabeth, Patricia",
            "Alex, Michael"
    })
    void differentNames_notSamePerson(String a, String b) {
        assertFalse(resolver.areSamePerson(a, b));
    }
}
