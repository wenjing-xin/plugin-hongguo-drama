package com.webjing.pluginhongguodrama.service;

import com.webjing.pluginhongguodrama.extension.HongguoSnapshot;
import com.webjing.pluginhongguodrama.model.HongguoDataVisibility;
import com.webjing.pluginhongguodrama.model.HongguoLibraryPage;
import com.webjing.pluginhongguodrama.model.HongguoReview;
import com.webjing.pluginhongguodrama.model.HongguoReviewRequest;
import com.webjing.pluginhongguodrama.model.HongguoSnapshotView;
import com.webjing.pluginhongguodrama.model.HongguoSyncResult;
import com.webjing.pluginhongguodrama.protocol.HongguoAccountApiClient;
import com.webjing.pluginhongguodrama.protocol.HongguoCredentials;
import com.webjing.pluginhongguodrama.protocol.HongguoProtocolException;
import com.webjing.pluginhongguodrama.protocol.HongguoWebsiteRankingClient;
import com.webjing.pluginhongguodrama.util.HongguoValues;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

/**
 * Synchronizes and manages the single Hongguo account bound to this Halo site.
 *
 * @author webjing
 * @since 1.0.0
 */
@Service
public class HongguoAccountService {
    private final HongguoLibrary library = new HongguoLibrary(new HongguoWebsiteRankingClient());
    private final HongguoCredentialStore credentialStore;
    private final HongguoSnapshotStore snapshotStore;
    private final HongguoAccountApiClient accountApiClient;
    private final AtomicReference<Mono<HongguoSyncResult>> syncInFlight = new AtomicReference<>();

    @Autowired
    public HongguoAccountService(
            HongguoCredentialStore credentialStore, HongguoSnapshotStore snapshotStore) {
        this(credentialStore, snapshotStore, new HongguoAccountApiClient());
    }

    HongguoAccountService(
            HongguoCredentialStore credentialStore,
            HongguoSnapshotStore snapshotStore,
            HongguoAccountApiClient accountApiClient) {
        this.credentialStore = credentialStore;
        this.snapshotStore = snapshotStore;
        this.accountApiClient = accountApiClient;
    }

    public Mono<HongguoSnapshotView> snapshot() {
        return snapshotStore.get()
                .map(HongguoViewMappers::snapshot)
                .defaultIfEmpty(HongguoViewMappers.snapshot(null));
    }

    public Mono<HongguoLibraryPage> library(String section, int page, int size) {
        return snapshot().flatMap(view -> library.page(view, section, page, size));
    }

    Mono<Void> completeMetadata(HongguoSnapshot snapshot) {
        return library.fill(HongguoViewMappers.snapshot(snapshot), 12)
                .filter(Boolean::booleanValue)
                .flatMap(changed -> snapshotStore.saveExisting(snapshot))
                .then();
    }

    public Mono<HongguoSyncResult> sync() {
        return Mono.defer(() -> {
            var running = syncInFlight.get();
            if (running != null) {
                return running;
            }
            var created = syncNow().cache();
            if (!syncInFlight.compareAndSet(null, created)) {
                return syncInFlight.get();
            }
            return created.doFinally(signal -> syncInFlight.compareAndSet(created, null));
        });
    }

    private Mono<HongguoSyncResult> syncNow() {
        return credentialStore.get()
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.CONFLICT, "请先在后台扫码连接红果账号")))
                .flatMap(credentials -> snapshotStore.getOrCreate().flatMap(existing -> {
                    var warnings = new ArrayList<String>();
                    var state = new SyncState(existing);
                    return section(
                                    accountApiClient.profile(credentials),
                                    profile -> {
                                        state.spec.setAccountId(profile.accountId());
                                        state.spec.setDisplayName(profile.displayName());
                                        state.spec.setAvatarUrl(profile.avatarUrl());
                                        if (state.spec.getConnectedAt() == null
                                                || state.spec.getConnectedAt().isBlank()) {
                                            state.spec.setConnectedAt(Instant.now().toString());
                                        }
                                    },
                                    "账号资料刷新失败，已保留上次资料",
                                    warnings)
                            .then(section(
                                    accountApiClient.history(credentials),
                                    state.spec::setHistory,
                                    "观看记录刷新失败，已保留上次数据",
                                    warnings))
                            .then(section(
                                    accountApiClient.favorites(credentials),
                                    state.spec::setFavorites,
                                    "收藏刷新失败，已保留上次数据",
                                    warnings))
                            .then(section(
                                    accountApiClient.reservations(credentials, true),
                                    state.spec::setReservationsOnline,
                                    "已上线预约刷新失败，已保留上次数据",
                                    warnings))
                            .then(section(
                                    accountApiClient.reservations(credentials, false),
                                    state.spec::setReservationsOffline,
                                    "待上线预约刷新失败，已保留上次数据",
                                    warnings))
                            .then(Mono.defer(() -> {
                                var current = new HongguoSnapshot();
                                current.setSpec(state.spec);
                                var view = HongguoViewMappers.snapshot(current);
                                if (Objects.equals(state.spec.getAccountId(), existing.getSpec().getAccountId())) {
                                    HongguoLibrary.reuseMetadata(HongguoViewMappers.snapshot(existing), view);
                                }
                                return library.fill(view, 12);
                            }))
                            .then(Mono.defer(() -> saveSync(existing.getSpec(), state.spec)))
                            .map(updated -> new HongguoSyncResult(
                                    HongguoViewMappers.snapshot(updated), warnings));
                }))
                .onErrorMap(this::sanitizeSyncError);
    }

    private Mono<HongguoSnapshot> saveSync(
            HongguoSnapshot.SnapshotSpec original, HongguoSnapshot.SnapshotSpec synced) {
        return snapshotStore.get()
                .filter(current -> Objects.equals(original.getAccountId(), current.getSpec().getAccountId())
                        && Objects.equals(original.getConnectedAt(), current.getSpec().getConnectedAt()))
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.CONFLICT, "红果账号连接已变化，请刷新页面")))
                .flatMap(current -> {
                    copyAll(synced, current.getSpec());
                    return snapshotStore.saveExisting(current);
                });
    }

    public Mono<HongguoSyncResult> updateVisibility(HongguoDataVisibility visibility) {
        var safe = normalizeVisibility(visibility);
        return snapshotStore.update(spec -> {
                    spec.setPublicProfile(safe.isProfile());
                    spec.setPublicHistory(safe.isHistory());
                    spec.setPublicFavorites(safe.isFavorites());
                    spec.setPublicReservations(safe.isReservations());
                    spec.setPublicReviews(safe.isReviews());
                })
                .map(snapshot -> new HongguoSyncResult(HongguoViewMappers.snapshot(snapshot), List.of()));
    }

    public Mono<HongguoSyncResult> upsertReview(HongguoReviewRequest request) {
        HongguoReview review;
        try {
            review = validateReview(request);
        } catch (IllegalArgumentException error) {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, error.getMessage()));
        }
        return snapshotStore.update(spec -> {
                    var reviews = new ArrayList<>(spec.getReviews());
                    reviews.removeIf(item -> item.getSeriesId().equals(review.getSeriesId()));
                    reviews.add(review);
                    reviews.sort((left, right) -> Long.compare(right.getUpdatedAt(), left.getUpdatedAt()));
                    spec.setReviews(reviews);
                })
                .map(snapshot -> new HongguoSyncResult(HongguoViewMappers.snapshot(snapshot), List.of()));
    }

    public Mono<HongguoSyncResult> deleteReview(String seriesId) {
        if (!validIdentifier(seriesId)) {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "剧集编号无效"));
        }
        return snapshotStore.update(spec -> {
                    var reviews = new ArrayList<>(spec.getReviews());
                    reviews.removeIf(item -> seriesId.equals(item.getSeriesId()));
                    spec.setReviews(reviews);
                })
                .map(snapshot -> new HongguoSyncResult(HongguoViewMappers.snapshot(snapshot), List.of()));
    }

    public Mono<Void> disconnect() {
        return credentialStore.delete().and(snapshotStore.delete());
    }

    private static <T> Mono<Void> section(
            Mono<T> source,
            Consumer<T> success,
            String warning,
            List<String> warnings) {
        return source.doOnNext(success)
                .onErrorResume(error -> {
                    if (error instanceof HongguoProtocolException protocol && protocol.requiresLogin()) {
                        return Mono.error(protocol);
                    }
                    warnings.add(warning);
                    return Mono.empty();
                })
                .then();
    }

    private static HongguoReview validateReview(HongguoReviewRequest request) {
        if (request == null || !validIdentifier(request.getSeriesId())) {
            throw new IllegalArgumentException("剧集编号无效");
        }
        if (request.getRating() == null || request.getRating() < 1 || request.getRating() > 5) {
            throw new IllegalArgumentException("评分需在 1 到 5 星之间");
        }
        String reviewText = HongguoValues.cleanText(request.getReview(), 2000);
        String title = HongguoValues.cleanText(request.getTitle(), 120);
        if (title.isBlank()) {
            title = "剧集 " + request.getSeriesId();
        }
        return new HongguoReview(
                request.getSeriesId(),
                title,
                HongguoValues.safeImageUrl(request.getCoverUrl()),
                request.getRating(),
                reviewText,
                Instant.now().toEpochMilli());
    }

    private static HongguoDataVisibility normalizeVisibility(HongguoDataVisibility visibility) {
        return visibility == null ? new HongguoDataVisibility() : visibility;
    }

    private static boolean validIdentifier(String value) {
        return value != null && value.matches("[0-9]{1,30}") && !value.matches("0+");
    }

    private static void copyAll(
            HongguoSnapshot.SnapshotSpec source, HongguoSnapshot.SnapshotSpec target) {
        target.setAccountId(source.getAccountId());
        target.setDisplayName(source.getDisplayName());
        target.setAvatarUrl(source.getAvatarUrl());
        target.setConnectedAt(source.getConnectedAt());
        target.setLastSyncedAt(Instant.now().toString());
        target.setHistory(copyList(source.getHistory()));
        target.setFavorites(copyList(source.getFavorites()));
        target.setReservationsOnline(copyList(source.getReservationsOnline()));
        target.setReservationsOffline(copyList(source.getReservationsOffline()));
    }

    private Throwable sanitizeSyncError(Throwable error) {
        if (error instanceof ResponseStatusException || error instanceof HongguoProtocolException) {
            return error;
        }
        return new HongguoProtocolException("红果数据同步失败，请稍后重试");
    }

    private static final class SyncState {
        private final HongguoSnapshot.SnapshotSpec spec;

        private SyncState(HongguoSnapshot snapshot) {
            var original = snapshot.getSpec() == null
                    ? new HongguoSnapshot.SnapshotSpec()
                    : snapshot.getSpec();
            this.spec = new HongguoSnapshot.SnapshotSpec();
            this.spec.setAccountId(original.getAccountId());
            this.spec.setDisplayName(original.getDisplayName());
            this.spec.setAvatarUrl(original.getAvatarUrl());
            this.spec.setConnectedAt(original.getConnectedAt());
            this.spec.setLastSyncedAt(original.getLastSyncedAt());
            this.spec.setPublicProfile(original.isPublicProfile());
            this.spec.setPublicHistory(original.isPublicHistory());
            this.spec.setPublicFavorites(original.isPublicFavorites());
            this.spec.setPublicReservations(original.isPublicReservations());
            this.spec.setPublicReviews(original.isPublicReviews());
            this.spec.setHistory(copyList(original.getHistory()));
            this.spec.setFavorites(copyList(original.getFavorites()));
            this.spec.setReservationsOnline(copyList(original.getReservationsOnline()));
            this.spec.setReservationsOffline(copyList(original.getReservationsOffline()));
            this.spec.setReviews(copyList(original.getReviews()));
        }
    }

    private static <T> List<T> copyList(List<T> value) {
        return value == null ? new ArrayList<>() : new ArrayList<>(value);
    }
}
