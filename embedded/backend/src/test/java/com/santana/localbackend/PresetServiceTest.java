import java.util.List;
import java.util.Optional;

import com.santana.localbackend.model.Preset;
import com.santana.localbackend.repository.PresetRepository;
import com.santana.localbackend.service.PresetService;

import com.santana.localbackend.service.SkeletonLogService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PresetServiceTest {

    @Mock
    private PresetRepository repository;

    @InjectMocks
    private PresetService service;

    private Preset preset;

    @BeforeEach
    void setUp() {
        preset = new Preset();
        preset.setId(1L);
        preset.setName("E Standard");
        preset.setString5(82.41);
    }

    /**
     * checks that getall returns a list of correct size
     */
    @Test
    void getAllPresets_returnsList() {
        when(repository.findAll()).thenReturn(List.of(new Preset()));

        List<Preset> result = service.getAllPresets();

        assertEquals(1, result.size());
    }

    /**
     * 
     */
    @Test
    void getPresetById_returnsPreset() {

        when(repository.findById(1L)).thenReturn(Optional.of(preset));

        Preset result = service.getPresetById(1L);

        assertTrue(result.isPresent());
        assertEquals("E Standard", result.get().getName());

        verify(repository).findById(1L);
    }

    /**
     * 
     */
    @Test
    void getPresetByName_returnsPreset() {

        when(repository.findByName("E Standard")).thenReturn(Optional.of(preset));

        Preset result = service.getPresetByName("E Standard");

        assertTrue(result.isPresent());
        assertEquals(82.41, result.get().getString5());

        verify(repository).findByName("E Standard");
    }
}