package com.webjing.pluginhongguodrama.endpoint;

import static org.springdoc.core.fn.builders.apiresponse.Builder.responseBuilder;
import static org.springdoc.core.fn.builders.parameter.Builder.parameterBuilder;
import static org.springdoc.core.fn.builders.requestbody.Builder.requestBodyBuilder;

import com.webjing.pluginhongguodrama.model.HongguoDataVisibility;
import com.webjing.pluginhongguodrama.model.HongguoLibraryPage;
import com.webjing.pluginhongguodrama.model.HongguoQrPoll;
import com.webjing.pluginhongguodrama.model.HongguoQrStart;
import com.webjing.pluginhongguodrama.model.HongguoRankingView;
import com.webjing.pluginhongguodrama.model.HongguoReviewRequest;
import com.webjing.pluginhongguodrama.model.HongguoSnapshotView;
import com.webjing.pluginhongguodrama.model.HongguoSyncResult;
import com.webjing.pluginhongguodrama.model.HongguoSeries;
import com.webjing.pluginhongguodrama.protocol.HongguoProtocolException;
import com.webjing.pluginhongguodrama.protocol.HongguoWebsiteRankingClient;
import com.webjing.pluginhongguodrama.service.HongguoAccountService;
import com.webjing.pluginhongguodrama.service.HongguoPublicDataService;
import com.webjing.pluginhongguodrama.service.HongguoQrLoginService;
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
 * Console endpoints for connecting and managing the site's single Hongguo account.
 *
 * @author webjing
 * @since 1.0.0
 */
@Component
@RequiredArgsConstructor
public class HongguoConsoleEndpoint implements CustomEndpoint {
    private final HongguoQrLoginService qrLoginService;
    private final HongguoAccountService accountService;
    private final HongguoPublicDataService publicDataService;

    @Override
    public RouterFunction<ServerResponse> endpoint() {
        String tag = groupVersion() + "/HongguoDramaConsole";
        return SpringdocRouteBuilder.route()
                .GET(
                        "hongguo-account",
                        this::status,
                        builder -> builder.operationId("GetHongguoAccount")
                                .tag(tag)
                                .description("Get the site's Hongguo connection status and snapshot.")
                                .response(responseBuilder().implementation(HongguoSnapshotView.class)))
                .GET(
                        "hongguo-account/library",
                        this::library,
                        builder -> builder.operationId("ListHongguoLibrary")
                                .tag(tag)
                                .description("Page through a section of the synced library.")
                                .parameter(parameterBuilder().name("section").in(ParameterIn.QUERY)
                                        .required(false).implementation(String.class))
                                .parameter(parameterBuilder().name("page").in(ParameterIn.QUERY)
                                        .required(false).implementation(Integer.class))
                                .parameter(parameterBuilder().name("size").in(ParameterIn.QUERY)
                                        .required(false).implementation(Integer.class))
                                .response(responseBuilder().implementation(HongguoLibraryPage.class)))
                .DELETE(
                        "hongguo-account",
                        this::disconnect,
                        builder -> builder.operationId("DisconnectHongguoAccount")
                                .tag(tag)
                                .description("Delete the site's Hongguo credentials and snapshot.")
                                .response(responseBuilder().implementation(Void.class)))
                .POST(
                        "hongguo-account/qr",
                        this::startQr,
                        builder -> builder.operationId("StartHongguoQrLogin")
                                .tag(tag)
                                .description("Create a short-lived QR login challenge.")
                                .response(responseBuilder().implementation(HongguoQrStart.class)))
                .GET(
                        "hongguo-account/qr",
                        this::pollQr,
                        builder -> builder.operationId("PollHongguoQrLogin")
                                .tag(tag)
                                .parameter(parameterBuilder()
                                        .name("attemptId")
                                        .in(ParameterIn.QUERY)
                                        .required(true)
                                        .implementation(String.class))
                                .response(responseBuilder().implementation(HongguoQrPoll.class)))
                .POST(
                        "hongguo-account/sync",
                        this::sync,
                        builder -> builder.operationId("SyncHongguoAccount")
                                .tag(tag)
                                .description("Read profile, history, favorites, and reservations from Hongguo.")
                                .response(responseBuilder().implementation(HongguoSyncResult.class)))
                .PUT(
                        "hongguo-account/visibility",
                        this::updateVisibility,
                        builder -> builder.operationId("UpdateHongguoVisibility")
                                .tag(tag)
                                .description("Choose which sections are public to theme APIs.")
                                .requestBody(requestBodyBuilder()
                                        .required(true)
                                        .implementation(HongguoDataVisibility.class))
                                .response(responseBuilder().implementation(HongguoSyncResult.class)))
                .PUT(
                        "hongguo-account/reviews",
                        this::upsertReview,
                        builder -> builder.operationId("UpsertHongguoReview")
                                .tag(tag)
                                .requestBody(requestBodyBuilder()
                                        .required(true)
                                        .implementation(HongguoReviewRequest.class))
                                .response(responseBuilder().implementation(HongguoSyncResult.class)))
                .DELETE(
                        "hongguo-account/reviews",
                        this::deleteReview,
                        builder -> builder.operationId("DeleteHongguoReview")
                                .tag(tag)
                                .parameter(parameterBuilder()
                                        .name("seriesId")
                                        .in(ParameterIn.QUERY)
                                        .required(true)
                                        .implementation(String.class))
                                .response(responseBuilder().implementation(HongguoSyncResult.class)))
                .GET(
                        "hongguo-account/series",
                        this::seriesDetail,
                        builder -> builder.operationId("GetHongguoSeriesDetail")
                                .tag(tag)
                                .description("Read one public Hongguo short drama detail.")
                                .parameter(parameterBuilder().name("seriesId").in(ParameterIn.QUERY)
                                        .required(true).implementation(String.class))
                                .response(responseBuilder().implementation(HongguoSeries.class)))
                .GET(
                        "hongguo-account/rankings",
                        this::rankings,
                        builder -> builder.operationId("GetHongguoRankings")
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
        return GroupVersion.parseAPIVersion("console.api.hongguo.webjing.com/v1alpha1");
    }

    private Mono<ServerResponse> status(ServerRequest request) {
        return accountService.snapshot()
                .flatMap(value -> ServerResponse.ok().bodyValue(value));
    }

    private Mono<ServerResponse> library(ServerRequest request) {
        try {
            String section = request.queryParam("section").orElse("history");
            int page = Integer.parseInt(request.queryParam("page").orElse("1"));
            int size = Integer.parseInt(request.queryParam("size").orElse("12"));
            return accountService.library(section, page, size)
                    .flatMap(value -> ServerResponse.ok().bodyValue(value));
        } catch (NumberFormatException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "页码和每页条数必须为整数");
        }
    }

    private Mono<ServerResponse> disconnect(ServerRequest request) {
        return accountService.disconnect().then(ServerResponse.noContent().build());
    }

    private Mono<ServerResponse> startQr(ServerRequest request) {
        return qrLoginService.start()
                .onErrorMap(HongguoProtocolException.class, this::loginFailure)
                .flatMap(value -> ServerResponse.ok().bodyValue(value));
    }

    private Mono<ServerResponse> pollQr(ServerRequest request) {
        String attemptId = request.queryParam("attemptId")
                .filter(value -> !value.isBlank())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "缺少登录二维码标识"));
        return qrLoginService.poll(attemptId)
                .onErrorMap(HongguoProtocolException.class, this::loginFailure)
                .flatMap(value -> ServerResponse.ok().bodyValue(value));
    }

    private ResponseStatusException loginFailure(HongguoProtocolException failure) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, failure.getMessage());
    }

    private Mono<ServerResponse> sync(ServerRequest request) {
        return accountService.sync()
                .flatMap(value -> ServerResponse.ok().bodyValue(value));
    }

    private Mono<ServerResponse> updateVisibility(ServerRequest request) {
        return request.bodyToMono(HongguoDataVisibility.class)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "请求体不能为空")))
                .flatMap(accountService::updateVisibility)
                .flatMap(value -> ServerResponse.ok().bodyValue(value));
    }

    private Mono<ServerResponse> upsertReview(ServerRequest request) {
        return request.bodyToMono(HongguoReviewRequest.class)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "请求体不能为空")))
                .flatMap(accountService::upsertReview)
                .flatMap(value -> ServerResponse.ok().bodyValue(value));
    }

    private Mono<ServerResponse> deleteReview(ServerRequest request) {
        String seriesId = request.queryParam("seriesId")
                .filter(value -> !value.isBlank())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "缺少剧集编号"));
        return accountService.deleteReview(seriesId)
                .flatMap(value -> ServerResponse.ok().bodyValue(value));
    }

    private Mono<ServerResponse> seriesDetail(ServerRequest request) {
        String seriesId = request.queryParam("seriesId")
                .filter(value -> !value.isBlank())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少剧集编号"));
        return publicDataService.seriesDetail(seriesId)
                .flatMap(value -> ServerResponse.ok().bodyValue(value));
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
