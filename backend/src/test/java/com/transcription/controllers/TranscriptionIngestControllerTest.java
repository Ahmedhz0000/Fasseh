package com.transcription.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test for the Transcription Ingestion endpoints security checks.
 */
@SpringBootTest
@AutoConfigureMockMvc
public class TranscriptionIngestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    public void testHealthEndpointWithoutApiKey() throws Exception {
        mockMvc.perform(get("/api/ingest/health"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void testHealthEndpointWithCorrectApiKey() throws Exception {
        mockMvc.perform(get("/api/ingest/health")
                .header("X-API-Key", "transcription-service-api-key-secure-12345"))
                .andExpect(status().isOk());
    }

    @Test
    public void testHealthEndpointWithIncorrectApiKey() throws Exception {
        mockMvc.perform(get("/api/ingest/health")
                .header("X-API-Key", "wrong-api-key"))
                .andExpect(status().isUnauthorized());
    }
}
