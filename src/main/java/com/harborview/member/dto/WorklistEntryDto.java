package com.harborview.member.dto;

import java.time.Instant;
import java.util.List;

/**
 * Lightweight DTO for worklist items.
 * Mapping from entity is handled by {@link com.harborview.member.mapper.GoldenRecordMapper}.
 */
public record WorklistEntryDto(
    String goldenId,
    String firstName,
    String lastName,
    String riskLevel,
    List<String> openGaps,
    boolean urgentGap,
    Instant lastContactAt,
    String lastContactOutcome,
    int priorityScore,
    String phone,
    String preferredLanguage
) {}
