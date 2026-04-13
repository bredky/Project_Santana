package com.santana.localbackend;

import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;


import com.santana.localbackend.model.Preset;
import com.santana.localbackend.service.PresetService;

import com.santana.localbackend.service.SkeletonLogService;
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

/**
 * Web Layer tests for Preset Controller
 */
@SpringBootTest
@ActiveProfiles("test")
class PresetControllerTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @MockitoBean
    private PresetService service;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    /**
     * Tests if getAll returns a list
     * @throws Exception
     */
    @Test
    void getAll_returns200() throws Exception {
        when(service.getAllPresets()).thenReturn(List.of(new Preset()));

        mockMvc.perform(get("/api/presets"))
                .andExpect(status().isOk());
    }

    /**
     * Test response with a list of multiple entries
     * @throws Exception
     */
    @Test
    void getAll_returnsMultiplePresets() throws Exception {
        Preset p1 = new Preset();
        p1.setName("E Standard");

        Preset p2 = new Preset();
        p2.setName("Drop D");

        when(service.getAllPresets()).thenReturn(List.of(p1, p2));

        mockMvc.perform(get("/api/presets"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));
    }

    /**
     * Creates a preset and tests if get by id
     * @throws Exception
     */
    @Test
    void getById_returnsSinglePreset() throws Exception {

        Preset preset = new Preset();   //Add Drop D with id 1
        preset.setId(1L);
        preset.setName("Drop D");
        preset.setString5(new BigDecimal(73.42));

        when(service.getPresetById(1L)).thenReturn(Optional.of(preset));

        mockMvc.perform(get("/api/presets/1"))  // gets preset id 1
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Drop D"))
                .andExpect(jsonPath("$.string5").value(new BigDecimal(73.42)));
    }

    /**
     * Tests behavior when getID does not have an ID to get
     * @throws Exception
     */
    @Test
    void getById_notFound_returns500() throws Exception {
        when(service.getPresetById(99L))
                .thenThrow(new RuntimeException("Preset not found"));

        mockMvc.perform(get("/api/presets/99"))
                .andExpect(status().isInternalServerError());
    }

    /**
     * Confirms that getbyName identifies and returns using the name
     */
    @Test
    void getByName_returnsPreset() throws Exception {
        Preset preset = new Preset();
        preset.setName("E Standard");
        preset.setString5(new BigDecimal(82.41));

        when(service.getPresetByName("E Standard")).thenReturn(Optional.of(preset));

        mockMvc.perform(get("/api/presets/name/E Standard"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.string5").value(82.41));
    }

    
}