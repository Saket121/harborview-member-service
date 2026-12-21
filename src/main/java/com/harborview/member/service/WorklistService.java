package com.harborview.member.service;

import com.harborview.member.dto.WorklistEntryDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Produces prioritised care-manager worklists from golden records.
 */
public interface WorklistService {

    Page<WorklistEntryDto> getWorklist(Long tenantId, String careManager, Pageable pageable);

    /**
     * Returns the top 20 members for a care manager to call today.
     * Members with urgent near-deadline gaps (CBP, COL-E) rank first,
     * then by existing priority score within each tier.
     */
    List<WorklistEntryDto> getTodaysTwenty(Long tenantId, String careManager);
}
