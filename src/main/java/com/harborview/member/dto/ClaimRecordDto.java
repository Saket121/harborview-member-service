package com.harborview.member.dto;

public record ClaimRecordDto(
    String memberKey,
    String code,
    String serviceDate,
    String receivedDate,
    String note
) {}
