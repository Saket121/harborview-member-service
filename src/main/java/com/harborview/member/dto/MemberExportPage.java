package com.harborview.member.dto;

import java.util.List;

public record MemberExportPage(
    String snapshotDate,
    int page,
    int pageSize,
    int totalPages,
    String nextPage,
    List<MemberRecordDto> data
) {}
