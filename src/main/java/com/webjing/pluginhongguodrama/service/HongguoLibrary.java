package com.webjing.pluginhongguodrama.service;

import com.webjing.pluginhongguodrama.model.HongguoLibraryPage;
import com.webjing.pluginhongguodrama.model.HongguoReview;
import com.webjing.pluginhongguodrama.model.HongguoSeries;
import com.webjing.pluginhongguodrama.model.HongguoSnapshotView;
import com.webjing.pluginhongguodrama.protocol.HongguoWebsiteRankingClient;
import com.webjing.pluginhongguodrama.util.HongguoValues;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Page the stored snapshot first, then resolve only missing public metadata. */
final class HongguoLibrary {
    private static final Pattern EXPIRES = Pattern.compile("[?&]x-expires=([0-9]{1,12})(?:&|$)");
    private final HongguoWebsiteRankingClient website;
    private final Map<String, Lookup> cache = new LinkedHashMap<>();

    private record Lookup(Instant expiresAt, Mono<HongguoSeries> result) {
    }

    HongguoLibrary(HongguoWebsiteRankingClient website) {
        this.website = website;
    }

    Mono<HongguoLibraryPage> page(HongguoSnapshotView source, String section, int page, int size) {
        if (page < 1 || size < 1 || size > 48) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "页码从 1 开始，每页条数为 1 到 48");
        }
        int history = source.getHistory().size();
        int favorites = source.getFavorites().size();
        int offline = source.getReservationsOffline().size();
        int reservations = offline + source.getReservationsOnline().size();
        int reviews = source.getReviews().size();
        int total = switch (section) {
            case "history" -> history;
            case "favorites" -> favorites;
            case "reservations" -> reservations;
            case "reviews" -> reviews;
            case "rankings" -> 0;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "无效的短剧栏目");
        };
        int current = Math.min(page, Math.max(1, (total + size - 1) / size));
        int from = (current - 1) * size;
        int to = Math.min(from + size, total);
        var view = new HongguoSnapshotView();
        view.setAccount(source.getAccount());
        switch (section) {
            case "history" -> view.setHistory(source.getHistory().subList(from, to));
            case "favorites" -> view.setFavorites(source.getFavorites().subList(from, to));
            case "reservations" -> {
                view.setReservationsOffline(source.getReservationsOffline()
                        .subList(Math.min(from, offline), Math.min(to, offline)));
                view.setReservationsOnline(source.getReservationsOnline()
                        .subList(Math.max(0, from - offline), Math.max(0, to - offline)));
            }
            case "reviews" -> view.setReviews(source.getReviews().subList(from, to));
            default -> { /* Rankings are queried from the public board. */ }
        }
        var result = new HongguoLibraryPage(view, current, size, total, history, favorites, reservations,
                reviews, source.getReviews().stream().map(HongguoReview::getSeriesId).toList());
        return fill(view, size).thenReturn(result);
    }

    private static List<HongguoSeries> series(HongguoSnapshotView view) {
        var rows = new ArrayList<HongguoSeries>();
        view.getHistory().forEach(item -> rows.add(item.getSeries()));
        view.getFavorites().forEach(item -> rows.add(item.getSeries()));
        view.getReservationsOffline().forEach(item -> rows.add(item.getSeries()));
        view.getReservationsOnline().forEach(item -> rows.add(item.getSeries()));
        return rows;
    }

    private static boolean needsTitle(HongguoSeries series) {
        return series.getTitle() == null || series.getTitle().isBlank()
                || series.getTitle().equals("剧集 " + series.getId());
    }

    private static boolean needsCover(HongguoSeries series) {
        String url = series.getCoverUrl();
        if (url == null || url.isBlank()) return true;
        var expires = EXPIRES.matcher(url);
        return expires.find() && Long.parseLong(expires.group(1)) <= Instant.now().getEpochSecond() + 3600;
    }

    private static boolean missing(HongguoSeries series) {
        return needsTitle(series) || needsCover(series);
    }

    private static void patch(HongguoSeries row, HongguoSeries detail) {
        if (detail == null || !row.getId().equals(detail.getId())) return;
        if (needsTitle(row) && !needsTitle(detail)) row.setTitle(detail.getTitle());
        if (needsCover(row) && !needsCover(detail)) row.setCoverUrl(detail.getCoverUrl());
        if (row.getBadge() == null || row.getBadge().isBlank()) row.setBadge(detail.getBadge());
        if (row.getDescription() == null || row.getDescription().isBlank()) row.setDescription(detail.getDescription());
        if (row.getTags() == null || row.getTags().isBlank()) row.setTags(detail.getTags());
    }

    static void reuseMetadata(HongguoSnapshotView previous, HongguoSnapshotView current) {
        var known = new LinkedHashMap<String, HongguoSeries>();
        for (var row : series(previous)) {
            patch(row, known.get(row.getId()));
            known.put(row.getId(), row);
        }
        var rows = series(current);
        for (var row : rows) {
            patch(row, known.get(row.getId()));
            known.put(row.getId(), row);
        }
        rows.forEach(row -> patch(row, known.get(row.getId())));
    }

    Mono<Boolean> fill(HongguoSnapshotView view, int limit) {
        var rows = series(view);
        var ids = rows.stream()
                .filter(HongguoLibrary::missing)
                .map(HongguoSeries::getId)
                .filter(HongguoValues::isValidIdentifier)
                .distinct()
                .toList();
        return Flux.defer(() -> Flux.fromIterable(lookups(ids, limit)))
                .flatMap(request -> request, 4)
                .take(Duration.ofSeconds(9))
                .collectMap(HongguoSeries::getId)
                .map(details -> {
                    boolean changed = false;
                    for (var row : rows) {
                        var detail = details.get(row.getId());
                        if (detail == null || !missing(row)) {
                            continue;
                        }
                        changed |= (needsTitle(row) && !needsTitle(detail))
                                || (needsCover(row) && !needsCover(detail));
                        patch(row, detail);
                    }
                    return changed;
                });
    }

    // Cache partial and failed responses too. Only new requests consume the batch budget.
    private synchronized List<Mono<HongguoSeries>> lookups(List<String> ids, int limit) {
        var requests = new ArrayList<Mono<HongguoSeries>>();
        var now = Instant.now();
        cache.values().removeIf(entry -> !entry.expiresAt().isAfter(now));
        for (var id : ids) {
            var entry = cache.get(id);
            if (entry != null) {
                requests.add(entry.result());
            } else if (limit > 0) {
                limit--;
                requests.add(Mono.defer(() -> lookup(id)));
            }
        }
        return requests;
    }

    private synchronized Mono<HongguoSeries> lookup(String id) {
        var entry = cache.get(id);
        if (entry != null) {
            return entry.result();
        }
        var result = Mono.defer(() -> website.detail(id))
                .timeout(Duration.ofSeconds(4))
                .onErrorResume(error -> Mono.empty())
                .cache();
        if (cache.size() >= 1024) {
            cache.remove(cache.keySet().iterator().next());
        }
        cache.put(id, new Lookup(Instant.now().plus(Duration.ofMinutes(30)), result));
        return result;
    }
}
