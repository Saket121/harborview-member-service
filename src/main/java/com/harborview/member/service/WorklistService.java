package com.harborview.member.service;

import com.harborview.member.dto.WorklistEntryDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Produces prioritised care-manager worklists from golden records.
 */
public interface WorklistService {

    Page<WorklistEntryDto> getWorklist(Long tenantId, String careManager, Pageable pageable);
}
