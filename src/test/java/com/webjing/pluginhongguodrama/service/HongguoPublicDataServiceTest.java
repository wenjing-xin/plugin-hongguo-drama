package com.webjing.pluginhongguodrama.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.webjing.pluginhongguodrama.extension.HongguoSnapshot;
import com.webjing.pluginhongguodrama.model.HongguoFavorite;
import com.webjing.pluginhongguodrama.model.HongguoProgress;
import com.webjing.pluginhongguodrama.model.HongguoRankingItem;
import com.webjing.pluginhongguodrama.model.HongguoRankingView;
import com.webjing.pluginhongguodrama.model.HongguoReservation;
import com.webjing.pluginhongguodrama.model.HongguoReview;
import com.webjing.pluginhongguodrama.model.HongguoSeries;
import com.webjing.pluginhongguodrama.protocol.HongguoWebsiteRankingClient;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.extension.Metadata;

@ExtendWith(MockitoExtension.class)
class HongguoPublicDataServiceTest {

    @Mock
    HongguoSnapshotStore snapshotStore;

    @Mock
    HongguoWebsiteRankingClient rankingClient;

    HongguoPublicDataService service;

    @BeforeEach
    void setUp() {
        service = new HongguoPublicDataService(snapshotStore, rankingClient);
    }

    @Test
    void shouldHideAllSensitiveSectionsUnlessExplicitlyPublic() {
        var snapshot = snapshot("a".repeat(40), "123456789");
        snapshot.getSpec().setDisplayName("公开昵称");
        snapshot.getSpec().setAvatarUrl("https://cdn.example.com/avatar.jpg");
        snapshot.getSpec().setPublicProfile(true);
        snapshot.getSpec().setPublicHistory(true);
        snapshot.getSpec().setPublicFavorites(false);
        snapshot.getSpec().setPublicReservations(false);
        snapshot.getSpec().setPublicReviews(false);

        var view = HongguoPublicDataService.toPublicView(snapshot);

        assertEquals("公开昵称", view.getDisplayName());
        assertEquals("https://cdn.example.com/avatar.jpg", view.getAvatarUrl());
        assertEquals(1, view.getHistory().size());
        assertTrue(view.getFavorites().isEmpty());
        assertTrue(view.getReservationsOnline().isEmpty());
        assertTrue(view.getReservationsOffline().isEmpty());
        assertTrue(view.getReviews().isEmpty());
        assertEquals(40, view.getPublicId().length());
    }

    @Test
    void shouldUseAnonymousProfileWhenProfileIsPrivate() {
        var opaqueOwner = "b".repeat(40);
        var snapshot = snapshot(opaqueOwner, "123456789");
        snapshot.getSpec().setDisplayName("不应公开");
        snapshot.getSpec().setAvatarUrl("https://cdn.example.com/avatar.jpg");
        snapshot.getSpec().setPublicFavorites(true);

        var view = HongguoPublicDataService.toPublicView(snapshot);

        assertEquals("匿名用户", view.getDisplayName());
        assertEquals("", view.getAvatarUrl());
        assertEquals("", view.getLastSyncedAt());
        assertEquals(1, view.getFavorites().size());
        assertEquals(HongguoSnapshotStore.PUBLIC_ID, view.getPublicId());
    }

    @Test
    void shouldListTheSingleSnapshotWhenAtLeastOneSectionIsPublic() {
        var hidden = snapshot("hidden-user", "123456789");
        var published = snapshot("published-user", "223456789");
        published.getSpec().setPublicReviews(true);
        when(snapshotStore.get()).thenReturn(Mono.just(published));

        StepVerifier.create(service.listPublicDramas())
                .assertNext(view -> assertEquals("匿名用户", view.getDisplayName()))
                .verifyComplete();

        when(snapshotStore.get()).thenReturn(Mono.just(hidden));
        StepVerifier.create(service.listPublicDramas()).verifyComplete();
    }

    @Test
    void shouldRejectMalformedPublicIdWithoutAccessingStore() {
        when(snapshotStore.getByPublicId("../private")).thenReturn(Mono.empty());

        StepVerifier.create(service.getPublicDrama("../private")).verifyComplete();

        verify(snapshotStore).getByPublicId("../private");
    }

    @Test
    void shouldReadOnePublicSeriesDetailAndRejectInvalidId() {
        var series = new HongguoSeries("123456789", "详情短剧", "https://cdn.example.com/detail.jpg", "剧情简介", "全 80 集", "都市");
        when(rankingClient.detail("123456789")).thenReturn(Mono.just(series));
        StepVerifier.create(service.seriesDetail("123456789"))
                .assertNext(value -> assertEquals("详情短剧", value.getTitle()))
                .verifyComplete();
        StepVerifier.create(service.seriesDetail("bad"))
                .expectError(org.springframework.web.server.ResponseStatusException.class)
                .verify();
        verify(rankingClient).detail("123456789");
    }

    @Test
    void shouldLoadAndCachePublicRankingPage() {
        var ranking = new HongguoRankingView(
                "all",
                "综合",
                1,
                1,
                List.of(new HongguoRankingItem(
                        1,
                        "123456789",
                        "热播短剧",
                        "https://cdn.example.com/cover.jpg",
                        "简介",
                        "100 万",
                        80,
                        9.1)));
        when(rankingClient.rank(HongguoWebsiteRankingClient.Board.ALL, 1))
                .thenReturn(Mono.just(ranking));

        StepVerifier.create(service.rankings(HongguoWebsiteRankingClient.Board.ALL, 1))
                .expectNextCount(1)
                .verifyComplete();
        StepVerifier.create(service.rankings(HongguoWebsiteRankingClient.Board.ALL, 1))
                .assertNext(value -> assertEquals("热播短剧", value.getItems().get(0).getTitle()))
                .verifyComplete();

        verify(rankingClient, times(1)).rank(HongguoWebsiteRankingClient.Board.ALL, 1);
    }

    static HongguoSnapshot snapshot(String owner, String accountId) {
        var series = new HongguoSeries(
                accountId,
                "测试短剧",
                "https://cdn.example.com/cover.jpg",
                "简介",
                "全 80 集",
                "都市");
        var snapshot = new HongguoSnapshot();
        var metadata = new Metadata();
        metadata.setName(HongguoSnapshotStore.RESOURCE_NAME);
        snapshot.setMetadata(metadata);
        var spec = snapshot.getSpec();
        spec.setAccountId(accountId);
        spec.setDisplayName("默认昵称");
        spec.setLastSyncedAt("2026-01-02T03:04:05Z");
        spec.setHistory(List.of(new HongguoProgress(series, accountId, 1, 1000, 2000, 1L, 80)));
        spec.setFavorites(List.of(new HongguoFavorite(series, 2L)));
        spec.setReservationsOnline(List.of(new HongguoReservation(series, true, 3L, "", "1", 1)));
        spec.setReservationsOffline(List.of(new HongguoReservation(series, false, 4L, "待上线", "2", 1)));
        spec.setReviews(List.of(new HongguoReview(accountId, "测试短剧", "", 5, "好看", 5L)));
        return snapshot;
    }
}
