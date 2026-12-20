package com.harborview.member.dto;

import java.util.List;

public record ClaimsExport(
    List<ClaimRecordDto> data
) {}
