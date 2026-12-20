package com.harborview.member.dto;

public record ContactPrefsDto(
    boolean phone,
    boolean sms,
    boolean doNotContact
) {}
