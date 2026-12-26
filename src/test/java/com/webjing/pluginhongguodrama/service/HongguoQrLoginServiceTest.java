package com.webjing.pluginhongguodrama.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.webjing.pluginhongguodrama.extension.HongguoSnapshot;
import com.webjing.pluginhongguodrama.model.HongguoDataVisibility;
import com.webjing.pluginhongguodrama.model.HongguoReview;
import com.webjing.pluginhongguodrama.protocol.HongguoAccountApiClient;
import com.webjing.pluginhongguodrama.protocol.HongguoDeviceRegistrar;
import com.webjing.pluginhongguodrama.protocol.HongguoWebLoginClient;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class HongguoQrLoginServiceTest {

    @Mock
    HongguoCredentialStore credentialStore;

    @Mock
    HongguoSnapshotStore snapshotStore;

    @Mock
    HongguoWebLoginClient webLoginClient;

    @Mock
    HongguoDeviceRegistrar deviceRegistrar;

    @Mock
    HongguoAccountApiClient accountApiClient;

    HongguoQrLoginService service;

    @BeforeEach
    void setUp() {
        service = new HongguoQrLoginService(
                credentialStore,
                snapshotStore,
                webLoginClient,
                deviceRegistrar,
                accountApiClient);
    }

    @Test
    void shouldKeepOnlyTheLatestLoginAttempt() {
        when(webLoginClient.createQr(any()))
                .thenReturn(
                        Mono.just(challenge("first-token")),
                        Mono.just(challenge("second-token")));

        var first = service.start().block();
        service.start().block();

        StepVerifier.create(service.poll(first.getAttemptId()))
                .expectErrorSatisfies(error -> {
                    var status = assertInstanceOf(ResponseStatusException.class, error);
                    assertEquals(HttpStatus.NOT_FOUND, status.getStatusCode());
                })
                .verify();
    }

    @Test
    void shouldSaveOneSiteCredentialAndResetOldSyncedDataWhenAccountChanges() {
        var updated = confirmLogin("old-account");
        assertEquals(new HongguoDataVisibility(), HongguoViewMappers.visibility(updated));
        assertNull(updated.getSpec().getLastSyncedAt());
        assertTrue(updated.getSpec().getHistory().isEmpty());
        assertTrue(updated.getSpec().getFavorites().isEmpty());
        assertTrue(updated.getSpec().getReservationsOnline().isEmpty());
        assertTrue(updated.getSpec().getReservationsOffline().isEmpty());
        assertEquals(1, updated.getSpec().getReviews().size());
        assertEquals("10001", updated.getSpec().getAccountId());
    }

    @Test
    void shouldKeepVisibilityWhenReconnectingTheSameAccount() {
        var updated = confirmLogin("10001");
        assertEquals(new HongguoDataVisibility(true, true, true, true, true),
                HongguoViewMappers.visibility(updated));
        assertEquals("2026-01-01T00:00:00Z", updated.getSpec().getLastSyncedAt());
        assertEquals(1, updated.getSpec().getHistory().size());
    }

    private HongguoSnapshot confirmLogin(String previousAccount) {
        when(webLoginClient.createQr(any())).thenReturn(Mono.just(challenge("qr-token")));
        when(webLoginClient.poll(any(), eq("qr-token")))
                .thenReturn(Mono.just(new HongguoWebLoginClient.PollResult(
                        HongguoWebLoginClient.PollResult.Status.CONFIRMED,
                        new HongguoWebLoginClient.WebsiteProfile("红果用户", ""),
                        "session=confirmed",
                        "")));
        when(deviceRegistrar.register(any()))
                .thenReturn(Mono.just(new HongguoDeviceRegistrar.RegisteredDevice(
                        "10001", "20002", "")));
        when(accountApiClient.profile(any()))
                .thenReturn(Mono.just(new HongguoAccountApiClient.RemoteProfile(
                        "10001", "新账号", "https://cdn.example.com/avatar.jpg")));
        when(credentialStore.get()).thenReturn(Mono.empty());
        when(credentialStore.save(any())).thenReturn(Mono.empty());
        var updated = new AtomicReference<HongguoSnapshot>();
        when(snapshotStore.update(any())).thenAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            Consumer<HongguoSnapshot.SnapshotSpec> updater = invocation.getArgument(0);
            var snapshot = oldSnapshot(previousAccount);
            updater.accept(snapshot.getSpec());
            updated.set(snapshot);
            return Mono.just(snapshot);
        });

        var started = service.start().block();
        StepVerifier.create(service.poll(started.getAttemptId()))
                .assertNext(result -> {
                    assertEquals("CONFIRMED", result.getStatus());
                    assertEquals("10001", result.getAccount().getAccountId());
                    assertEquals("新账号", result.getAccount().getDisplayName());
                })
                .verifyComplete();

        verify(credentialStore).save(any());
        verify(snapshotStore).update(any());
        return updated.get();
    }

    private static HongguoSnapshot oldSnapshot(String previousAccount) {
        var snapshot = new HongguoSnapshot();
        snapshot.getSpec().setAccountId(previousAccount);
        snapshot.getSpec().setLastSyncedAt("2026-01-01T00:00:00Z");
        snapshot.getSpec().setPublicProfile(true);
        snapshot.getSpec().setPublicHistory(true);
        snapshot.getSpec().setPublicFavorites(true);
        snapshot.getSpec().setPublicReservations(true);
        snapshot.getSpec().setPublicReviews(true);
        snapshot.getSpec().setDisplayName("旧账号");
        snapshot.getSpec().setHistory(new ArrayList<>());
        snapshot.getSpec().getHistory().add(null);
        snapshot.getSpec().setFavorites(new ArrayList<>());
        snapshot.getSpec().getFavorites().add(null);
        snapshot.getSpec().setReservationsOnline(new ArrayList<>());
        snapshot.getSpec().getReservationsOnline().add(null);
        snapshot.getSpec().setReservationsOffline(new ArrayList<>());
        snapshot.getSpec().getReservationsOffline().add(null);
        snapshot.getSpec().setReviews(new ArrayList<>(List.of(
                new HongguoReview("123456789", "旧评价", "", 5, "保留", 1L))));
        return snapshot;
    }

    private static HongguoWebLoginClient.QrChallenge challenge(String token) {
        return new HongguoWebLoginClient.QrChallenge(
                token,
                "data:image/png;base64,AA==",
                Instant.now().plusSeconds(180).getEpochSecond());
    }
}
