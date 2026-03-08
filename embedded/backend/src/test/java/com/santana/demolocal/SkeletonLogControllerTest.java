package com.santana.demolocal;

import com.santana.demolocal.controller.SkeletonLogController;
import com.santana.demolocal.model.SkeletonLog;
import com.santana.demolocal.service.SkeletonLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web layer tests for {@link SkeletonLogController}.
 */
@SpringBootTest
@ActiveProfiles("test")
class SkeletonLogControllerTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @MockitoBean
    private SkeletonLogService logService;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    // ── POST /api/skeleton/logs ────────────────────────────

    @Test
    void createLog_returns201WithSavedLog() throws Exception {
        SkeletonLog saved = new SkeletonLog("pi-001", "Hello from test");
        saved.setId(1L);

        when(logService.createLog(eq("pi-001"), eq("Hello from test")))
                .thenReturn(saved);

        mockMvc.perform(post("/api/skeleton/logs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "deviceId": "pi-001",
                                  "message": "Hello from test"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.deviceId").value("pi-001"))
                .andExpect(jsonPath("$.message").value("Hello from test"))
                .andExpect(jsonPath("$.synced").value(false));
    }

    @Test
    void createLog_callsServiceWithCorrectArgs() throws Exception {
        SkeletonLog saved = new SkeletonLog("device-x", "msg");
        saved.setId(2L);
        when(logService.createLog(anyString(), anyString())).thenReturn(saved);

        mockMvc.perform(post("/api/skeleton/logs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "deviceId": "device-x",
                                  "message": "msg"
                                }
                                """))
                .andExpect(status().isCreated());

        verify(logService).createLog("device-x", "msg");
    }

    // ── GET /api/skeleton/logs ─────────────────────────────

    @Test
    void getAllLogs_returnsEmptyArray() throws Exception {
        when(logService.getAllLogs()).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/skeleton/logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void getAllLogs_returnsList() throws Exception {
        SkeletonLog log1 = new SkeletonLog("pi-001", "Log 1");
        log1.setId(1L);
        SkeletonLog log2 = new SkeletonLog("pi-001", "Log 2");
        log2.setId(2L);

        when(logService.getAllLogs()).thenReturn(List.of(log1, log2));

        mockMvc.perform(get("/api/skeleton/logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].message").value("Log 1"))
                .andExpect(jsonPath("$[1].id").value(2))
                .andExpect(jsonPath("$[1].message").value("Log 2"));
    }
}
