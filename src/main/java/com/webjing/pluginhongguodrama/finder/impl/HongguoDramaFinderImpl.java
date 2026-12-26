package com.webjing.pluginhongguodrama.finder.impl;

import com.webjing.pluginhongguodrama.finder.HongguoDramaFinder;
import com.webjing.pluginhongguodrama.model.HongguoPublicDramaView;
import com.webjing.pluginhongguodrama.model.HongguoRankingView;
import com.webjing.pluginhongguodrama.protocol.HongguoWebsiteRankingClient;
import com.webjing.pluginhongguodrama.service.HongguoPublicDataService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.theme.finders.Finder;

/**
 * Default theme Finder implementation.
 *
 * @author webjing
 * @since 1.0.0
 */
@Finder("hongguoDramaFinder")
@Component
@RequiredArgsConstructor
public class HongguoDramaFinderImpl implements HongguoDramaFinder {
    private final HongguoPublicDataService publicDataService;

    @Override
    public Flux<HongguoPublicDramaView> publicDramas() {
        return publicDataService.listPublicDramas();
    }

    @Override
    public Mono<HongguoPublicDramaView> publicDrama(String publicId) {
        return publicDataService.getPublicDrama(publicId);
    }

    @Override
    public Mono<HongguoRankingView> rankings(String board, int page) {
        return publicDataService.rankings(HongguoWebsiteRankingClient.Board.from(board), page);
    }
}
