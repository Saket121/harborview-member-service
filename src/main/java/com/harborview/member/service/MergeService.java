package com.harborview.member.service;

import com.harborview.member.dto.MemberRecordDto;
import com.harborview.member.entity.GoldenRecord;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Core merge-and-resolution engine for the golden-record store.
 * Handles exact-key matching, fuzzy demographic matching, and
 * event-time-based conflict resolution.
 */
public interface MergeService {
    boolean mergeRecord(Long tenantId, MemberRecordDto incoming, LocalDate snapshotDate);

    Instant parseTimestamp(String ts);

    boolean isFutureDated(Instant ts, LocalDate snapshotDate);

    boolean shouldIncomingWin(Instant existingTs, Instant incomingTs, boolean incomingSuspect);

    int calculatePriority(GoldenRecord gr);

    List<String> parseJsonList(String json);

    String toJson(List<String> list);

    /**
     * Recomputes the urgent_gap flag on all golden records for the given tenant.
     * Called after data load to ensure no stale records.
     */
    void recomputeUrgentGaps(Long tenantId);
}
