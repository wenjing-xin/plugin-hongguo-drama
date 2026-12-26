package com.webjing.pluginhongguodrama.protocol;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URI;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

/**
 * Official Hongguo website QR login flow.
 *
 * <p>Adapted from the GPL-3.0-only hongguo-android reference implementation.
 *
 * @author webjing
 * @since 1.0.0
 */
public class HongguoWebLoginClient {
    static final String BASE_URL = "https://hongguoduanju.com";
    static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36";
    private static final Map<String, String> COMMON_QUERY = Map.of(
            "aid", "513755",
            "passport_jssdk_version", "3.4.10",
            "passport_jssdk_type", "normal",
            "account_sdk_source", "web",
            "is_from_ttaccountsdk", "1",
            "language", "zh");

    private final WebClient webClient;

    public HongguoWebLoginClient() {
        this(HongguoHttpSupport.client(HongguoHttpSupport.DEFAULT_RESPONSE_LIMIT));
    }

    HongguoWebLoginClient(WebClient webClient) {
        this.webClient = webClient;
    }

    /**
     * Creates a fresh QR challenge and stores the website cookies in the supplied jar.
     *
     * @param cookies per-attempt cookie jar
     * @return challenge with QR data URL and upstream token
     */
    public Mono<QrChallenge> createQr(HongguoCookieJar cookies) {
        var uri = passportUri("/passport/web/get_qrcode/", Map.of("next", BASE_URL + "/"));
        return exchange(request(uri, cookies, null), cookies)
                .map(response -> checkedData(HongguoHttpSupport.body(response, "获取红果登录二维码失败")))
                .map(data -> {
                    var token = text(data, "token");
                    if (token.isBlank() || token.length() > 4096) {
                        throw new HongguoProtocolException("登录二维码信息缺失");
                    }
                    var imageDataUrl = normalizeQrImage(text(data, "qrcode"));
                    long rawExpiry = data.path("expire_time").asLong(180);
                    long nowSeconds = Instant.now().getEpochSecond();
                    long expiresIn = rawExpiry > 1_000_000_000L
                            ? rawExpiry - nowSeconds
                            : rawExpiry;
                    expiresIn = Math.max(1, Math.min(expiresIn, 600));
                    return new QrChallenge(token, imageDataUrl, nowSeconds + expiresIn);
                });
    }

    /**
     * Polls an official website QR challenge. On confirmation, follows only same-origin redirects,
     * validates the website session, and returns the verified website profile.
     *
     * @param cookies the same per-attempt cookie jar
     * @param token QR token returned by {@link #createQr(HongguoCookieJar)}
     * @return current state
     */
    public Mono<PollResult> poll(HongguoCookieJar cookies, String token) {
        if (token == null || token.isBlank() || token.length() > 4096) {
            return Mono.error(new HongguoProtocolException("登录二维码信息已失效"));
        }
        var uri = passportUri(
                "/passport/web/check_qrconnect/",
                Map.of("next", BASE_URL + "/", "token", token));
        return exchange(request(uri, cookies, null), cookies)
                .map(response -> checkedData(HongguoHttpSupport.body(response, "检查红果登录状态失败")))
                .flatMap(data -> {
                    var status = text(data, "status");
                    if ("5".equals(status) || "expired".equalsIgnoreCase(status)) {
                        return Mono.just(PollResult.expired());
                    }
                    if ("4".equals(status) || "scanned".equalsIgnoreCase(status)) {
                        return Mono.just(PollResult.scanned());
                    }
                    if (!"3".equals(status) && !"confirmed".equalsIgnoreCase(status)) {
                        return Mono.just(PollResult.pending());
                    }
                    var redirect = text(data, "redirect_url");
                    if (redirect.isBlank()) {
                        return Mono.error(new HongguoProtocolException("红果登录确认地址缺失"));
                    }
                    return followConfirmation(redirect, cookies, 0)
                            .then(Mono.defer(() -> readWebsiteProfile(cookies)))
                            .map(profile -> PollResult.confirmed(profile, cookies.headerValue()));
                });
    }

    private Mono<Void> followConfirmation(String rawUrl, HongguoCookieJar cookies, int depth) {
        if (depth >= 5) {
            return Mono.error(new HongguoProtocolException("红果登录确认跳转次数过多"));
        }
        URI next;
        try {
            var reference = URI.create(rawUrl);
            var resolved = reference.isAbsolute()
                    ? reference
                    : URI.create(BASE_URL + "/").resolve(reference);
            next = sameOrigin(resolved);
        } catch (IllegalArgumentException e) {
            return Mono.error(new HongguoProtocolException("红果登录确认地址无效"));
        }
        var request = webClient.get()
                .uri(next)
                .header(HttpHeaders.USER_AGENT, USER_AGENT)
                .header(HttpHeaders.REFERER, BASE_URL + "/");
        var cookieHeader = cookies.headerValue();
        if (!cookieHeader.isBlank()) {
            request.header(HttpHeaders.COOKIE, cookieHeader);
        }
        return exchange(request, cookies)
                .flatMap(response -> {
                    if (!response.redirect()) {
                        if (response.status() < 200 || response.status() >= 300) {
                            return Mono.error(new HongguoProtocolException("红果登录确认失败"));
                        }
                        return Mono.empty();
                    }
                    var location = response.headers().getFirst(HttpHeaders.LOCATION);
                    if (location == null || location.isBlank()) {
                        return Mono.error(new HongguoProtocolException("红果登录确认地址无效"));
                    }
                    URI resolved;
                    try {
                        resolved = next.resolve(location);
                        sameOrigin(resolved);
                    } catch (IllegalArgumentException e) {
                        return Mono.error(new HongguoProtocolException("红果登录确认跳转到不支持的站点"));
                    }
                    return followConfirmation(resolved.toString(), cookies, depth + 1);
                });
    }

    private Mono<WebsiteProfile> readWebsiteProfile(HongguoCookieJar cookies) {
        if (!cookies.hasSession()) {
            return Mono.error(new HongguoProtocolException("官网尚未下发登录态，请重新扫码"));
        }
        var uri = passportUri("/passport/account/info/v2/", Map.of());
        return exchange(request(uri, cookies, null), cookies)
                .map(response -> {
                    var root = HongguoHttpSupport.parseObject(
                            HongguoHttpSupport.body(response, "读取红果官网账号失败"),
                            "红果官网账号返回格式异常");
                    if (!"success".equals(text(root, "message"))) {
                        throw new HongguoProtocolException("红果官网登录态未通过验证");
                    }
                    var data = root.path("data");
                    if (!data.isObject()) {
                        throw new HongguoProtocolException("红果官网账号返回格式异常");
                    }
                    if (data.has("has_login") && !data.path("has_login").asBoolean(false)) {
                        throw new HongguoProtocolException("红果官网账号未登录");
                    }
                    if (!hasIdentity(data)) {
                        throw new HongguoProtocolException("红果官网账号身份缺失");
                    }
                    return new WebsiteProfile(displayName(data), avatarUrl(data));
                });
    }

    // The website can issue login cookies on the poll response, before the redirect.
    private Mono<HongguoHttpSupport.ResponseData> exchange(
            WebClient.RequestHeadersSpec<?> request, HongguoCookieJar cookies) {
        return HongguoHttpSupport.exchange(request)
                .doOnNext(response -> cookies.update(response.headers()));
    }

    private WebClient.RequestHeadersSpec<?> request(
            URI uri, HongguoCookieJar cookies, byte[] body) {
        var request = webClient.method(body == null ? HttpMethod.GET : HttpMethod.POST)
                .uri(uri)
                .header(HttpHeaders.USER_AGENT, USER_AGENT)
                .header(HttpHeaders.REFERER, BASE_URL + "/")
                .header(HttpHeaders.ORIGIN, BASE_URL)
                .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_HTML);
        var cookieHeader = cookies.headerValue();
        if (!cookieHeader.isBlank()) {
            request.header(HttpHeaders.COOKIE, cookieHeader);
        }
        var csrf = cookies.csrfToken();
        if (csrf != null && !csrf.isBlank()) {
            request.header("x-tt-passport-csrf-token", csrf);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .bodyValue(body);
        }
        return request;
    }

    private static URI passportUri(String path, Map<String, String> additional) {
        var builder = UriComponentsBuilder.fromUriString(BASE_URL + path);
        COMMON_QUERY.forEach(builder::queryParam);
        additional.forEach(builder::queryParam);
        return builder.build().encode().toUri();
    }

    private static JsonNode checkedData(String body) {
        var root = HongguoHttpSupport.parseObject(body, "红果登录返回格式异常");
        var data = root.path("data");
        if (!data.isObject() || !"success".equals(text(root, "message"))) {
            var code = data.path("error_code").asInt(-1);
            var message = switch (code) {
                case 13, 1003 -> "登录会话已失效，请重新扫码";
                case 1106, 1107 -> "请求过于频繁，请稍后再试";
                default -> "红果登录失败，请稍后重试";
            };
            throw new HongguoProtocolException(message, code, code == 13 || code == 1003);
        }
        return data;
    }

    private static String normalizeQrImage(String raw) {
        var encoded = raw == null ? "" : raw.trim();
        if (encoded.startsWith("data:")) {
            int comma = encoded.indexOf(',');
            if (comma < 0) {
                throw new HongguoProtocolException("登录二维码格式无效");
            }
            encoded = encoded.substring(comma + 1);
        }
        if (encoded.isBlank() || encoded.length() > 1024 * 1024) {
            throw new HongguoProtocolException("登录二维码过大或为空");
        }
        try {
            var image = Base64.getDecoder().decode(encoded);
            if (image.length < 16) {
                throw new HongguoProtocolException("登录二维码为空");
            }
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(image);
        } catch (IllegalArgumentException e) {
            throw new HongguoProtocolException("登录二维码格式无效");
        }
    }

    private static URI sameOrigin(URI uri) {
        if (!"https".equalsIgnoreCase(uri.getScheme())
                || !"hongguoduanju.com".equalsIgnoreCase(uri.getHost())
                || (uri.getPort() != -1 && uri.getPort() != 443)
                || uri.getRawUserInfo() != null) {
            throw new IllegalArgumentException("unsupported redirect");
        }
        return uri;
    }

    private static boolean hasIdentity(JsonNode data) {
        for (var key : new String[] {"user_id", "user_id_str", "uid", "uid_str"}) {
            var value = data.path(key).asText("").trim();
            if (validIdentifier(value)) {
                return true;
            }
        }
        return false;
    }

    private static boolean validIdentifier(String value) {
        return value != null && value.matches("[0-9]{1,30}") && !value.matches("0+");
    }

    private static String displayName(JsonNode data) {
        for (var node : new JsonNode[] {data, data.path("user"), data.path("user_info")}) {
            for (var key : new String[] {"screen_name", "nickname", "user_name", "name"}) {
                var value = node.path(key).asText("").trim();
                if (!value.isEmpty() && value.codePointCount(0, value.length()) <= 64
                        && value.chars().noneMatch(Character::isISOControl)) {
                    return value;
                }
            }
        }
        return "";
    }

    private static String avatarUrl(JsonNode data) {
        for (var node : new JsonNode[] {data, data.path("user"), data.path("user_info")}) {
            for (var key : new String[] {
                "avatar_url", "avatar_large_url", "avatar_large", "avatar_medium", "avatar_thumb", "avatar"
            }) {
                var value = node.path(key);
                if (value.isTextual()) {
                    var safe = com.webjing.pluginhongguodrama.util.HongguoValues.safeImageUrl(value.asText());
                    if (!safe.isBlank()) {
                        return safe;
                    }
                }
                if (value.isObject()) {
                    for (var candidate : value.path("url_list")) {
                        var safe = com.webjing.pluginhongguodrama.util.HongguoValues.safeImageUrl(
                                candidate.asText(""));
                        if (!safe.isBlank()) {
                            return safe;
                        }
                    }
                    var safe = com.webjing.pluginhongguodrama.util.HongguoValues.safeImageUrl(
                            value.path("uri").asText(""));
                    if (!safe.isBlank()) {
                        return safe;
                    }
                }
            }
        }
        return "";
    }

    private static String text(JsonNode node, String field) {
        var value = node.path(field);
        return value.isMissingNode() || value.isNull() ? "" : value.asText("");
    }

    /**
     * Internal QR challenge details. The token never leaves the server.
     */
    public record QrChallenge(String token, String imageDataUrl, long expiresAt) {
        public QrChallenge {
            token = token == null ? "" : token;
            imageDataUrl = imageDataUrl == null ? "" : imageDataUrl;
        }

        @Override
        public String toString() {
            return "QrChallenge([redacted])";
        }
    }

    /**
     * Verified website identity.
     */
    public record WebsiteProfile(String displayName, String avatarUrl) {
    }

    /**
     * Result of polling the QR endpoint.
     */
    public record PollResult(
            Status status, WebsiteProfile profile, String cookieHeader, String message) {
        public enum Status {
            PENDING,
            SCANNED,
            CONFIRMED,
            EXPIRED
        }

        static PollResult pending() {
            return new PollResult(Status.PENDING, null, "", "");
        }

        static PollResult scanned() {
            return new PollResult(Status.SCANNED, null, "", "");
        }

        static PollResult expired() {
            return new PollResult(Status.EXPIRED, null, "", "二维码已过期，请重新获取");
        }

        static PollResult confirmed(WebsiteProfile profile, String cookieHeader) {
            return new PollResult(Status.CONFIRMED, profile, cookieHeader, "");
        }

        @Override
        public String toString() {
            return "PollResult(" + status + ")";
        }
    }
}
