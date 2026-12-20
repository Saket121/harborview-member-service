package com.harborview.member.dto;

import java.time.Instant;
import java.util.List;

/**
 * API response DTO for a golden member record.
 * Mapping from entity is handled by {@link com.harborview.member.mapper.GoldenRecordMapper}.
 */
public record MemberResponse(
    String goldenId,
    List<String> memberKeys,
    String firstName,
    String lastName,
    String sex,
    Integer birthYear,
    String preferredLanguage,
    String phone,
    String careManager,
    String riskLevel,
    List<String> openGaps,
    Instant lastContactAt,
    boolean lastContactSuspect,
    String lastContactOutcome,
    ContactPrefsDto contactPrefs,
    String enrollmentStatus,
    int priorityScore
) {}
