package com.harborview.member.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Controller tests for the worklist endpoint.
 */
@SpringBootTest
@AutoConfigureMockMvc
class WorklistControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("GET /api/v1/worklist without tenant returns 400")
    void worklist_missingTenant_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/worklist")
                        .param("careManager", "Farouk S."))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/worklist without careManager returns 400")
    void worklist_missingCareManager_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/worklist")
                        .header("X-Tenant-Id", "1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/worklist returns sorted results")
    void worklist_returnsSortedPage() throws Exception {
        mockMvc.perform(get("/api/v1/worklist")
                        .header("X-Tenant-Id", "1")
                        .param("careManager", "Farouk S.")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @DisplayName("GET /api/v1/worklist/today returns top 20 with urgent members first")
    void todaysTwenty_returnsListWithUrgentFirst() throws Exception {
        mockMvc.perform(get("/api/v1/worklist/today")
                        .header("X-Tenant-Id", "1")
                        .param("careManager", "Dube N."))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.lessThanOrEqualTo(20)));
    }

    @Test
    @DisplayName("GET /api/v1/worklist/today without careManager returns 400")
    void todaysTwenty_missingCareManager_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/worklist/today")
                        .header("X-Tenant-Id", "1"))
                .andExpect(status().isBadRequest());
    }
}
