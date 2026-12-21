package com.harborview.member.service.impl;

import com.harborview.member.dto.WorklistEntryDto;
import com.harborview.member.mapper.GoldenRecordMapper;
import com.harborview.member.repository.GoldenRecordRepository;
import com.harborview.member.service.WorklistService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Default implementation of {@link WorklistService}.
 */
@Service
@RequiredArgsConstructor
public class WorklistServiceImpl implements WorklistService {

    private static final int TODAYS_TWENTY_LIMIT = 20;

    private final GoldenRecordRepository goldenRecordRepo;
    private final GoldenRecordMapper mapper;

    @Override
    public Page<WorklistEntryDto> getWorklist(Long tenantId, String careManager, Pageable pageable) {
        return goldenRecordRepo.findWorklist(tenantId, careManager, pageable)
                .map(mapper::toWorklistEntry);
    }

    @Override
    public List<WorklistEntryDto> getTodaysTwenty(Long tenantId, String careManager) {
        return goldenRecordRepo
                .findTodaysTwenty(tenantId, careManager, PageRequest.of(0, TODAYS_TWENTY_LIMIT))
                .stream()
                .map(mapper::toWorklistEntry)
                .toList();
    }
}
