package com.harborview.member.service.impl;

import com.harborview.member.dto.WorklistEntryDto;
import com.harborview.member.mapper.GoldenRecordMapper;
import com.harborview.member.repository.GoldenRecordRepository;
import com.harborview.member.service.WorklistService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * Default implementation of {@link WorklistService}.
 */
@Service
@RequiredArgsConstructor
public class WorklistServiceImpl implements WorklistService {

    private final GoldenRecordRepository goldenRecordRepo;
    private final GoldenRecordMapper mapper;

    @Override
    public Page<WorklistEntryDto> getWorklist(Long tenantId, String careManager, Pageable pageable) {
        return goldenRecordRepo.findWorklist(tenantId, careManager, pageable)
                .map(mapper::toWorklistEntry);
    }
}
