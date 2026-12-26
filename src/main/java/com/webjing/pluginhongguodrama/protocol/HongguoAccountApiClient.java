package com.webjing.pluginhongguodrama.protocol;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.webjing.pluginhongguodrama.model.HongguoFavorite;
import com.webjing.pluginhongguodrama.model.HongguoProgress;
import com.webjing.pluginhongguodrama.model.HongguoReservation;
import com.webjing.pluginhongguodrama.model.HongguoSeries;
import com.webjing.pluginhongguodrama.util.HongguoValues;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Signed, read-only client for the Hongguo App account APIs.
 *
 * <p>All hosts and API paths are fixed. Cookies, device identifiers, and upstream URLs never appear in errors or
 * logs. The client performs no write operations and no automatic request retries.
 *
 * @author webjing
 * @since 1.0.0
 */
public class HongguoAccountApiClient {
    static final String API_BASE = "https://api5-normal-sinfonlinea.fqnovel.com";
    private static final String PROFILE_PATH = "/reading/user/info/v1/";
    private static final String HISTORY_PATH = "/reading/bookapi/read_progress/list/v1/";
    private static final String DETAIL_PATH = "/reading/bookapi/multi-detail/v1/";
    private static final String FAVORITE_LIST_PATH = "/reading/bookapi/bookshelf/video/list/v1/";
    private static final String FAVORITE_INFO_PATH = "/reading/bookapi/bookshelf/video/info/v1/";
    private static final String RESERVATION_LIST_PATH = "/reading/user/subscribe/list/v0/";
    private static final int DETAIL_BATCH_SIZE = 20;
    private static final int RESERVATION_PAGE_SIZE = 20;
    private static final int RESERVATION_PAGE_LIMIT = 5;
    private static final Map<String, String> DEFAULT_DEVICE = defaultDevice();

    private final WebClient webClient;

    public HongguoAccountApiClient() {
        this(HongguoHttpSupport.client(HongguoHttpSupport.DETAIL_RESPONSE_LIMIT));
    }

    HongguoAccountApiClient(WebClient webClient) {
        this.webClient = webClient;
    }

    /**
     * Reads and verifies the business account profile.
     *
     * @param credentials account credentials
     * @return verified profile
     */
    public Mono<RemoteProfile> profile(HongguoCredentials credentials) {
        return get(credentials, PROFILE_PATH, Map.of())
                .map(reply -> parseProfile(reply.root(), credentials, reply.gatewayLogin()));
    }

    /**
     * Reads the account's latest watch history.
     *
     * @param credentials account credentials
     * @return up to 50 recent series
     */
    public Mono<List<HongguoProgress>> history(HongguoCredentials credentials) {
        return get(credentials, HISTORY_PATH, Map.of("book_types", "2", "limit", "50"))
                .map(reply -> parseHistory(reply.root()))
                .flatMap(items -> enrichProgress(credentials, items));
    }

    /**
     * Reads the account's video favorites.
     *
     * @param credentials account credentials
     * @return recently collected series
     */
    public Mono<List<HongguoFavorite>> favorites(HongguoCredentials credentials) {
        return get(credentials, FAVORITE_LIST_PATH, Map.of())
                .map(reply -> parseFavoriteList(reply.root()))
                .onErrorResume(error -> isLoginRequired(error)
                        ? Mono.error(error)
                        : favoriteInfo(credentials))
                .flatMap(items -> items.isEmpty() ? favoriteInfo(credentials) : Mono.just(items))
                .flatMap(items -> enrichFavorites(credentials, items));
    }

    /**
     * Reads one reservation category. The caller decides whether to keep or discard a partial refresh.
     *
     * @param credentials account credentials
     * @param online {@code true} for published items, {@code false} for upcoming items
     * @return up to 100 unique reservation entries
     */
    public Mono<List<HongguoReservation>> reservations(
            HongguoCredentials credentials, boolean online) {
        return reservationPage(
                        credentials,
                        online,
                        0,
                        0,
                        "",
                        new LinkedHashMap<>(),
                        new LinkedHashSet<>())
                .map(values -> new ArrayList<>(values.values()));
    }

    private Mono<List<HongguoFavorite>> favoriteInfo(HongguoCredentials credentials) {
        return get(credentials, FAVORITE_INFO_PATH, Map.of())
                .map(reply -> parseFavoriteInfo(reply.root()))
                .onErrorResume(error -> isLoginRequired(error) ? Mono.error(error) : Mono.just(List.of()));
    }

    private Mono<List<HongguoProgress>> enrichProgress(
            HongguoCredentials credentials, List<HongguoProgress> items) {
        var ids = items.stream().map(item -> item.getSeries().getId()).toList();
        return details(credentials, ids).map(details -> {
            items.forEach(item -> item.setSeries(mergeSeries(item.getSeries(), details.get(item.getSeries().getId()))));
            return items;
        });
    }

    private Mono<List<HongguoFavorite>> enrichFavorites(
            HongguoCredentials credentials, List<HongguoFavorite> items) {
        var ids = items.stream().map(item -> item.getSeries().getId()).toList();
        return details(credentials, ids).map(details -> {
            items.forEach(item -> item.setSeries(mergeSeries(item.getSeries(), details.get(item.getSeries().getId()))));
            return items;
        });
    }

    private Mono<Map<String, HongguoSeries>> details(
            HongguoCredentials credentials, Collection<String> rawIds) {
        var ids = rawIds.stream().filter(HongguoAccountApiClient::validIdentifier).distinct().toList();
        if (ids.isEmpty()) {
            return Mono.just(Map.of());
        }
        var chunks = new ArrayList<List<String>>();
        for (int index = 0; index < ids.size(); index += DETAIL_BATCH_SIZE) {
            chunks.add(ids.subList(index, Math.min(index + DETAIL_BATCH_SIZE, ids.size())));
        }
        return Flux.fromIterable(chunks)
                .concatMap(chunk -> get(
                                credentials,
                                DETAIL_PATH,
                                Map.of("book_id", String.join(",", chunk), "book_type", "2"))
                        .map(reply -> parseDetails(reply.root()))
                        .onErrorResume(error -> isLoginRequired(error)
                                ? Mono.error(error)
                                : Mono.just(Map.of())))
                .collect(
                        LinkedHashMap::new,
                        (all, part) -> all.putAll(part));
    }

    private Mono<Map<String, HongguoReservation>> reservationPage(
            HongguoCredentials credentials,
            boolean online,
            int page,
            int offset,
            String sessionId,
            LinkedHashMap<String, HongguoReservation> collected,
            LinkedHashSet<String> seen) {
        var params = new LinkedHashMap<String, String>();
        params.put("offset", Integer.toString(offset));
        params.put("limit", Integer.toString(RESERVATION_PAGE_SIZE));
        params.put("is_online", Boolean.toString(online));
        params.put("tab_type", "13");
        params.put("subscribe_order_type", "0");
        params.put("swipe_type", "0");
        params.put("need_calendar_schema", "false");
        params.put("subscribe_offset", Integer.toString(offset));
        if (!sessionId.isBlank()) {
            params.put("session_id", sessionId);
        }
        return get(credentials, RESERVATION_LIST_PATH, params)
                .flatMap(reply -> {
                    JsonNode data = reply.root().path("data");
                    if (!data.isObject() || !data.has("subscribe_items")) {
                        return Mono.error(new HongguoProtocolException("红果预约数据格式已变化，请稍后重试"));
                    }
                    JsonNode rowsNode = data.path("subscribe_items");
                    if (!rowsNode.isNull() && !rowsNode.isArray()) {
                        return Mono.error(new HongguoProtocolException("红果预约数据格式已变化，请稍后重试"));
                    }
                    int count = rowsNode.isArray() ? rowsNode.size() : 0;
                    var rows = rowsNode.isArray() ? rowsNode : HongguoHttpSupport.JSON.createArrayNode();
                    var parsed = parseReservations(rows, online);
                    if (count > 0 && parsed.isEmpty()) {
                        return Mono.error(new HongguoProtocolException("红果预约条目格式已变化，请稍后重试"));
                    }
                    int before = collected.size();
                    for (var item : parsed) {
                        String key = item.getItemId().isBlank() ? item.getSeries().getId() : item.getItemId();
                        if (seen.add(key)) {
                            collected.put(key, item);
                        }
                    }
                    Boolean hasMore = booleanValue(data.path("has_more"));
                    boolean done = Boolean.FALSE.equals(hasMore)
                            || (hasMore == null && count < RESERVATION_PAGE_SIZE)
                            || count == 0
                            || page + 1 >= RESERVATION_PAGE_LIMIT;
                    if (done) {
                        return Mono.just(collected);
                    }
                    int nextOffset = data.path("next_offset").asInt(-1);
                    if (collected.size() == before) {
                        if (Boolean.TRUE.equals(hasMore) && nextOffset <= offset) {
                            return Mono.error(new HongguoProtocolException("红果预约分页未完整返回"));
                        }
                        return Mono.just(collected);
                    }
                    String nextSession = firstText(data, "session_id");
                    if (nextSession.isBlank()) {
                        nextSession = sessionId;
                    }
                    int next = nextOffset > offset ? nextOffset : offset + RESERVATION_PAGE_SIZE;
                    return reservationPage(
                            credentials,
                            online,
                            page + 1,
                            next,
                            nextSession,
                            collected,
                            seen);
                })
                .onErrorResume(error -> {
                    if (page > 0 && !isLoginRequired(error)) {
                        return Mono.just(collected);
                    }
                    return Mono.error(error);
                });
    }

    private Mono<ApiReply> get(
            HongguoCredentials credentials, String path, Map<String, String> additionalValues) {
        if (credentials == null
                || !validIdentifier(credentials.deviceId())
                || !validIdentifier(credentials.installId())) {
            return Mono.error(new HongguoProtocolException(
                    "红果账号设备身份无效，请重新扫码连接", 1003, true));
        }
        var device = new LinkedHashMap<>(DEFAULT_DEVICE);
        device.putAll(credentials.device());
        device.put("device_id", credentials.deviceId());
        device.put("iid", credentials.installId());
        for (var key : List.of(
                "version_code", "manifest_version_code", "update_version_code", "pv_player")) {
            device.put(key, "72232");
        }
        device.put("version_name", "7.2.2.32");
        var query = new LinkedHashMap<>(device);
        query.remove("device_manufacturer");
        query.remove("user_agent");
        query.putAll(additionalValues);
        HongguoRequestSigner.SignedRequest signed;
        try {
            signed = new HongguoRequestSigner(device).sign(API_BASE + path, query, null);
        } catch (RuntimeException e) {
            return Mono.error(new HongguoProtocolException("红果账号请求初始化失败，请稍后重试"));
        }
        var request = webClient.get()
                .uri(URI.create(signed.url()))
                .header(HttpHeaders.COOKIE, credentials.appRequestCookieHeader());
        signed.headers().forEach(request::header);
        return HongguoHttpSupport.exchange(request)
                .timeout(java.time.Duration.ofSeconds(25))
                .flatMap(response -> {
                    if (response.status() == HttpStatus.UNAUTHORIZED.value()) {
                        return Mono.error(new HongguoProtocolException(
                                "红果账号登录态已失效，请重新扫码连接", 1003, true));
                    }
                    if (response.status() < 200 || response.status() >= 300) {
                        return Mono.error(new HongguoProtocolException("红果账号接口暂不可用，请稍后重试"));
                    }
                    if (response.body().isBlank()) {
                        return Mono.error(new HongguoProtocolException(
                                stageLabel(path) + "返回空响应，请稍后重试"));
                    }
                    ObjectNode root;
                    try {
                        root = (ObjectNode) HongguoHttpSupport.parseObject(
                                response.body(), "红果账号接口返回格式异常");
                    } catch (ClassCastException e) {
                        return Mono.error(new HongguoProtocolException("红果账号接口返回格式异常"));
                    }
                    int code = root.path("code").asInt(-1);
                    if (code != 0) {
                        boolean loginRequired = code == 13 || code == 1003;
                        return Mono.error(new HongguoProtocolException(
                                loginRequired
                                        ? "红果账号登录态已失效，请重新扫码连接"
                                        : "红果账号接口暂不可用（错误码 " + code + "）",
                                code,
                                loginRequired));
                    }
                    return Mono.just(new ApiReply(root, safeGatewayLogin(
                            response.headers().getFirst("X-Tt-Agw-Login"))));
                })
                .onErrorMap(
                        error -> !(error instanceof HongguoProtocolException),
                        error -> new HongguoProtocolException("红果账号接口请求失败，请稍后重试"));
    }

    private static String stageLabel(String path) {
        return switch (path) {
            case PROFILE_PATH -> "账号资料接口";
            case HISTORY_PATH -> "云端历史接口";
            case DETAIL_PATH -> "云端剧集资料接口";
            case FAVORITE_LIST_PATH, FAVORITE_INFO_PATH -> "云端收藏接口";
            case RESERVATION_LIST_PATH -> "云端预约接口";
            default -> "红果账号接口";
        };
    }

    static RemoteProfile parseProfile(
            JsonNode root, HongguoCredentials credentials, String gatewayLogin) {
        JsonNode data = root.path("data");
        if (!data.isObject()) {
            throw new HongguoProtocolException("红果账号资料为空，请稍后重试");
        }
        String id = firstText(data, "biz_user_id", "user_id", "uid");
        if (id.isBlank()
                || id.equals(credentials.deviceId())
                || id.equals(credentials.installId())
                || (!validIdentifier(id) && !"1".equals(gatewayLogin))) {
            throw new HongguoProtocolException(
                    "红果账号授权尚未完成，请稍后重试；持续失败可先用官方红果 App 登录一次");
        }
        String displayName = HongguoValues.cleanText(firstText(data, "user_name", "nickname", "name"), 64);
        if (displayName.isBlank()) {
            displayName = "红果用户";
        }
        return new RemoteProfile(id, displayName, imageUrl(data));
    }

    static List<HongguoProgress> parseHistory(JsonNode root) {
        JsonNode data = root.path("data");
        JsonNode rows = root.path("video_data");
        if (!rows.isArray()) {
            rows = data.path("video_data");
        }
        if (!rows.isArray()) {
            throw new HongguoProtocolException("红果云端历史数据格式已变化");
        }
        var bySeries = new LinkedHashMap<String, HongguoProgress>();
        for (JsonNode row : rows) {
            String seriesId = firstText(row, "series_id", "book_id");
            String episodeId = firstText(row, "vid", "item_id");
            if (!validIdentifier(seriesId) || !validIdentifier(episodeId)) {
                continue;
            }
            int count = Math.max(0, row.path("episode_count").asInt(0));
            long updatedAt = timestamp(firstLong(row, "last_watch_time", "read_timestamp_ms"));
            var series = parseSeries(row, seriesId);
            var progress = new HongguoProgress(
                    series,
                    episodeId,
                    Math.max(0, row.path("vid_index").asInt(1) - 1),
                    Math.max(0, firstLong(row, "current_play_position", "current_play_time")),
                    Math.max(0, firstLong(row, "duration", "current_total_time")),
                    updatedAt,
                    count);
            var old = bySeries.get(seriesId);
            if (old == null || progress.getUpdatedAt() > old.getUpdatedAt()) {
                bySeries.put(seriesId, progress);
            }
        }
        if (rows.size() > 0 && bySeries.isEmpty()) {
            throw new HongguoProtocolException("红果云端历史条目格式已变化");
        }
        return bySeries.values().stream()
                .sorted((left, right) -> Long.compare(right.getUpdatedAt(), left.getUpdatedAt()))
                .limit(50)
                .toList();
    }

    static List<HongguoFavorite> parseFavoriteList(JsonNode root) {
        JsonNode data = root.path("data");
        if (!data.isObject() || !data.has("video_shelf_info")) {
            throw new HongguoProtocolException("红果云端收藏数据格式已变化");
        }
        JsonNode rows = data.path("video_shelf_info");
        if (!rows.isNull() && !rows.isArray()) {
            throw new HongguoProtocolException("红果云端收藏数据格式已变化");
        }
        var result = new ArrayList<HongguoFavorite>();
        if (rows.isArray()) {
            for (JsonNode row : rows) {
                String id = firstText(row, "series_id", "book_id");
                if (id.isBlank()) {
                    id = firstText(row.path("video_data"), "series_id", "book_id");
                }
                if (!validIdentifier(id)) {
                    continue;
                }
                var series = parseSeries(row, id);
                long collectedAt = timestamp(firstLong(row, "collect_time", "last_operate_time"));
                result.add(new HongguoFavorite(series, collectedAt));
            }
        }
        if (rows.isArray() && rows.size() > 0 && result.isEmpty()) {
            throw new HongguoProtocolException("红果云端收藏条目格式已变化");
        }
        return distinctFavorites(result);
    }

    static List<HongguoFavorite> parseFavoriteInfo(JsonNode root) {
        JsonNode data = root.path("data");
        if (!data.isObject() || !data.has("video_shelf_info")) {
            throw new HongguoProtocolException("红果云端收藏数据格式已变化");
        }
        JsonNode rows = data.path("video_shelf_info");
        if (!rows.isNull() && !rows.isArray()) {
            throw new HongguoProtocolException("红果云端收藏数据格式已变化");
        }
        var result = new ArrayList<HongguoFavorite>();
        if (rows.isArray()) {
            for (JsonNode row : rows) {
                JsonNode video = row.path("video_data").isObject() ? row.path("video_data") : row;
                String id = firstText(video, "series_id", "book_id");
                if (id.isBlank()) {
                    id = firstText(row, "series_id", "book_id");
                }
                String title = firstText(row, "series_title", "series_name", "book_name");
                if (title.isBlank()) {
                    title = firstText(video, "title", "book_name");
                }
                if (!validIdentifier(id) || title.isBlank()) {
                    continue;
                }
                String cover = seriesCover(row);
                if (cover.isBlank()) {
                    cover = seriesCover(video);
                }
                String description = firstText(row, "series_intro", "abstract");
                if (description.isBlank()) {
                    description = firstText(video, "video_desc", "abstract");
                }
                String tags = categoryNames(row, video);
                if (tags.isBlank()) {
                    tags = firstText(video, "category");
                }
                var series = new HongguoSeries(
                        id,
                        HongguoValues.cleanText(title, 120),
                        HongguoValues.safeImageUrl(cover),
                        HongguoValues.cleanText(description, 500),
                        episodeBadge(video.isObject() ? video : row, row),
                        HongguoValues.cleanText(tags, 120));
                result.add(new HongguoFavorite(
                        series, timestamp(firstLong(row, "collect_time", "last_operate_time"))));
            }
        }
        if (rows.isArray() && rows.size() > 0 && result.isEmpty()) {
            throw new HongguoProtocolException("红果云端收藏条目格式已变化");
        }
        return distinctFavorites(result);
    }

    static List<HongguoReservation> parseReservations(JsonNode rows, boolean online) {
        if (!rows.isArray()) {
            throw new HongguoProtocolException("红果预约数据格式已变化，请稍后重试");
        }
        var result = new ArrayList<HongguoReservation>();
        for (JsonNode row : rows) {
            JsonNode video = row.path("subscribe_data").isObject()
                    ? row.path("subscribe_data")
                    : row.path("video_data").isObject() ? row.path("video_data") : row;
            if (row.has("is_online") && row.path("is_online").asBoolean(online) != online) {
                continue;
            }
            String itemId = firstText(row, "item_id_str", "item_id");
            String seriesId = firstText(video, "series_id", "book_id");
            if (seriesId.isBlank()) {
                seriesId = firstText(row, "series_id", "book_id");
            }
            String identifier;
            if (validIdentifier(seriesId)) {
                identifier = seriesId;
            } else if (!online && video == row && validIdentifier(itemId)) {
                identifier = "reservation:" + itemId;
            } else {
                continue;
            }
            String title = firstText(row, "series_title", "series_name", "name", "book_name");
            if (title.isBlank()) {
                title = firstText(video, "title", "book_name");
            }
            if (title.isBlank()) {
                continue;
            }
            String cover = seriesCover(row);
            if (cover.isBlank()) {
                cover = seriesCover(video);
            }
            String description = firstText(video, "video_desc", "abstract");
            if (description.isBlank()) {
                description = firstText(row, "abstract", "item_desc");
            }
            long publishAt = timestamp(firstLong(
                    row,
                    "schedule_publish_time",
                    "expected_publish_time",
                    "publish_time",
                    "online_time"));
            if (publishAt == 0) {
                publishAt = timestamp(firstLong(
                        video,
                        "schedule_publish_time",
                        "expected_publish_time",
                        "publish_time",
                        "online_time"));
            }
            String publishText = firstText(
                    row,
                    "expected_rec_text",
                    "sub_info",
                    "release_time_text",
                    "online_time_text");
            if (publishText.isBlank()) {
                publishText = firstText(
                        video,
                        "expected_rec_text",
                        "sub_info",
                        "release_time_text",
                        "online_time_text");
            }
            String badge = online ? episodeBadge(video, row) : "待上线";
            if (online && badge.isBlank()) {
                badge = "已上线";
            }
            var series = new HongguoSeries(
                    identifier,
                    HongguoValues.cleanText(title, 120),
                    HongguoValues.safeImageUrl(cover),
                    HongguoValues.cleanText(description, 500),
                    badge,
                    HongguoValues.cleanText(firstText(video, "category"), 120));
            Integer itemType = null;
            if (row.has("item_type") && !row.path("item_type").isNull()) {
                itemType = row.path("item_type").asInt(-1);
            }
            result.add(new HongguoReservation(
                    series,
                    online,
                    publishAt,
                    HongguoValues.cleanText(publishText, 120),
                    itemId,
                    itemType));
        }
        return result;
    }

    static Map<String, HongguoSeries> parseDetails(JsonNode root) {
        JsonNode rows = root.path("data");
        if (!rows.isArray()) {
            throw new HongguoProtocolException("红果云端剧集资料格式已变化");
        }
        var result = new LinkedHashMap<String, HongguoSeries>();
        for (JsonNode row : rows) {
            String id = firstText(row, "book_id", "series_id");
            if (!validIdentifier(id)) {
                continue;
            }
            result.put(id, parseSeries(row, id));
        }
        return result;
    }

    static HongguoSeries parseSeries(JsonNode row, String id) {
        JsonNode video = row.path("video_data");
        String title = firstText(row, "series_name", "series_title", "book_name");
        if (title.isBlank()) {
            title = firstText(video, "series_name", "series_title", "book_name", "title");
        }
        if (title.isBlank()) {
            title = firstText(row, "title");
        }
        String cover = seriesCover(row);
        String tags = categoryNames(row, video);
        if (tags.isBlank()) {
            tags = firstText(row, "category", "category_name");
        }
        if (tags.isBlank() && row.path("tags").isArray()) {
            var names = new ArrayList<String>();
            for (var tag : row.path("tags")) {
                if (tag.isTextual() && !tag.asText().isBlank() && names.size() < 5) {
                    names.add(tag.asText());
                }
            }
            tags = String.join(" · ", names);
        }
        return new HongguoSeries(
                id,
                HongguoValues.cleanText(title, 120),
                cover.isBlank() ? seriesCover(video) : cover,
                HongguoValues.cleanText(firstText(row, "series_intro", "abstract", "description"), 500),
                episodeBadge(row, video),
                HongguoValues.cleanText(tags, 120));
    }

    private static String seriesCover(JsonNode row) {
        for (var key : List.of("thumb_url", "series_cover_url", "series_cover", "cover_url", "cover")) {
            var image = row.path(key);
            var url = HongguoValues.safeImageUrl(image.asText(""));
            if (!url.isBlank()) {
                return url;
            }
            for (var candidate : image.path("url_list")) {
                url = HongguoValues.safeImageUrl(candidate.asText(""));
                if (!url.isBlank()) {
                    return url;
                }
            }
        }
        return "";
    }

    private static HongguoSeries mergeSeries(HongguoSeries fallback, HongguoSeries detail) {
        if (detail == null) {
            return fallback;
        }
        return new HongguoSeries(
                fallback.getId(),
                detail.getTitle().isBlank() ? fallback.getTitle() : detail.getTitle(),
                detail.getCoverUrl().isBlank() ? fallback.getCoverUrl() : detail.getCoverUrl(),
                detail.getDescription().isBlank() ? fallback.getDescription() : detail.getDescription(),
                detail.getBadge().isBlank() ? fallback.getBadge() : detail.getBadge(),
                detail.getTags().isBlank() ? fallback.getTags() : detail.getTags());
    }

    private static List<HongguoFavorite> distinctFavorites(List<HongguoFavorite> items) {
        var bySeries = new LinkedHashMap<String, HongguoFavorite>();
        for (var item : items) {
            var old = bySeries.get(item.getSeries().getId());
            if (old == null || item.getCollectedAt() > old.getCollectedAt()) {
                bySeries.put(item.getSeries().getId(), item);
            }
        }
        return bySeries.values().stream()
                .sorted((left, right) -> Long.compare(right.getCollectedAt(), left.getCollectedAt()))
                .toList();
    }

    private static String episodeBadge(JsonNode... rows) {
        for (var row : rows) {
            long value = firstLong(row, "chapter_number", "episode_cnt", "episode_count");
            if (value > 0) {
                return "全 " + value + " 集";
            }
        }
        return "";
    }

    private static String categoryNames(JsonNode row, JsonNode video) {
        for (var node : new JsonNode[] {row.path("category_schema"), video.path("category_schema")}) {
            if (!node.isArray()) {
                continue;
            }
            var names = new ArrayList<String>();
            for (var item : node) {
                var name = HongguoValues.cleanText(item.path("name").asText(""), 32);
                if (!name.isBlank() && !names.contains(name)) {
                    names.add(name);
                }
                if (names.size() >= 5) {
                    break;
                }
            }
            if (!names.isEmpty()) {
                return String.join(" · ", names);
            }
        }
        return "";
    }

    private static String imageUrl(JsonNode data) {
        for (var key : new String[] {
            "avatar_url", "avatar_large_url", "avatar_large", "avatar_medium", "avatar_thumb", "avatar"
        }) {
            JsonNode value = data.path(key);
            if (value.isTextual()) {
                var safe = HongguoValues.safeImageUrl(value.asText(""));
                if (!safe.isBlank()) {
                    return safe;
                }
            }
            if (value.isObject()) {
                for (var candidate : value.path("url_list")) {
                    var safe = HongguoValues.safeImageUrl(candidate.asText(""));
                    if (!safe.isBlank()) {
                        return safe;
                    }
                }
                var safe = HongguoValues.safeImageUrl(value.path("uri").asText(""));
                if (!safe.isBlank()) {
                    return safe;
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
                    // Try the next alias.
                }
            }
        }
        return 0;
    }

    private static long timestamp(long value) {
        if (value <= 0) {
            return 0;
        }
        return value < 10_000_000_000L ? value * 1000 : value;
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

    private static Boolean booleanValue(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        if (node.isBoolean()) {
            return node.asBoolean();
        }
        var text = node.asText("").trim();
        if ("1".equals(text) || "true".equalsIgnoreCase(text)) {
            return true;
        }
        if ("0".equals(text) || "false".equalsIgnoreCase(text)) {
            return false;
        }
        return null;
    }

    private static String safeGatewayLogin(String value) {
        return value != null && value.matches("[0-9]{1,3}") ? value : null;
    }

    private static boolean isLoginRequired(Throwable error) {
        return error instanceof HongguoProtocolException protocol && protocol.requiresLogin();
    }

    private static boolean validIdentifier(String value) {
        return value != null && value.matches("[0-9]{1,30}") && !value.matches("0+");
    }

    private static Map<String, String> defaultDevice() {
        var device = new LinkedHashMap<String, String>();
        device.put("ac", "wifi");
        device.put("channel", "update_64");
        device.put("aid", "8662");
        device.put("app_name", "novelread");
        device.put("version_code", "72232");
        device.put("version_name", "7.2.2.32");
        device.put("device_platform", "android");
        device.put("os", "android");
        device.put("ssmix", "a");
        device.put("device_type", "25053RT47C");
        device.put("device_brand", "Redmi");
        device.put("device_manufacturer", "Xiaomi");
        device.put("language", "zh");
        device.put("os_api", "36");
        device.put("os_version", "16");
        device.put("manifest_version_code", "72232");
        device.put("resolution", "1280*2772");
        device.put("dpi", "520");
        device.put("update_version_code", "72232");
        device.put("host_abi", "arm64-v8a");
        device.put("dragon_device_type", "phone");
        device.put("pv_player", "72232");
        device.put("compliance_status", "0");
        device.put("need_personal_recommend", "1");
        device.put("player_so_load", "1");
        device.put("is_android_pad_screen", "0");
        return Map.copyOf(device);
    }

    private record ApiReply(ObjectNode root, String gatewayLogin) {
    }

    /**
     * Verified business account profile.
     */
    public record RemoteProfile(String accountId, String displayName, String avatarUrl) {
        public RemoteProfile {
            accountId = accountId == null ? "" : accountId;
            displayName = displayName == null ? "" : displayName;
            avatarUrl = avatarUrl == null ? "" : avatarUrl;
        }
    }
}
