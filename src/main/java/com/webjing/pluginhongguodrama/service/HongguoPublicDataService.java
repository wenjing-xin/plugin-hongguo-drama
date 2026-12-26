package com.webjing.pluginhongguodrama.service;

import com.webjing.pluginhongguodrama.extension.HongguoSnapshot;
import com.webjing.pluginhongguodrama.model.HongguoPublicDramaView;
import com.webjing.pluginhongguodrama.model.HongguoRankingView;
import com.webjing.pluginhongguodrama.protocol.HongguoWebsiteRankingClient;
import java.time.Instant;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Applies the public visibility boundary for REST APIs and theme Finders.
 *
 * @author webjing
 * @since 1.0.0
 */
@Service
public class HongguoPublicDataService {
    private static final long RANKING_CACHE_MILLIS = 60_000;
    private final HongguoSnapshotStore snapshotStore;
    private final HongguoWebsiteRankingClient rankingClient;
    private final ConcurrentMap<String, CachedRanking> rankingCache = new ConcurrentHashMap<>();

    @Autowired
    public HongguoPublicDataService(HongguoSnapshotStore snapshotStore) {
        this(snapshotStore, new HongguoWebsiteRankingClient());
    }

    HongguoPublicDataService(
            HongguoSnapshotStore snapshotStore, HongguoWebsiteRankingClient rankingClient) {
        this.snapshotStore = snapshotStore;
        this.rankingClient = rankingClient;
    }

    public Flux<HongguoPublicDramaView> listPublicDramas() {
        return snapshotStore.get().flux()
                .map(HongguoPublicDataService::toPublicView)
                .filter(HongguoPublicDataService::isPublished);
    }

    public Mono<HongguoPublicDramaView> getPublicDrama(String publicId) {
        return snapshotStore.getByPublicId(publicId)
                .map(HongguoPublicDataService::toPublicView)
                .filter(HongguoPublicDataService::isPublished);
    }

    public Mono<com.webjing.pluginhongguodrama.model.HongguoSeries> seriesDetail(String seriesId) {
        if (!com.webjing.pluginhongguodrama.util.HongguoValues.isValidIdentifier(seriesId)) {
            return Mono.error(new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "剧集编号无效"));
        }
        return rankingClient.detail(seriesId)
                .switchIfEmpty(Mono.error(new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "短剧详情不存在")));
    }

    public Mono<HongguoRankingView> rankings(HongguoWebsiteRankingClient.Board board, int page) {
        String key = board.key() + ":" + page;
        long now = System.currentTimeMillis();
        CachedRanking cached = rankingCache.get(key);
        if (cached != null && cached.expiresAt() > now) {
            return Mono.just(cached.value());
        }
        rankingCache.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
        return rankingClient.rank(board, page)
                .doOnNext(value -> rankingCache.put(
                        key, new CachedRanking(value, System.currentTimeMillis() + RANKING_CACHE_MILLIS)));
    }

    static HongguoPublicDramaView toPublicView(HongguoSnapshot snapshot) {
        var spec = snapshot == null || snapshot.getSpec() == null
                ? new com.webjing.pluginhongguodrama.extension.HongguoSnapshot.SnapshotSpec()
                : snapshot.getSpec();
        var visibility = HongguoViewMappers.visibility(snapshot);
        var view = new HongguoPublicDramaView();
        view.setPublicId(HongguoSnapshotStore.PUBLIC_ID);
        view.setDisplayName(visibility.isProfile() ? spec.getDisplayName() : "匿名用户");
        view.setAvatarUrl(visibility.isProfile() ? spec.getAvatarUrl() : "");
        view.setLastSyncedAt(visibility.isProfile() ? spec.getLastSyncedAt() : "");
        view.setVisibility(visibility);
        view.setHistory(visibility.isHistory() ? copyList(spec.getHistory()) : new ArrayList<>());
        view.setFavorites(visibility.isFavorites() ? copyList(spec.getFavorites()) : new ArrayList<>());
        view.setReservationsOnline(visibility.isReservations()
                ? copyList(spec.getReservationsOnline())
                : new ArrayList<>());
        view.setReservationsOffline(visibility.isReservations()
                ? copyList(spec.getReservationsOffline())
                : new ArrayList<>());
        view.setReviews(visibility.isReviews() ? copyList(spec.getReviews()) : new ArrayList<>());
        return view;
    }

    private static <T> ArrayList<T> copyList(java.util.List<T> value) {
        return value == null ? new ArrayList<>() : new ArrayList<>(value);
    }

    private static boolean isPublished(HongguoPublicDramaView view) {
        var visibility = view.getVisibility();
        return visibility.isProfile()
                || visibility.isHistory()
                || visibility.isFavorites()
                || visibility.isReservations()
                || visibility.isReviews();
    }

    private record CachedRanking(HongguoRankingView value, long expiresAt) {
    }
}
