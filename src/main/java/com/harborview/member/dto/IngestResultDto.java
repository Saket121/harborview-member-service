package com.harborview.member.dto;

public record IngestResultDto(
    String status,
    String fileName,
    int totalRecords,
    int mergedRecords,
    int quarantinedRecords,
    String fileHash
) {}
