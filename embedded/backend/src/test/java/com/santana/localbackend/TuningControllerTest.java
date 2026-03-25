package com.santana.localbackend;

import com.santana.localbackend.model.TuningState;
import com.santana.localbackend.model.TuningState.Status;
import com.santana.localbackend.service.SkeletonLogService;
import com.santana.localbackend.service.TuningService;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class TuningControllerTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @MockitoBean
    private TuningService tuningService;

    @MockitoBean
    private SkeletonLogService logService;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    /**
     * Test valid tuning request sent
     * 
     * Expect: HTTP 200 ok, response reflects ACTIVE, all fields return correct
     * 
     * @throws Exception
     */
    @Test
    void start_returns200WithActiveState() throws Exception {
        TuningState active = new TuningState(
                Status.ACTIVE, 110.0, 1, "A", "E Standard",
                "Tuning A to 110.0 Hz (E Standard)"
        );
        when(tuningService.start(eq(110.0), eq(1), eq("A"), eq("E Standard")))
                .thenReturn(active);

        mockMvc.perform(post("/api/tuning/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetHz": 110.0,
                                  "stringIndex": 1,
                                  "presetName": "E Standard",
                                  "stringLabel": "A"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.targetHz").value(110.0))
                .andExpect(jsonPath("$.stringIndex").value(1))
                .andExpect(jsonPath("$.stringLabel").value("A"))
                .andExpect(jsonPath("$.presetName").value("E Standard"))
                .andExpect(jsonPath("$.message").value("Tuning A to 110.0 Hz (E Standard)"));
    }

    /**
     * Tuning successfully started
     * 
     * Ecpect: log entry created indicating tuning started
     * @throws Exception
     */
    @Test
    void start_createsLogEntry() throws Exception {
        TuningState active = new TuningState(
                Status.ACTIVE, 82.41, 0, "E2", "E Standard",
                "Tuning E2 to 82.4 Hz (E Standard)"
        );
        when(tuningService.start(anyDouble(), anyInt(), anyString(), anyString()))
                .thenReturn(active);

        mockMvc.perform(post("/api/tuning/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetHz": 82.41,
                                  "stringIndex": 0,
                                  "presetName": "E Standard",
                                  "stringLabel": "E2"
                                }
                                """))
                .andExpect(status().isOk());

        verify(logService).createLog(eq("pi-001"), contains("Tuning Started"));
    }

    /**
     * Stop endpoint called after tuning
     * 
     * Expect:  HTTP 200 ok, returned state is IDLE
     * @throws Exception
     */
    @Test
    void stop_returns200WithIdleState() throws Exception {
        TuningState idle = TuningState.idle("Tuning stopped by user.");
        when(tuningService.stop()).thenReturn(idle);

        mockMvc.perform(post("/api/tuning/stop")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IDLE"))
                .andExpect(jsonPath("$.message").value("Tuning stopped by user."));
    }

    /**
     * stop endpoint is invoked
     * 
     * Expect: log entry created indicating tuning stopped
     * @throws Exception
     */
    @Test
    void stop_createsLogEntry() throws Exception {
        when(tuningService.stop()).thenReturn(TuningState.idle("Stopped."));

        mockMvc.perform(post("/api/tuning/stop")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        verify(logService).createLog(eq("pi-001"), eq("Tuning Stopped by user"));
    }

    /**
     * no tuning session started
     * 
     * Expect: HTTP 200 OK, state is IDLE
     * @throws Exception
     */
    @Test
    void state_returns200WithCurrentState() throws Exception {
        TuningState state = TuningState.idle("No tuning session started.");
        when(tuningService.getState()).thenReturn(state);

        mockMvc.perform(get("/api/tuning/state"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IDLE"))
                .andExpect(jsonPath("$.message").value("No tuning session started."));
    }

    /**
     * tuning currently ative
     * 
     * Expect: state endpoint returns ACTIVE, frequency included in response
     * @throws Exception
     */
    @Test
    void state_returnsActiveWhenTuning() throws Exception {
        TuningState active = new TuningState(
                Status.ACTIVE, 196.0, 3, "G", "E Standard",
                "Tuning G to 196.0 Hz (E Standard)"
        );
        when(tuningService.getState()).thenReturn(active);

        mockMvc.perform(get("/api/tuning/state"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.targetHz").value(196.0));
    }

    /**
     * state endpoint is called
     * 
     * Expect: no logging side effects occur
     * @throws Exception
     */
    @Test
    void state_doesNotCreateLogEntry() throws Exception {
        when(tuningService.getState()).thenReturn(TuningState.idle("idle"));

        mockMvc.perform(get("/api/tuning/state"))
                .andExpect(status().isOk());

        verifyNoInteractions(logService);
    }

    /**
     * Backend tuning service fails to start tuning
     * 
     * Expect: HTTP 502 Bad Gatewau, response ERROR, no log entry created
     * @throws Exception
     */
    @Test
    void start_returns502WhenCoreStartFails() throws Exception {
        TuningState error = new TuningState(
                Status.ERROR, 110.0, 1, "A", "E Standard",
                "Failed to start tuning: Connection refused"
        );
        when(tuningService.start(eq(110.0), eq(1), eq("A"), eq("E Standard")))
                .thenReturn(error);

        mockMvc.perform(post("/api/tuning/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetHz": 110.0,
                                  "stringIndex": 1,
                                  "presetName": "E Standard",
                                  "stringLabel": "A"
                                }
                                """))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value("ERROR"));

        verifyNoInteractions(logService);
    }
}
