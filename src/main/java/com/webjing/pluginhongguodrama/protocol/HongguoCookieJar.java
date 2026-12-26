package com.webjing.pluginhongguodrama.protocol;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpHeaders;

/**
 * A small same-origin cookie jar used only during official website login.
 *
 * @author webjing
 * @since 1.0.0
 */
public final class HongguoCookieJar {
    private static final int MAX_COOKIES = 64;
    private final Map<String, String> cookies = new LinkedHashMap<>();

    private HongguoCookieJar() {
    }

    public static HongguoCookieJar empty() {
        return new HongguoCookieJar();
    }

    public static HongguoCookieJar fromHeaderValue(String value) {
        var jar = new HongguoCookieJar();
        if (value == null || value.isBlank() || value.length() > 128 * 1024) {
            return jar;
        }
        for (var part : value.split(";")) {
            var pair = part.trim();
            int separator = pair.indexOf('=');
            if (separator <= 0) {
                continue;
            }
            var name = pair.substring(0, separator).trim();
            var token = pair.substring(separator + 1).trim();
            if (validCookie(name, token) && jar.cookies.size() < MAX_COOKIES) {
                jar.cookies.put(name, token);
            }
        }
        return jar;
    }

    void update(HttpHeaders headers) {
        for (var setCookie : headers.getOrEmpty(HttpHeaders.SET_COOKIE)) {
            update(setCookie);
        }
    }

    private void update(String setCookie) {
        if (setCookie == null || setCookie.length() > 16 * 1024) {
            return;
        }
        var parts = setCookie.split(";", -1);
        if (parts.length == 0) {
            return;
        }
        int separator = parts[0].indexOf('=');
        if (separator <= 0) {
            return;
        }
        var name = parts[0].substring(0, separator).trim();
        var value = parts[0].substring(separator + 1).trim();
        var attributes = List.of(parts).subList(1, parts.length);
        if (!validCookieName(name) || !validCookieValue(value) || !allowedCookieDomain(attributes)) {
            return;
        }
        boolean expired = value.isEmpty() || hasDeletionAttribute(attributes);
        if (expired) {
            cookies.remove(name);
        } else if (cookies.containsKey(name) || cookies.size() < MAX_COOKIES) {
            cookies.put(name, value);
        }
    }

    private static boolean hasDeletionAttribute(List<String> attributes) {
        for (var attribute : attributes) {
            var value = attribute.trim();
            int separator = value.indexOf('=');
            var name = separator < 0 ? value : value.substring(0, separator).trim();
            var attributeValue = separator < 0 ? "" : value.substring(separator + 1).trim();
            if ("max-age".equalsIgnoreCase(name) && separator >= 0) {
                try {
                    return Long.parseLong(attributeValue) <= 0;
                } catch (NumberFormatException ignored) {
                    return false;
                }
            }
            if ("expires".equalsIgnoreCase(name) && separator >= 0) {
                try {
                    return ZonedDateTime.parse(attributeValue, DateTimeFormatter.RFC_1123_DATE_TIME)
                            .toInstant()
                            .isBefore(java.time.Instant.now());
                } catch (DateTimeParseException ignored) {
                    return false;
                }
            }
        }
        return false;
    }

    private static boolean allowedCookieDomain(List<String> attributes) {
        for (var attribute : attributes) {
            int separator = attribute.indexOf('=');
            if (separator <= 0 || !"domain".equalsIgnoreCase(attribute.substring(0, separator).trim())) {
                continue;
            }
            var domain = attribute.substring(separator + 1).trim().toLowerCase(Locale.ROOT);
            if (domain.startsWith(".")) {
                domain = domain.substring(1);
            }
            return "hongguoduanju.com".equals(domain) || domain.endsWith(".hongguoduanju.com");
        }
        return true;
    }

    private static boolean validCookie(String name, String value) {
        return validCookieName(name) && !value.isEmpty() && validCookieValue(value);
    }

    private static boolean validCookieName(String name) {
        return name != null && name.matches("[A-Za-z0-9_.-]{1,128}");
    }

    private static boolean validCookieValue(String value) {
        return value != null
                && value.length() <= 8192
                && value.chars().noneMatch(codePoint -> Character.isISOControl(codePoint)
                        || Character.isWhitespace(codePoint));
    }

    public String headerValue() {
        return cookies.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("; "));
    }

    public String csrfToken() {
        var token = cookies.get("passport_csrf_token");
        if (token == null || token.isBlank()) {
            token = cookies.get("passport_csrf_token_default");
        }
        return token;
    }

    public boolean hasSession() {
        return nonBlank("sessionid") || nonBlank("sessionid_ss");
    }

    private boolean nonBlank(String name) {
        var value = cookies.get(name);
        return value != null && !value.isBlank();
    }
}
