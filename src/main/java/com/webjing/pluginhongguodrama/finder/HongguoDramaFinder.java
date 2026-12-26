package com.webjing.pluginhongguodrama.finder;

import com.webjing.pluginhongguodrama.model.HongguoPublicDramaView;
import com.webjing.pluginhongguodrama.model.HongguoRankingView;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Theme-facing Finder API. It only exposes rankings and the site snapshot when explicitly public.
 *
 * @author webjing
 * @since 1.0.0
 */
public interface HongguoDramaFinder {
    /**
     * Lists the site snapshot when at least one section is public.
     *
     * @return public snapshots
     */
    Flux<HongguoPublicDramaView> publicDramas();

    /**
     * Gets one explicitly public snapshot by opaque public identifier.
     *
     * @param publicId opaque identifier from {@link #publicDramas()}
     * @return public snapshot
     */
    Mono<HongguoPublicDramaView> publicDrama(String publicId);

    /**
     * Reads one public Hongguo ranking page.
     *
     * @param board one of {@code all}, {@code real}, {@code comic}, {@code ai}
     * @param page page in {@code 1..100}
     * @return ranking page
     */
    Mono<HongguoRankingView> rankings(String board, int page);
}
