package com.webjing.pluginhongguodrama.service;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.webjing.pluginhongguodrama.extension.HongguoSnapshot;
import com.webjing.pluginhongguodrama.model.HongguoSnapshotView;
import com.webjing.pluginhongguodrama.model.HongguoSyncResult;
import com.webjing.pluginhongguodrama.protocol.HongguoProtocolException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.plugin.ReactiveSettingFetcher;
import tools.jackson.databind.node.JsonNodeFactory;

@ExtendWith(MockitoExtension.class)
class HongguoSyncCoordinatorTest {

    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");

    @Mock
    ReactiveSettingFetcher settingFetcher;

    @Mock
    HongguoSnapshotStore snapshotStore;

    @Mock
    HongguoAccountService accountService;

    HongguoSyncCoordinator coordinator;

    @BeforeEach
    void setUp() {
        coordinator = new HongguoSyncCoordinator(
                settingFetcher,
                snapshotStore,
                accountService,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void shouldSkipAllWorkWhenScheduledSyncIsDisabled() {
        settings(false, 60);

        StepVerifier.create(coordinator.runDue()).verifyComplete();

        verifyNoInteractions(snapshotStore, accountService);
    }

    @Test
    void shouldSyncTheSingleSnapshotWhenDue() {
        settings(true, 60);
        when(snapshotStore.get()).thenReturn(Mono.just(snapshot("2026-01-01T00:00:00Z")));
        when(accountService.sync()).thenReturn(Mono.just(emptyResult()));

        StepVerifier.create(coordinator.runDue()).verifyComplete();

        verify(accountService).sync();
    }

    @Test
    void shouldSkipSnapshotThatWasSyncedRecently() {
        settings(true, 180);
        var recent = snapshot("2026-01-02T02:30:00Z");
        when(snapshotStore.get()).thenReturn(Mono.just(recent));
        when(accountService.completeMetadata(recent)).thenReturn(Mono.empty());

        StepVerifier.create(coordinator.runDue()).verifyComplete();

        verify(accountService).completeMetadata(recent);
        verify(accountService, never()).sync();
    }

    @Test
    void shouldBackOffAfterFailedSynchronization() {
        settings(true, 60);
        when(snapshotStore.get()).thenReturn(Mono.just(snapshot(null)));
        when(accountService.sync())
                .thenReturn(Mono.error(new HongguoProtocolException("同步暂时失败")));

        StepVerifier.create(coordinator.runDue()).verifyComplete();
        StepVerifier.create(coordinator.runDue()).verifyComplete();

        verify(accountService, times(1)).sync();
    }

    @Test
    void shouldIgnoreSnapshotWithoutConnectedAccount() {
        settings(true, 60);
        var disconnected = snapshot(null);
        disconnected.getSpec().setConnectedAt(null);
        when(snapshotStore.get()).thenReturn(Mono.just(disconnected));

        StepVerifier.create(coordinator.runDue()).verifyComplete();

        verify(accountService, never()).sync();
    }

    @Test
    void shouldIgnoreWhenNoSnapshotExists() {
        settings(true, 60);
        when(snapshotStore.get()).thenReturn(Mono.empty());

        StepVerifier.create(coordinator.runDue()).verifyComplete();

        verify(accountService, never()).sync();
    }

    private void settings(boolean enabled, int intervalMinutes) {
        var node = JsonNodeFactory.instance.objectNode();
        node.put("enabled", enabled);
        node.put("intervalMinutes", intervalMinutes);
        when(settingFetcher.getSettingValue(HongguoSyncCoordinator.SETTING_GROUP))
                .thenReturn(Mono.just(node));
    }

    private static HongguoSnapshot snapshot(String lastSyncedAt) {
        var snapshot = new HongguoSnapshot();
        snapshot.getSpec().setConnectedAt("2026-01-01T00:00:00Z");
        snapshot.getSpec().setLastSyncedAt(lastSyncedAt);
        return snapshot;
    }

    private static HongguoSyncResult emptyResult() {
        return new HongguoSyncResult(new HongguoSnapshotView(), List.of());
    }
}
