package com.harborview.member.mapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.harborview.member.dto.ContactPrefsDto;
import com.harborview.member.dto.MemberResponse;
import com.harborview.member.dto.WorklistEntryDto;
import com.harborview.member.entity.GoldenRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Maps {@link GoldenRecord} entities to API-facing DTOs.
 * Centralises JSON parsing that was previously duplicated across DTO classes.
 */
@Component
@RequiredArgsConstructor
public class GoldenRecordMapper {

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {};

    private final ObjectMapper objectMapper;

    /**
     * Converts a golden record entity to a full member API response.
     */
    public MemberResponse toMemberResponse(GoldenRecord gr) {
        List<String> keys = parseJsonList(gr.getMemberKeys());
        List<String> gaps = parseJsonList(gr.getOpenGaps());

        return new MemberResponse(
                gr.getGoldenId(),
                keys,
                gr.getFirstName(),
                gr.getLastName(),
                gr.getSex(),
                gr.getBirthYear(),
                gr.getPreferredLanguage(),
                gr.getPhone(),
                gr.getCareManager(),
                gr.getRiskLevel(),
                gaps,
                gr.getLastContactAt(),
                Boolean.TRUE.equals(gr.getLastContactSuspect()),
                gr.getLastContactOutcome(),
                new ContactPrefsDto(
                        Boolean.TRUE.equals(gr.getContactPhone()),
                        Boolean.TRUE.equals(gr.getContactSms()),
                        Boolean.TRUE.equals(gr.getDoNotContact())
                ),
                gr.getEnrollmentStatus(),
                gr.getPriorityScore() != null ? gr.getPriorityScore() : 0
        );
    }

    /**
     * Converts a golden record entity to a worklist entry DTO.
     */
    public WorklistEntryDto toWorklistEntry(GoldenRecord gr) {
        List<String> gaps = parseJsonList(gr.getOpenGaps());

        return new WorklistEntryDto(
                gr.getGoldenId(),
                gr.getFirstName(),
                gr.getLastName(),
                gr.getRiskLevel(),
                gaps,
                Boolean.TRUE.equals(gr.getUrgentGap()),
                gr.getLastContactAt(),
                gr.getLastContactOutcome(),
                gr.getPriorityScore() != null ? gr.getPriorityScore() : 0,
                gr.getPhone(),
                gr.getPreferredLanguage()
        );
    }

    /**
     * Safely parses a JSON string array, returning an empty list on failure.
     */
    public List<String> parseJsonList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, STRING_LIST_TYPE);
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    /**
     * Serialises a list of strings to a JSON array string.
     */
    public String toJson(List<String> list) {
        try {
            return objectMapper.writeValueAsString(list);
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }
}
