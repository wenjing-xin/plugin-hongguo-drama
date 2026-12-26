package com.webjing.pluginhongguodrama.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.webjing.pluginhongguodrama.model.HongguoFavorite;
import com.webjing.pluginhongguodrama.model.HongguoProgress;
import com.webjing.pluginhongguodrama.model.HongguoReservation;
import com.webjing.pluginhongguodrama.model.HongguoSeries;
import com.webjing.pluginhongguodrama.model.HongguoSnapshotView;
import com.webjing.pluginhongguodrama.protocol.HongguoWebsiteRankingClient;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

class HongguoLibraryTest {
    private final HongguoWebsiteRankingClient website = mock(HongguoWebsiteRankingClient.class);
    private final HongguoLibrary library = new HongguoLibrary(website);
    private final HongguoSnapshotView source = new HongguoSnapshotView();

    @Test
    void fetchesOnlyTheSelectedPageAndSharesResultsBetweenSections() {
        source.setHistory(List.of(progress("1"), progress("2"), progress("3")));
        source.setFavorites(List.of(new HongguoFavorite(progress("3").getSeries(), 0)));
        when(website.detail("3")).thenReturn(Mono.just(series("3")));
        var result = library.page(source, "history", 999, 2).block();
        assertEquals(2, result.page());
        assertEquals(3, result.total());
        assertEquals(1, result.favoritesCount());
        assertEquals(1, result.snapshot().getHistory().size());
        assertEquals(series("3"), result.snapshot().getHistory().getFirst().getSeries());
        assertTrue(result.snapshot().getFavorites().isEmpty());
        assertEquals(series("3"), library.page(source, "favorites", 1, 2).block()
                .snapshot().getFavorites().getFirst().getSeries());
        verify(website).detail("3");
        verifyNoMoreInteractions(website);
    }

    @Test
    void paginatesAcrossReservationGroupsAndHandlesEmptyPages() {
        var offline = new HongguoReservation(series("1"), false, 0, "", "1", null);
        var online = new HongguoReservation(series("2"), true, 0, "", "2", null);
        source.setReservationsOffline(List.of(offline));
        source.setReservationsOnline(List.of(online, new HongguoReservation(series("3"), true, 0, "", "3", null)));
        var result = library.page(source, "reservations", 1, 2).block();
        assertEquals(3, result.total());
        assertEquals(List.of(offline), result.snapshot().getReservationsOffline());
        assertEquals(List.of(online), result.snapshot().getReservationsOnline());
        var end = library.page(source, "reservations", 2, 2).block().snapshot();
        assertTrue(end.getReservationsOffline().isEmpty());
        assertEquals("3", end.getReservationsOnline().getFirst().getItemId());
        assertEquals(1, library.page(source, "reviews", 2, 12).block().page());
        assertThrows(ResponseStatusException.class, () -> library.page(source, "history", 0, 1));
        assertThrows(ResponseStatusException.class, () -> library.page(source, "favorites", 1, 49));
        assertThrows(ResponseStatusException.class, () -> library.page(source, "other", 1, 12));
    }

    @Test
    void skipsFailedLookupsOnNextBatchAndRetainsAvailableFields() {
        source.setHistory(List.of(progress("1"), progress("2")));
        var second = source.getHistory().getLast().getSeries();
        second.setTitle("已有剧名");
        second.setCoverUrl("https://example.com/old?x-expires=1");
        when(website.detail("1")).thenReturn(Mono.error(new IllegalStateException()));
        when(website.detail("2")).thenReturn(Mono.just(series("2")));
        assertEquals(false, library.fill(source, 1).block());
        assertEquals(true, library.fill(source, 1).block());
        assertEquals("已有剧名", second.getTitle());
        assertEquals(series("2").getCoverUrl(), second.getCoverUrl());
        verify(website).detail("1");
        verify(website).detail("2");
    }

    @Test
    void persistsPartialResultsAndReusesThemWithoutBlockingTheNextBatch() {
        source.setHistory(List.of(progress("1"), progress("2")));
        var partial = series("1");
        partial.setCoverUrl("");
        when(website.detail("1")).thenReturn(Mono.just(partial));
        when(website.detail("2")).thenReturn(Mono.just(series("2")));
        assertTrue(library.fill(source, 1).block());
        assertEquals(partial, source.getHistory().getFirst().getSeries());
        source.setFavorites(List.of(new HongguoFavorite(progress("1").getSeries(), 0)));
        assertTrue(library.fill(source, 1).block());
        assertEquals(partial, source.getFavorites().getFirst().getSeries());
        assertEquals(series("2"), source.getHistory().getLast().getSeries());
        verify(website).detail("1");
    }

    @Test
    void preservesMetadataWhenSyncReturnsOnlyIds() {
        source.setHistory(List.of(progress("2")));
        source.getHistory().getFirst().setSeries(series("2"));
        source.setFavorites(List.of(new HongguoFavorite(progress("2").getSeries(), 0)));
        var next = new HongguoSnapshotView();
        next.setHistory(List.of(progress("2")));
        HongguoLibrary.reuseMetadata(source, next);
        assertEquals(series("2"), next.getHistory().getFirst().getSeries());
    }

    private static HongguoProgress progress(String id) {
        var series = new HongguoSeries(id, "剧集 " + id, "", "", "", "");
        return new HongguoProgress(series, id, 0, 0, 0, 0, 0);
    }

    private static HongguoSeries series(String id) {
        return new HongguoSeries(id, "春日来信", "https://example.com/cover.jpg", "", "全 3 集", "");
    }
}
