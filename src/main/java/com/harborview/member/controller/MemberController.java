package com.harborview.member.controller;

import com.harborview.member.config.TenantContext;
import com.harborview.member.dto.LookupRequest;
import com.harborview.member.dto.MemberResponse;
import com.harborview.member.entity.GoldenRecord;
import com.harborview.member.exception.ResourceNotFoundException;
import com.harborview.member.mapper.GoldenRecordMapper;
import com.harborview.member.repository.GoldenRecordRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Member lookup and search endpoints.
 * All identifiers are opaque (golden_id or member_key via POST body) —
 * no PHI appears in URLs or query parameters.
 */
@RestController
@RequestMapping("/api/v1/members")
@RequiredArgsConstructor
public class MemberController {

    private final GoldenRecordRepository goldenRecordRepo;
    private final GoldenRecordMapper mapper;

    /** Look up a golden record by its opaque golden ID (no PHI in URL). */
    @GetMapping("/{goldenId}")
    public ResponseEntity<MemberResponse> getByGoldenId(@PathVariable String goldenId) {
        Long tenantId = TenantContext.getTenantId();
        GoldenRecord gr = goldenRecordRepo.findByTenantIdAndGoldenId(tenantId, goldenId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Golden record not found: " + goldenId));
        return ResponseEntity.ok(mapper.toMemberResponse(gr));
    }

    /** Look up a golden record by member_key (POST to keep identifier out of URL). */
    @PostMapping("/lookup")
    public ResponseEntity<MemberResponse> lookupByMemberKey(@Valid @RequestBody LookupRequest request) {
        Long tenantId = TenantContext.getTenantId();
        List<GoldenRecord> candidates = goldenRecordRepo
                .findByTenantIdAndMemberKeysContaining(tenantId, request.memberKey());

        for (GoldenRecord gr : candidates) {
            List<String> keys = mapper.parseJsonList(gr.getMemberKeys());
            if (keys.contains(request.memberKey())) {
                return ResponseEntity.ok(mapper.toMemberResponse(gr));
            }
        }

        throw new ResourceNotFoundException("No member found for the given key");
    }

    /**
     * Search members by care manager, language, and/or open gap.
     * Query params are restricted to non-PHI operational fields only.
     */
    @GetMapping("/search")
    public ResponseEntity<Page<MemberResponse>> search(
            @RequestParam(required = false) String careManager,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String gap,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        Long tenantId = TenantContext.getTenantId();
        Page<GoldenRecord> results = goldenRecordRepo.search(
                tenantId, careManager, language, gap, PageRequest.of(page, size));
        return ResponseEntity.ok(results.map(mapper::toMemberResponse));
    }
}
