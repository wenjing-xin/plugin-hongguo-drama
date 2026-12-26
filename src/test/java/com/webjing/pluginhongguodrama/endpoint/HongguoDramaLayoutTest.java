package com.webjing.pluginhongguodrama.endpoint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.webjing.pluginhongguodrama.model.HongguoDataVisibility;
import com.webjing.pluginhongguodrama.model.HongguoFavorite;
import com.webjing.pluginhongguodrama.model.HongguoPublicDramaView;
import com.webjing.pluginhongguodrama.model.HongguoSeries;
import com.webjing.pluginhongguodrama.service.HongguoPublicDataService;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.function.server.RenderingResponse;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.theme.TemplateNameResolver;
import run.halo.app.theme.router.ModelConst;

class HongguoDramaLayoutTest {
    private static final String PAGE = "hongguo-drama-page";
    private static final String PREFIX = "plugin:plugin-hongguo-drama:";

    @Test
    void rendersOneTitleAndOneContentInsideTheTheme() {
        var view = new HongguoPublicDramaView();
        view.setVisibility(new HongguoDataVisibility(false, false, true, false, false));
        view.setDisplayName("匿名用户");
        var series = new HongguoSeries("123456789", "春日 <来信>", "https://example.invalid/cover.jpg", "", "全 12 集", "");
        view.setFavorites(List.of(new HongguoFavorite(series, 0)));
        var response = renderRoute(PREFIX + PAGE, List.of(view));
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setCharacterEncoding("UTF-8");
        resolver.setSuffix(".html");
        resolver.addTemplateAlias("layout", "layout-contract/theme");
        resolver.addTemplateAlias(PREFIX + PAGE, "templates/" + PAGE);
        resolver.addTemplateAlias(PREFIX + "hongguo-drama", "templates/hongguo-drama");
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        var context = new Context(Locale.CHINA, response.model());
        context.setVariable("site", Map.of("title", "测试站点"));
        var html = engine.process(response.name(), context);
        var doc = Jsoup.parse(html);
        assertEquals(1, doc.select("head title").size());
        assertEquals("红果追剧 - 测试站点", doc.title());
        assertEquals(1, doc.select("head style").size());
        assertEquals(1, doc.select("body > header + main + footer").size());
        assertEquals(1, doc.select("main .hg-drama-page").size());
        assertEquals("春日 <来信>", doc.select("main .hg-drama-public__item strong").text());
        assertEquals(1, doc.select("main .hg-drama-public + script").size());
        assertFalse(html.contains("暂无公开的短剧内容"));
        context.setVariable("hongguoPublicDramas", List.of());
        var empty = Jsoup.parse(engine.process(response.name(), context));
        assertTrue(empty.select("main").text().contains("暂无公开的短剧内容"));
        assertTrue(empty.select(".hg-drama-filter, main script").isEmpty());
    }

    @Test
    void preservesThemeOverrideAndPublicModel() {
        var response = renderRoute(PAGE, List.of());
        assertEquals(PAGE, response.name());
        assertEquals(List.of(), response.model().get("hongguoPublicDramas"));
        assertEquals(PREFIX + "hongguo-drama", response.model().get(ModelConst.TEMPLATE_ID));
        assertEquals(true, response.model().get(ModelConst.NO_CACHE));
    }

    private static RenderingResponse renderRoute(String name, List<HongguoPublicDramaView> data) {
        var resolver = mock(TemplateNameResolver.class);
        var service = mock(HongguoPublicDataService.class);
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/hongguo-drama"));
        var request = ServerRequest.create(exchange, List.of());
        when(resolver.resolveTemplateNameOrDefault(exchange, PAGE, PREFIX + PAGE)).thenReturn(Mono.just(name));
        when(service.listPublicDramas()).thenReturn(Flux.fromIterable(data));
        return (RenderingResponse) new HongguoDramaRouter(resolver, service)
                .hongguoDramaPage().route(request).flatMap(handler -> handler.handle(request)).block();
    }
}
