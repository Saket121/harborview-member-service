package com.harborview.member.controller;

import com.harborview.member.config.TenantContext;
import com.harborview.member.dto.WorklistEntryDto;
import com.harborview.member.service.WorklistService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Returns prioritised worklists for care managers.
 */
@RestController
@RequestMapping("/api/v1/worklist")
@RequiredArgsConstructor
public class WorklistController {

    private final WorklistService worklistService;

    /**
     * Paginated worklist for a care manager, ordered by priority score descending.
     * Excludes do-not-contact members, non-active enrolment, and members with no gaps.
     */
    @GetMapping
    public ResponseEntity<Page<WorklistEntryDto>> getWorklist(
            @RequestParam String careManager,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        Long tenantId = TenantContext.getTenantId();
        Page<WorklistEntryDto> worklist = worklistService.getWorklist(
                tenantId, careManager, PageRequest.of(page, size));
        return ResponseEntity.ok(worklist);
    }

    /**
     * Today's 20: the top 20 members a care manager should call today.
     * Members with urgent near-deadline gaps (CBP, COL-E closing Dec 31)
     * rank first. Within each tier, existing priority scoring applies.
     */
    @GetMapping("/today")
    public ResponseEntity<List<WorklistEntryDto>> getTodaysTwenty(
            @RequestParam String careManager) {
        Long tenantId = TenantContext.getTenantId();
        List<WorklistEntryDto> today = worklistService.getTodaysTwenty(tenantId, careManager);
        return ResponseEntity.ok(today);
    }
}
