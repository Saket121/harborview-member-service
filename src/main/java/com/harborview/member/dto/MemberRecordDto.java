package com.harborview.member.dto;

import java.util.List;

public record MemberRecordDto(
    String memberKey,
    String firstName,
    String lastName,
    String sex,
    Integer birthYear,
    String preferredLanguage,
    String phone,
    String careManager,
    String riskLevel,
    List<String> openGaps,
    String lastContactAt,
    String lastContactOutcome,
    ContactPrefsDto contactPrefs,
    String enrollmentStatus
) {}
