package com.webjing.pluginhongguodrama.service;

import com.webjing.pluginhongguodrama.extension.HongguoSnapshot;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import run.halo.app.plugin.ReactiveSettingFetcher;
import tools.jackson.databind.JsonNode;

/**
 * Refreshes the site's single connected Hongguo snapshot on a configurable schedule.
 *
 * @author webjing
 * @since 1.0.0
 */
@Slf4j
@Component
public class HongguoSyncCoordinator {
    static final String SETTING_GROUP = "sync";
    private static final long TICK_SECONDS = 60;
    private static final int DEFAULT_INTERVAL_MINUTES = 360;

    private final ReactiveSettingFetcher settingFetcher;
    private final HongguoSnapshotStore snapshotStore;
    private final HongguoAccountService accountService;
    private final Clock clock;
    private final AtomicBoolean running = new AtomicBoolean();
    private volatile Instant retryAfter;
    private ScheduledExecutorService executor;

    @Autowired
    public HongguoSyncCoordinator(
            ReactiveSettingFetcher settingFetcher,
            HongguoSnapshotStore snapshotStore,
            HongguoAccountService accountService) {
        this(settingFetcher, snapshotStore, accountService, Clock.systemUTC());
    }

    HongguoSyncCoordinator(
            ReactiveSettingFetcher settingFetcher,
            HongguoSnapshotStore snapshotStore,
            HongguoAccountService accountService,
            Clock clock) {
        this.settingFetcher = settingFetcher;
        this.snapshotStore = snapshotStore;
        this.accountService = accountService;
        this.clock = clock;
    }

    public synchronized void start() {
        if (executor != null && !executor.isShutdown()) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            var thread = new Thread(runnable, "hongguo-drama-sync");
            thread.setDaemon(true);
            return thread;
        });
        executor.scheduleWithFixedDelay(
                this::scheduleTick, TICK_SECONDS, TICK_SECONDS, TimeUnit.SECONDS);
    }

    public synchronized void stop() {
        if (executor == null) {
            return;
        }
        executor.shutdownNow();
        executor = null;
    }

    @PreDestroy
    void destroy() {
        stop();
    }

    private void scheduleTick() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        runDue()
                .subscribeOn(Schedulers.boundedElastic())
                .doFinally(signal -> running.set(false))
                .subscribe(
                        ignored -> {
                        },
                        error -> log.warn("Scheduled Hongguo synchronization failed"));
    }

    Mono<Void> runDue() {
        return settings().flatMap(settings -> {
            if (!settings.enabled()) {
                return Mono.empty();
            }
            Instant now = Instant.now(clock);
            if (retryAfter != null && retryAfter.isAfter(now)) {
                return Mono.empty();
            }
            return snapshotStore
                    .get()
                    .filter(HongguoSyncCoordinator::eligible)
                    .flatMap(snapshot -> {
                        if (!isDue(snapshot, settings, now)) {
                            return accountService.completeMetadata(snapshot);
                        }
                        return accountService.sync()
                            .doOnSuccess(result -> {
                                retryAfter = null;
                                log.info("Scheduled Hongguo synchronization completed");
                            })
                            .onErrorResume(error -> {
                                retryAfter = now.plus(Duration.ofMinutes(
                                        Math.min(settings.intervalMinutes(), 60)));
                                log.warn("Scheduled Hongguo synchronization skipped");
                                return Mono.empty();
                            })
                            .then();
                    });
        });
    }

    private Mono<SyncSettings> settings() {
        return settingFetcher
                .getSettingValue(SETTING_GROUP)
                .map(HongguoSyncCoordinator::parseSettings)
                .defaultIfEmpty(SyncSettings.defaults());
    }

    private boolean isDue(HongguoSnapshot snapshot, SyncSettings settings, Instant now) {
        Instant lastSynced = lastSyncedAtInstant(snapshot);
        return lastSynced == null
                || !lastSynced.plus(Duration.ofMinutes(settings.intervalMinutes())).isAfter(now);
    }

    private static boolean eligible(HongguoSnapshot snapshot) {
        if (snapshot == null || snapshot.getSpec() == null) {
            return false;
        }
        return snapshot.getSpec().getConnectedAt() != null
                && !snapshot.getSpec().getConnectedAt().isBlank();
    }

    private static String lastSyncedAt(HongguoSnapshot snapshot) {
        if (snapshot == null || snapshot.getSpec() == null) {
            return null;
        }
        var value = snapshot.getSpec().getLastSyncedAt();
        return value == null || value.isBlank() ? null : value;
    }

    private static Instant lastSyncedAtInstant(HongguoSnapshot snapshot) {
        var value = lastSyncedAt(snapshot);
        if (value == null) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException error) {
            return null;
        }
    }

    private static SyncSettings parseSettings(JsonNode node) {
        boolean enabled = node.path("enabled").asBoolean(true);
        int intervalMinutes = clamp(
                node.path("intervalMinutes").asInt(DEFAULT_INTERVAL_MINUTES), 15, 10_080);
        return new SyncSettings(enabled, intervalMinutes);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }

    private record SyncSettings(boolean enabled, int intervalMinutes) {
        private static SyncSettings defaults() {
            return new SyncSettings(true, DEFAULT_INTERVAL_MINUTES);
        }
    }
}
