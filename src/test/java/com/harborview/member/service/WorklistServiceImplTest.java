package com.harborview.member.service;

import com.harborview.member.dto.WorklistEntryDto;
import com.harborview.member.entity.GoldenRecord;
import com.harborview.member.mapper.GoldenRecordMapper;
import com.harborview.member.repository.GoldenRecordRepository;
import com.harborview.member.service.impl.WorklistServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorklistServiceImplTest {

    @Mock
    private GoldenRecordRepository goldenRecordRepo;

    @Mock
    private GoldenRecordMapper mapper;

    @InjectMocks
    private WorklistServiceImpl worklistService;

    private static final Long TENANT = 1L;
    private static final String CARE_MGR = "Dube N.";

    @Test
    @DisplayName("delegates to repository and maps results")
    void getWorklist_delegatesAndMaps() {
        GoldenRecord gr = buildGolden("golden-1", "Dolores", "Quinones", 350);
        Page<GoldenRecord> repoPage = new PageImpl<>(List.of(gr));
        Pageable pageable = PageRequest.of(0, 25);

        when(goldenRecordRepo.findWorklist(TENANT, CARE_MGR, pageable)).thenReturn(repoPage);
        when(mapper.toWorklistEntry(gr)).thenReturn(buildEntry(gr));

        Page<WorklistEntryDto> result = worklistService.getWorklist(TENANT, CARE_MGR, pageable);

        assertEquals(1, result.getTotalElements());
        assertEquals("Dolores", result.getContent().get(0).firstName());
        verify(goldenRecordRepo).findWorklist(TENANT, CARE_MGR, pageable);
    }

    @Test
    @DisplayName("returns empty page when no records match")
    void getWorklist_noResults_returnsEmpty() {
        Pageable pageable = PageRequest.of(0, 25);
        when(goldenRecordRepo.findWorklist(eq(TENANT), eq("Nobody"), any()))
                .thenReturn(Page.empty());

        Page<WorklistEntryDto> result = worklistService.getWorklist(TENANT, "Nobody", pageable);

        assertEquals(0, result.getTotalElements());
    }

    private GoldenRecord buildGolden(String goldenId, String first, String last, int score) {
        GoldenRecord gr = new GoldenRecord();
        gr.setGoldenId(goldenId);
        gr.setFirstName(first);
        gr.setLastName(last);
        gr.setPriorityScore(score);
        gr.setRiskLevel("High");
        gr.setCareManager(CARE_MGR);
        return gr;
    }

    private WorklistEntryDto buildEntry(GoldenRecord gr) {
        return new WorklistEntryDto(
                gr.getGoldenId(), gr.getFirstName(), gr.getLastName(),
                gr.getRiskLevel(), List.of("CBP"), true, Instant.now(),
                "reached", gr.getPriorityScore(), "(407) 555-0100", "en");
    }
}
