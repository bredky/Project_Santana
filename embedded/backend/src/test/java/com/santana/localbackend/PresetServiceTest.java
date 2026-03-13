import java.util.List;
import java.util.Optional;

import com.santana.remote.model.Preset;

import main.java.com.santana.demolocal.repository.PresetRepository;
import main.java.com.santana.demolocal.service.PresetService;

@ExtendWith(MockitoExtension.class)
class PresetServiceTest {

    @Mock
    private PresetRepository repository;

    @InjectMocks
    private PresetService service;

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

        Optional<Preset> result = service.getPresetById(1L);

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

        Optional<Preset> result = service.getPresetByName("E Standard");

        assertTrue(result.isPresent());
        assertEquals(82.41, result.get().getStringE2());

        verify(repository).findByName("E Standard");
    }
}