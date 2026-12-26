package com.webjing.pluginhongguodrama.endpoint;

import com.webjing.pluginhongguodrama.service.HongguoPublicDataService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import run.halo.app.theme.TemplateNameResolver;
import run.halo.app.theme.router.ModelConst;

/** Renders only the site's explicitly published short drama data. */
@Configuration(proxyBeanMethods = false)
@RequiredArgsConstructor
public class HongguoDramaRouter {
    private final TemplateNameResolver templateNameResolver;
    private final HongguoPublicDataService publicDataService;

    @Bean
    RouterFunction<ServerResponse> hongguoDramaPage() {
        return RouterFunctions.route().GET("/hongguo-drama", request -> Mono.zip(
                        templateNameResolver.resolveTemplateNameOrDefault(request.exchange(),
                                "hongguo-drama-page", "plugin:plugin-hongguo-drama:hongguo-drama-page"),
                        publicDataService.listPublicDramas().collectList())
                .flatMap(result -> ServerResponse.ok().render(result.getT1(), Map.of(
                        ModelConst.TEMPLATE_ID, "plugin:plugin-hongguo-drama:hongguo-drama",
                        ModelConst.NO_CACHE, true,
                        "hongguoPublicDramas", result.getT2())))).build();
    }
}
