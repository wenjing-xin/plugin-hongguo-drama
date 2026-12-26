package com.webjing.pluginhongguodrama.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.webjing.pluginhongguodrama.extension.HongguoSnapshot;
import com.webjing.pluginhongguodrama.protocol.HongguoAccountApiClient;
import com.webjing.pluginhongguodrama.protocol.HongguoCredentials;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class HongguoAccountSyncTest {
    private final HongguoCredentialStore credentials = mock(HongguoCredentialStore.class);
    private final HongguoSnapshotStore snapshots = mock(HongguoSnapshotStore.class);
    private final HongguoAccountApiClient remote = mock(HongguoAccountApiClient.class);
    private final HongguoAccountService service = new HongguoAccountService(credentials, snapshots, remote);

    @BeforeEach
    void prepare() {
        var login = mock(HongguoCredentials.class);
        when(credentials.get()).thenReturn(Mono.just(login));
        when(snapshots.getOrCreate()).thenReturn(Mono.just(snapshot("1")));
        when(remote.profile(login)).thenReturn(Mono.just(new HongguoAccountApiClient.RemoteProfile("1", "新昵称", "")));
        when(remote.history(login)).thenReturn(Mono.just(List.of()));
        when(remote.favorites(login)).thenReturn(Mono.just(List.of()));
        when(remote.reservations(login, true)).thenReturn(Mono.just(List.of()));
        when(remote.reservations(login, false)).thenReturn(Mono.just(List.of()));
    }

    @Test
    void lateSyncCannotRestoreDisconnectedOrReplacedAccount() {
        when(snapshots.get()).thenReturn(Mono.empty(), Mono.just(snapshot("2")));
        StepVerifier.create(service.sync()).expectError(ResponseStatusException.class).verify();
        StepVerifier.create(service.sync()).expectError(ResponseStatusException.class).verify();
        verify(snapshots, never()).saveExisting(any());
    }

    @Test
    void syncKeepsVisibilityChangesMadeWhileLoading() {
        var current = snapshot("1");
        current.getSpec().setPublicFavorites(true);
        when(snapshots.get()).thenReturn(Mono.just(current));
        when(snapshots.saveExisting(current)).thenReturn(Mono.just(current));
        var account = service.sync().block().getSnapshot().getAccount();
        assertEquals("新昵称", account.getDisplayName());
        assertEquals(true, account.getVisibility().isFavorites());
    }

    private static HongguoSnapshot snapshot(String id) {
        var snapshot = new HongguoSnapshot();
        snapshot.getSpec().setAccountId(id);
        snapshot.getSpec().setConnectedAt("2026-01-01T00:00:00Z");
        return snapshot;
    }
}
