package com.webjing.pluginhongguodrama.protocol;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.webjing.pluginhongguodrama.model.HongguoRankingItem;
import com.webjing.pluginhongguodrama.model.HongguoRankingView;
import com.webjing.pluginhongguodrama.model.HongguoSeries;
import com.webjing.pluginhongguodrama.util.HongguoValues;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

/**
 * Public Hongguo website ranking and series metadata client.
 *
 * <p>Requests are anonymous, pinned to the official website, and never follow redirects or attach account cookies.
 *
 * @author webjing
 * @since 1.0.0
 */
public class HongguoWebsiteRankingClient {
    static final String BASE_URL = HongguoWebLoginClient.BASE_URL;
    private static final String ROUTER_DATA = "_ROUTER_DATA = ";
    private final WebClient webClient;

    public HongguoWebsiteRankingClient() {
        this(HongguoHttpSupport.client(HongguoHttpSupport.DETAIL_RESPONSE_LIMIT));
    }

    HongguoWebsiteRankingClient(WebClient webClient) {
        this.webClient = webClient;
    }

    /**
     * Fetches one public ranking page.
     *
     * @param board ranking board
     * @param page page in {@code 1..100}
     * @return normalized ranking view
     */
    public Mono<HongguoRankingView> rank(Board board, int page) {
        if (board == null) {
            return Mono.error(new HongguoProtocolException("榜单类型无效"));
        }
        if (page < 1 || page > 100) {
            return Mono.error(new HongguoProtocolException("榜单页码需在 1 到 100 之间"));
        }
        var builder = UriComponentsBuilder.fromUriString(BASE_URL)
                .path("/rank/")
                .path(board.route());
        if (page > 1) {
            builder.queryParam("page", page);
        }
        URI uri = builder.build().encode().toUri();
        var request = webClient.get()
                .uri(uri)
                .header(HttpHeaders.USER_AGENT, HongguoWebLoginClient.USER_AGENT)
                .header(HttpHeaders.ACCEPT, MediaType.TEXT_HTML_VALUE + "," + MediaType.ALL_VALUE);
        return HongguoHttpSupport.exchange(request).flatMap(response -> {
            if (response.status() < 200 || response.status() >= 300) {
                return Mono.error(new HongguoProtocolException("红果热榜暂不可用，请稍后重试"));
            }
            try {
                return Mono.just(parseBoardHtml(response.body(), board, page));
            } catch (HongguoProtocolException e) {
                return Mono.error(e);
            }
        });
    }

    /** Read public metadata only, without attaching the account session. */
    public Mono<HongguoSeries> detail(String seriesId) {
        if (!HongguoValues.isValidIdentifier(seriesId)) {
            return Mono.empty();
        }
        var request = webClient.get()
                .uri(BASE_URL + "/detail?series_id={id}", seriesId)
                .header(HttpHeaders.USER_AGENT, HongguoWebLoginClient.USER_AGENT)
                .accept(MediaType.TEXT_HTML);
        return HongguoHttpSupport.exchange(request)
                .map(response -> HongguoHttpSupport.body(response, "红果官网剧集详情暂不可用"))
                .map(html -> parseDetailHtml(html, seriesId));
    }

    static HongguoSeries parseDetailHtml(String html, String seriesId) {
        var page = routerPage(html, "detail_page");
        var row = page.path("seriesDetail");
        if (!page.path("isSuccess").asBoolean() || !seriesId.equals(row.path("series_id").asText())) {
            throw new HongguoProtocolException("红果官网剧集详情不匹配");
        }
        return HongguoAccountApiClient.parseSeries(row, seriesId);
    }

    static HongguoRankingView parseBoardHtml(String html, Board board, int page) {
        if (html == null || html.isBlank() || html.length() > 8 * 1024 * 1024) {
            throw new HongguoProtocolException("红果热榜返回格式异常");
        }
        JsonNode content = routerPage(html, "rank_" + board.route() + "/page").path("content");
        if (!content.path("isSuccess").asBoolean(false)) {
            throw new HongguoProtocolException("红果热榜暂不可用，请稍后重试");
        }
        JsonNode rows = content.path("rankList");
        if (!rows.isArray()) {
            throw new HongguoProtocolException("红果热榜格式已变化");
        }
        JsonNode pagination = content.path("pagination");
        int totalPages = pagination.path("totalPages").asInt(0);
        if (totalPages < 1
                || totalPages > 100
                || pagination.path("pageNum").asInt(page) != page) {
            throw new HongguoProtocolException("红果热榜分页信息异常");
        }
        List<HongguoRankingItem> items = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (JsonNode row : rows) {
            if (items.size() >= 100) {
                break;
            }
            String id = firstText(row, "seriesId", "series_id", "id");
            String title = HongguoValues.cleanText(firstText(row, "title"), 120);
            if (!validIdentifier(id) || title.isBlank() || !seen.add(id)) {
                continue;
            }
            int episodeCount = (int) Math.max(
                    0,
                    Math.min(
                            100_000,
                            firstLong(row, "episodeCount", "episodeCnt", "episode_count")));
            if (episodeCount == 0 && row.path("episodeVids").isArray()) {
                episodeCount = Math.min(100_000, row.path("episodeVids").size());
            }
            var item = new HongguoRankingItem();
            item.setRank(Math.max(0, row.path("rank").asInt(0)));
            item.setSeriesId(id);
            item.setTitle(title);
            item.setCoverUrl(HongguoValues.safeImageUrl(firstText(row, "cover", "coverUrl")));
            item.setDescription(HongguoValues.cleanText(firstText(row, "description"), 500));
            String heat = HongguoValues.cleanText(firstText(row, "heatText"), 64);
            item.setHeat(heat);
            item.setEpisodeCount(episodeCount);
            item.setScore(parseScore(firstText(row, "scoreText")));
            items.add(item);
        }
        return new HongguoRankingView(board.key(), board.label(), page, totalPages, items);
    }

    private static ObjectNode routerPage(String html, String loaderName) {
        int from = 0;
        while (true) {
            int at = html.indexOf(ROUTER_DATA, from);
            if (at < 0) {
                throw new HongguoProtocolException("红果热榜格式已变化");
            }
            try (var parser = HongguoHttpSupport.JSON
                    .getFactory()
                    .createParser(html.substring(at + ROUTER_DATA.length()))) {
                JsonNode root = HongguoHttpSupport.JSON.readTree(parser);
                JsonNode content = root == null
                        ? null
                        : root.path("loaderData").path(loaderName);
                if (content != null && content.isObject()) {
                    return (ObjectNode) content;
                }
            } catch (Exception ignored) {
                // A page can contain more than one script assignment; continue with the next one.
            }
            from = at + ROUTER_DATA.length();
        }
    }

    private static Double parseScore(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        var matcher = java.util.regex.Pattern.compile("([0-9]+(?:\\.[0-9]+)?)").matcher(raw);
        if (!matcher.find()) {
            return null;
        }
        try {
            double value = Double.parseDouble(matcher.group(1));
            return value >= 0 && value <= 10 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String firstText(JsonNode node, String... fields) {
        for (var field : fields) {
            JsonNode value = node.path(field);
            if (!value.isMissingNode() && !value.isNull()) {
                var text = value.asText("").trim();
                if (!text.isBlank()) {
                    return text;
                }
            }
        }
        return "";
    }

    private static long firstLong(JsonNode node, String... fields) {
        for (var field : fields) {
            JsonNode value = node.path(field);
            if (value.isNumber() && value.asLong() > 0) {
                return value.asLong();
            }
            if (value.isTextual()) {
                try {
                    long parsed = Long.parseLong(value.asText().trim());
                    if (parsed > 0) {
                        return parsed;
                    }
                } catch (NumberFormatException ignored) {
                    // Try the next known field alias.
                }
            }
        }
        return 0;
    }

    private static boolean validIdentifier(String value) {
        return value != null && value.matches("[0-9]{1,30}") && !value.matches("0+");
    }

    /**
     * Supported public ranking boards.
     */
    public enum Board {
        ALL("all", "综合", "hot-drama"),
        REAL("real", "真人剧", "hot-real-drama"),
        COMIC("comic", "漫剧", "hot-comic-drama"),
        AI("ai", "AI 剧", "hot-ai-drama");

        private final String key;
        private final String label;
        private final String route;

        Board(String key, String label, String route) {
            this.key = key;
            this.label = label;
            this.route = route;
        }

        public String key() {
            return key;
        }

        public String label() {
            return label;
        }

        String route() {
            return route;
        }

        public static Board from(String value) {
            var normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
            for (var board : values()) {
                if (board.key.equals(normalized)) {
                    return board;
                }
            }
            throw new HongguoProtocolException("榜单类型无效");
        }
    }
}
