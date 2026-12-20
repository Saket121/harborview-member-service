package com.harborview.member.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for member lookup by member key.
 */
public record LookupRequest(
    @NotBlank(message = "member_key is required")
    String memberKey
) {}
