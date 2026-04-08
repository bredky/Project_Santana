package com.santana.remotebackend.logs;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.DemoApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Integration tests for {@link DeviceLogController}.
 *
 * <p>Loads the full Spring application context via {@code @SpringBootTest} with the {@code test}
 * profile (which swaps in an H2 in-memory database). The {@link DeviceLogRepository} is replaced
 * with a Mockito mock so tests do not require a live MySQL instance.</p>
 *
 * <p>Tests exercise the {@code POST /api/logs/sync} endpoint end-to-end through MockMvc,
 * covering the happy path and all validation failure branches.</p>
 */
@SpringBootTest(classes = DemoApplication.class)
@ActiveProfiles("test")
class DeviceLogControllerTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    /** Mocked repository — prevents real DB calls during controller tests. */
    @MockitoBean
    private DeviceLogRepository repo;

    /**
     * Initialises MockMvc against the full web application context before each test.
     */
    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    /**
     * A well-formed request with both {@code deviceId} and {@code message} present should
     * return {@code 200 OK} with the saved log fields echoed back in the response body.
     */
    @Test
    void sync_validRequest_returns200AndSavedLog() throws Exception {
        DeviceLog saved = new DeviceLog("pi-001", "hello from device");
        saved.setSynced(false);
        when(repo.save(any(DeviceLog.class))).thenReturn(saved);

        mockMvc.perform(post("/api/logs/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "deviceId": "pi-001",
                                  "message": "hello from device"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deviceId").value("pi-001"))
                .andExpect(jsonPath("$.message").value("hello from device"))
                .andExpect(jsonPath("$.synced").value(false));
    }

    /**
     * A request with no {@code deviceId} field should be rejected with {@code 400 Bad Request}.
     */
    @Test
    void sync_missingDeviceId_returns400() throws Exception {
        mockMvc.perform(post("/api/logs/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "message": "hello from device"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    /**
     * A request with a blank (whitespace-only) {@code deviceId} should be rejected with {@code 400 Bad Request}.
     */
    @Test
    void sync_blankDeviceId_returns400() throws Exception {
        mockMvc.perform(post("/api/logs/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "deviceId": "   ",
                                  "message": "hello from device"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    /**
     * A request with no {@code message} field should be rejected with {@code 400 Bad Request}.
     */
    @Test
    void sync_missingMessage_returns400() throws Exception {
        mockMvc.perform(post("/api/logs/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "deviceId": "pi-001"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    /**
     * A request with a blank (whitespace-only) {@code message} should be rejected with {@code 400 Bad Request}.
     */
    @Test
    void sync_blankMessage_returns400() throws Exception {
        mockMvc.perform(post("/api/logs/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "deviceId": "pi-001",
                                  "message": "   "
                                }
                                """))
                .andExpect(status().isBadRequest());
    }
}