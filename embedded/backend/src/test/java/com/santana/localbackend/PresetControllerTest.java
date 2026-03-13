package com.santana.demolocal;

import java.util.List;
import java.util.Optional;

import com.santana.remote.model.Preset;
import com.santana.demolocal.service.PresetService;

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
     * Creates a preset and tests if get by id
     * @throws Exception
     */
    @Test
    void getById_returnsSinglePreset() throws Exception {

        Preset preset = new Preset();   //Add Drop D with id 1
        preset.setId(1L);
        preset.setName("Drop D");
        preset.setStringE2(73.42);

        when(service.getPresetById(1L)).thenReturn(Optional.of(preset));

        mockMvc.perform(get("/api/presets/1"))  // gets preset id 1
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Drop D"))
                .andExpect(jsonPath("$.stringE2").value(73.42));
    }
}