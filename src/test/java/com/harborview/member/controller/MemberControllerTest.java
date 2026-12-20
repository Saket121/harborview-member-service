package com.harborview.member.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Controller tests for member lookup and search endpoints.
 * Verifies tenant enforcement, validation, and 404 handling.
 */
@SpringBootTest
@AutoConfigureMockMvc
class MemberControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("GET /api/v1/members/{id} without X-Tenant-Id returns 400")
    void getByGoldenId_missingTenant_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/members/nonexistent-id"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("X-Tenant-Id header is required"));
    }

    @Test
    @DisplayName("GET /api/v1/members/{id} with invalid tenant returns 404")
    void getByGoldenId_unknownTenant_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/members/nonexistent-id")
                        .header("X-Tenant-Id", "9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Tenant not found"));
    }

    @Test
    @DisplayName("GET /api/v1/members/{id} with valid tenant but bad ID returns 404")
    void getByGoldenId_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/members/nonexistent-id")
                        .header("X-Tenant-Id", "1"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /api/v1/members/lookup with blank member_key returns 400")
    void lookup_blankKey_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/members/lookup")
                        .header("X-Tenant-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"member_key\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/v1/members/lookup with valid key returns member")
    void lookup_validKey_returnsMember() throws Exception {
        mockMvc.perform(post("/api/v1/members/lookup")
                        .header("X-Tenant-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"member_key\":\"SYN-M-546088\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.golden_id").exists())
                .andExpect(jsonPath("$.first_name").exists());
    }

    @Test
    @DisplayName("GET /api/v1/members/search returns paginated results")
    void search_returnsPage() throws Exception {
        mockMvc.perform(get("/api/v1/members/search")
                        .header("X-Tenant-Id", "1")
                        .param("page", "0")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.total_elements").isNumber());
    }
}
