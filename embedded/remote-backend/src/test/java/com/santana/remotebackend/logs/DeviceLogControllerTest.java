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

@SpringBootTest(classes = DemoApplication.class)
@ActiveProfiles("test")
class DeviceLogControllerTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @MockitoBean
    private DeviceLogRepository repo;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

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