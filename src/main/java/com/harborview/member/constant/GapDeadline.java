package com.harborview.member.constant;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Maps HEDIS gap codes to their measure-year end dates.
 * CBP and COL-E close on Dec 31. BCS-E uses a 27-month lookback
 * that year-end submissions already satisfy — not urgent.
 */
public final class GapDeadline {

    private GapDeadline() {}

    // CBP and COL-E close at calendar year end
    private static final Map<String, LocalDate> DEADLINES = Map.of(
            "CBP", LocalDate.of(2026, 12, 31),
            "COL-E", LocalDate.of(2026, 12, 31)
    );

    private static final int URGENCY_THRESHOLD_DAYS = 30;

    /**
     * Returns true if the given gap code has a deadline within 30 days of the reference date.
     */
    public static boolean isUrgent(String gapCode, LocalDate referenceDate) {
        LocalDate deadline = DEADLINES.get(gapCode);
        if (deadline == null || referenceDate == null) return false;
        long daysUntil = ChronoUnit.DAYS.between(referenceDate, deadline);
        return daysUntil >= 0 && daysUntil < URGENCY_THRESHOLD_DAYS;
    }

    /**
     * Returns true if any gap in the list is urgent relative to the reference date.
     */
    public static boolean hasUrgentGap(List<String> gaps, LocalDate referenceDate) {
        if (gaps == null || gaps.isEmpty()) return false;
        return gaps.stream().anyMatch(gap -> isUrgent(gap, referenceDate));
    }

    /**
     * Returns the subset of gaps that are urgent.
     */
    public static Set<String> urgentGaps(List<String> gaps, LocalDate referenceDate) {
        if (gaps == null) return Set.of();
        return gaps.stream()
                .filter(gap -> isUrgent(gap, referenceDate))
                .collect(Collectors.toSet());
    }
}
