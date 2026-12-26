package com.webjing.pluginhongguodrama.endpoint;

import static org.springdoc.core.fn.builders.apiresponse.Builder.responseBuilder;
import static org.springdoc.core.fn.builders.parameter.Builder.parameterBuilder;

import com.webjing.pluginhongguodrama.model.HongguoPublicDramaView;
import com.webjing.pluginhongguodrama.model.HongguoRankingView;
import com.webjing.pluginhongguodrama.protocol.HongguoWebsiteRankingClient;
import com.webjing.pluginhongguodrama.service.HongguoPublicDataService;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import lombok.RequiredArgsConstructor;
import org.springdoc.webflux.core.fn.SpringdocRouteBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.endpoint.CustomEndpoint;
import run.halo.app.extension.GroupVersion;

/**
 * Anonymous read-only API for explicitly public Hongguo data.
 *
 * @author webjing
 * @since 1.0.0
 */
@Component
@RequiredArgsConstructor
public class HongguoPublicEndpoint implements CustomEndpoint {
    private final HongguoPublicDataService publicDataService;

    @Override
    public RouterFunction<ServerResponse> endpoint() {
        String tag = groupVersion() + "/HongguoDramaPublic";
        return SpringdocRouteBuilder.route()
                .GET(
                        "hongguo-dramas",
                        this::listPublic,
                        builder -> builder.operationId("ListPublicHongguoDramas")
                                .tag(tag)
                                .description("List the site's explicitly public Hongguo drama snapshot.")
                                .response(responseBuilder().implementation(HongguoPublicDramaView[].class)))
                .GET(
                        "hongguo-dramas/{publicId}",
                        this::getPublic,
                        builder -> builder.operationId("GetPublicHongguoDrama")
                                .tag(tag)
                                .parameter(parameterBuilder()
                                        .name("publicId")
                                        .in(ParameterIn.PATH)
                                        .required(true)
                                        .implementation(String.class))
                                .response(responseBuilder().implementation(HongguoPublicDramaView.class)))
                .GET(
                        "hongguo-rankings",
                        this::rankings,
                        builder -> builder.operationId("GetPublicHongguoRankings")
                                .tag(tag)
                                .parameter(parameterBuilder()
                                        .name("board")
                                        .in(ParameterIn.QUERY)
                                        .required(false)
                                        .implementation(String.class))
                                .parameter(parameterBuilder()
                                        .name("page")
                                        .in(ParameterIn.QUERY)
                                        .required(false)
                                        .implementation(Integer.class))
                                .response(responseBuilder().implementation(HongguoRankingView.class)))
                .build();
    }

    @Override
    public GroupVersion groupVersion() {
        return GroupVersion.parseAPIVersion("api.hongguo.webjing.com/v1alpha1");
    }

    private Mono<ServerResponse> listPublic(ServerRequest request) {
        return publicDataService.listPublicDramas()
                .collectList()
                .flatMap(value -> ServerResponse.ok().bodyValue(value));
    }

    private Mono<ServerResponse> getPublic(ServerRequest request) {
        return publicDataService.getPublicDrama(request.pathVariable("publicId"))
                .flatMap(value -> ServerResponse.ok().bodyValue(value))
                .switchIfEmpty(ServerResponse.notFound().build());
    }

    private Mono<ServerResponse> rankings(ServerRequest request) {
        try {
            var board = HongguoWebsiteRankingClient.Board.from(
                    request.queryParam("board").orElse("all"));
            int page = parsePage(request.queryParam("page").orElse("1"));
            return publicDataService.rankings(board, page)
                    .flatMap(value -> ServerResponse.ok().bodyValue(value));
        } catch (RuntimeException error) {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, error.getMessage()));
        }
    }

    private static int parsePage(String value) {
        try {
            int page = Integer.parseInt(value);
            if (page < 1 || page > 100) {
                throw new NumberFormatException();
            }
            return page;
        } catch (NumberFormatException error) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "榜单页码需在 1 到 100 之间");
        }
    }
}
