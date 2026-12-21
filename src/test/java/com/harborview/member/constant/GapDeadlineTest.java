package com.harborview.member.constant;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GapDeadlineTest {

    // From the Dec 11 snapshot, CBP and COL-E are within 30 days of Dec 31
    private static final LocalDate SNAPSHOT = LocalDate.of(2026, 12, 11);

    @Test
    void cbp_isUrgent_withinThirtyDays() {
        assertTrue(GapDeadline.isUrgent("CBP", SNAPSHOT));
    }

    @Test
    void colE_isUrgent_withinThirtyDays() {
        assertTrue(GapDeadline.isUrgent("COL-E", SNAPSHOT));
    }

    @Test
    void bcsE_isNotUrgent_twentySevenMonthLookback() {
        assertFalse(GapDeadline.isUrgent("BCS-E", SNAPSHOT));
    }

    @Test
    void unknownGap_isNotUrgent() {
        assertFalse(GapDeadline.isUrgent("UNKNOWN-GAP", SNAPSHOT));
    }

    @Test
    void cbp_notUrgent_whenFarFromDeadline() {
        // In June, Dec 31 is > 30 days away
        assertFalse(GapDeadline.isUrgent("CBP", LocalDate.of(2026, 6, 1)));
    }

    @Test
    void hasUrgentGap_mixedList() {
        // Member has BCS-E (not urgent) and CBP (urgent) — should be flagged
        assertTrue(GapDeadline.hasUrgentGap(List.of("BCS-E", "CBP"), SNAPSHOT));
    }

    @Test
    void hasUrgentGap_onlyNonUrgent() {
        assertFalse(GapDeadline.hasUrgentGap(List.of("BCS-E"), SNAPSHOT));
    }

    @Test
    void hasUrgentGap_emptyList() {
        assertFalse(GapDeadline.hasUrgentGap(List.of(), SNAPSHOT));
    }
}
