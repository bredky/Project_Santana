package com.santana.remotebackend.device;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link DeviceInfoController}.
 *
 * <p>The controller has only the repository as a collaborator, so {@code @Mock}
 * + {@code @InjectMocks} is enough. We invoke the handler methods directly and
 * assert on the {@link ResponseEntity} status/body — no MockMvc needed.</p>
 */
@ExtendWith(MockitoExtension.class)
class DeviceInfoControllerTest {

    @Mock
    private DeviceInfoRepository repo;

    @InjectMocks
    private DeviceInfoController controller;

    private DeviceRegisterRequest request;

    @BeforeEach
    void setUp() {
        request = new DeviceRegisterRequest();
        request.setHostname("santana-pi");
        request.setIp("10.0.0.42");
        request.setPort(8081);
    }

    // ── POST /api/device/register ────────────────────────────────────────────

    /**
     * A request for a hostname that does not yet exist must result in a brand-new
     * {@link DeviceInfo} being saved with the supplied IP and port.
     */
    @Test
    void register_newHostname_savesFreshDeviceInfo() {
        when(repo.findByHostname("santana-pi")).thenReturn(Optional.empty());
        when(repo.save(any(DeviceInfo.class))).thenAnswer(i -> i.getArgument(0));

        ResponseEntity<DeviceInfo> response = controller.register(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("santana-pi", response.getBody().getHostname());
        assertEquals("10.0.0.42", response.getBody().getIp());
        assertEquals(8081, response.getBody().getPort());

        ArgumentCaptor<DeviceInfo> captor = ArgumentCaptor.forClass(DeviceInfo.class);
        verify(repo).save(captor.capture());
        assertNull(captor.getValue().getId(),
                "A new DeviceInfo should not carry an ID before persistence assigns one");
    }

    /**
     * If the hostname is already registered, the existing row's IP/port must be
     * updated in place (not replaced with a brand-new entity), so the same
     * primary key is preserved across registrations.
     */
    @Test
    void register_existingHostname_updatesInPlace() {
        DeviceInfo existing = new DeviceInfo("santana-pi", "10.0.0.1", 8081);
        when(repo.findByHostname("santana-pi")).thenReturn(Optional.of(existing));
        when(repo.save(existing)).thenReturn(existing);

        ResponseEntity<DeviceInfo> response = controller.register(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("10.0.0.42", existing.getIp());
        assertEquals(8081, existing.getPort());
        verify(repo).save(existing);
    }

    /**
     * When the request omits the port, the controller must default to 8081 to
     * match the production deployment of the local backend.
     */
    @Test
    void register_missingPort_defaultsTo8081() {
        request.setPort(null);
        when(repo.findByHostname("santana-pi")).thenReturn(Optional.empty());
        when(repo.save(any(DeviceInfo.class))).thenAnswer(i -> i.getArgument(0));

        ResponseEntity<DeviceInfo> response = controller.register(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(8081, response.getBody().getPort());
    }

    /**
     * Hostname must be required — a null value short-circuits with 400 and the
     * repository is never touched.
     */
    @Test
    void register_nullHostname_returns400AndDoesNotSave() {
        request.setHostname(null);

        ResponseEntity<DeviceInfo> response = controller.register(request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verifyNoInteractions(repo);
    }

    /** A blank hostname is just as invalid as a null one. */
    @Test
    void register_blankHostname_returns400AndDoesNotSave() {
        request.setHostname("   ");

        ResponseEntity<DeviceInfo> response = controller.register(request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verifyNoInteractions(repo);
    }

    /** IP is required — null produces a 400 without writing anything. */
    @Test
    void register_nullIp_returns400AndDoesNotSave() {
        request.setIp(null);

        ResponseEntity<DeviceInfo> response = controller.register(request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verifyNoInteractions(repo);
    }

    /** Same as null IP — blank IP must also be rejected. */
    @Test
    void register_blankIp_returns400AndDoesNotSave() {
        request.setIp("");

        ResponseEntity<DeviceInfo> response = controller.register(request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verifyNoInteractions(repo);
    }

    // ── GET /api/device/ip ───────────────────────────────────────────────────

    /**
     * When a hostname query parameter is supplied, the controller must look up
     * the device by that hostname and return it.
     */
    @Test
    void getByHostname_existingDevice_returnsOk() {
        DeviceInfo device = new DeviceInfo("santana-pi", "10.0.0.42", 8081);
        when(repo.findByHostname("santana-pi")).thenReturn(Optional.of(device));

        ResponseEntity<DeviceInfo> response = controller.getByHostname("santana-pi");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(device, response.getBody());
        verify(repo).findByHostname("santana-pi");
        verify(repo, never()).findTopByOrderByRegisteredAtDesc();
    }

    /**
     * Without a hostname parameter the controller must fall back to the most
     * recently registered device — useful for single-Pi deployments where the
     * caller doesn't yet know the hostname.
     */
    @Test
    void getByHostname_noHostname_returnsMostRecentlyRegistered() {
        DeviceInfo latest = new DeviceInfo("recent-pi", "10.0.0.7", 8081);
        when(repo.findTopByOrderByRegisteredAtDesc()).thenReturn(Optional.of(latest));

        ResponseEntity<DeviceInfo> response = controller.getByHostname(null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(latest, response.getBody());
        verify(repo).findTopByOrderByRegisteredAtDesc();
        verify(repo, never()).findByHostname(any());
    }

    /**
     * A blank hostname is treated the same as a missing one — the latest device
     * is returned.
     */
    @Test
    void getByHostname_blankHostname_fallsBackToLatest() {
        DeviceInfo latest = new DeviceInfo("recent-pi", "10.0.0.7", 8081);
        when(repo.findTopByOrderByRegisteredAtDesc()).thenReturn(Optional.of(latest));

        ResponseEntity<DeviceInfo> response = controller.getByHostname("   ");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(latest, response.getBody());
        verify(repo).findTopByOrderByRegisteredAtDesc();
        verify(repo, never()).findByHostname(any());
    }

    /**
     * When neither a hostname match nor any registered device exists, the
     * controller must return 404 — the caller knows to retry later.
     */
    @Test
    void getByHostname_unknownHostname_returns404() {
        when(repo.findByHostname("ghost")).thenReturn(Optional.empty());

        ResponseEntity<DeviceInfo> response = controller.getByHostname("ghost");

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    /** No hostname AND empty repo → 404 fallback. */
    @Test
    void getByHostname_noHostnameAndEmptyRepo_returns404() {
        when(repo.findTopByOrderByRegisteredAtDesc()).thenReturn(Optional.empty());

        ResponseEntity<DeviceInfo> response = controller.getByHostname(null);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }
}
