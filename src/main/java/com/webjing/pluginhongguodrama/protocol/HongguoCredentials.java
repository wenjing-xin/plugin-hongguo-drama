package com.webjing.pluginhongguodrama.protocol;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Persisted credentials for one Halo user's Hongguo connection.
 *
 * <p>The JSON serialization is only written to a Halo {@code Secret}. All string representations are redacted.
 *
 * @author webjing
 * @since 1.0.0
 */
public record HongguoCredentials(
        String cookie,
        String deviceId,
        String installId,
        String appDeviceCookie,
        Map<String, String> device,
        Source source) {
    private static final int MAX_SERIALIZED_SIZE = 128 * 1024;
    private static final Set<String> APP_DEVICE_COOKIES =
            Set.of("install_id", "ttreq", "store-region", "store-region-src");

    public enum Source {
        WEBSITE,
        APP
    }

    public HongguoCredentials {
        cookie = normalizeCookie(cookie);
        deviceId = normalizeOptionalIdentifier(deviceId);
        installId = normalizeOptionalIdentifier(installId);
        appDeviceCookie = normalizeAppDeviceCookie(appDeviceCookie);
        device = device == null ? Map.of() : Map.copyOf(normalizeDevice(device));
        source = source == null ? Source.WEBSITE : source;
        if (cookie.isEmpty()) {
            throw new HongguoProtocolException("红果账号登录凭据为空");
        }
    }

    public String toJson() {
        ObjectNode root = HongguoHttpSupport.JSON.createObjectNode();
        root.put("cookie", cookie);
        root.put("deviceId", deviceId);
        root.put("installId", installId);
        root.put("appDeviceCookie", appDeviceCookie);
        ObjectNode deviceNode = root.putObject("device");
        device.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> deviceNode.put(entry.getKey(), entry.getValue()));
        root.put("source", source.name());
        var value = root.toString();
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_SERIALIZED_SIZE) {
            throw new HongguoProtocolException("红果账号登录凭据过大");
        }
        return value;
    }

    public static HongguoCredentials fromJson(String value) {
        if (value == null
                || value.isBlank()
                || value.getBytes(StandardCharsets.UTF_8).length > MAX_SERIALIZED_SIZE) {
            throw new HongguoProtocolException("红果账号登录凭据格式无效");
        }
        try {
            var root = HongguoHttpSupport.parseObject(value, "红果账号登录凭据格式无效");
            var device = new LinkedHashMap<String, String>();
            var deviceNode = root.path("device");
            if (deviceNode.isObject()) {
                deviceNode.properties().forEach(entry -> {
                    if (entry.getValue().isValueNode()) {
                        device.put(entry.getKey(), entry.getValue().asText());
                    }
                });
            }
            var sourceText = root.path("source").asText(Source.WEBSITE.name());
            var source = Source.APP.name().equalsIgnoreCase(sourceText) ? Source.APP : Source.WEBSITE;
            return new HongguoCredentials(
                    root.path("cookie").asText(""),
                    root.path("deviceId").asText(""),
                    root.path("installId").asText(""),
                    root.path("appDeviceCookie").asText(""),
                    device,
                    source);
        } catch (HongguoProtocolException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new HongguoProtocolException("红果账号登录凭据格式无效");
        }
    }

    String appRequestCookieHeader() {
        var pairs = new LinkedHashMap<String, String>();
        for (var part : cookie.split(";")) {
            int separator = part.indexOf('=');
            if (separator <= 0) {
                continue;
            }
            var name = part.substring(0, separator).trim();
            var value = part.substring(separator + 1).trim();
            if (!name.isEmpty() && !value.isEmpty()) {
                pairs.putIfAbsent(name, value);
            }
        }
        for (var part : appDeviceCookie.split(";")) {
            int separator = part.indexOf('=');
            if (separator <= 0) {
                continue;
            }
            var name = part.substring(0, separator).trim();
            var value = part.substring(separator + 1).trim();
            if (APP_DEVICE_COOKIES.contains(name)) {
                pairs.put(name, value);
            }
        }
        if (!installId.isEmpty()) {
            pairs.put("install_id", installId);
        }
        return pairs.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .reduce((left, right) -> left + "; " + right)
                .orElse("");
    }

    private static String normalizeCookie(String value) {
        if (value == null || value.length() > 128 * 1024) {
            return "";
        }
        var pairs = new LinkedHashMap<String, String>();
        for (var part : value.split(";")) {
            int separator = part.indexOf('=');
            if (separator <= 0) {
                continue;
            }
            var name = part.substring(0, separator).trim();
            var token = part.substring(separator + 1).trim();
            if (!name.matches("[A-Za-z0-9_.-]{1,128}")
                    || token.isEmpty()
                    || token.length() > 8192
                    || token.chars().anyMatch(codePoint -> Character.isISOControl(codePoint)
                            || Character.isWhitespace(codePoint))) {
                continue;
            }
            pairs.put(name, token);
        }
        return pairs.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .reduce((left, right) -> left + "; " + right)
                .orElse("");
    }

    private static String normalizeAppDeviceCookie(String value) {
        if (value == null || value.length() > 16 * 1024) {
            return "";
        }
        var pairs = new LinkedHashMap<String, String>();
        for (var part : value.split(";")) {
            int separator = part.indexOf('=');
            if (separator <= 0) {
                continue;
            }
            var name = part.substring(0, separator).trim();
            var token = part.substring(separator + 1).trim();
            if (APP_DEVICE_COOKIES.contains(name)
                    && !token.isEmpty()
                    && token.length() <= 8192
                    && token.chars().noneMatch(codePoint -> Character.isISOControl(codePoint)
                            || Character.isWhitespace(codePoint))) {
                pairs.put(name, token);
            }
        }
        return pairs.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .reduce((left, right) -> left + "; " + right)
                .orElse("");
    }

    private static String normalizeOptionalIdentifier(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        var normalized = value.trim();
        if (!normalized.matches("[0-9]{1,30}") || normalized.matches("0+")) {
            throw new HongguoProtocolException("红果设备标识格式无效");
        }
        return normalized;
    }

    private static Map<String, String> normalizeDevice(Map<String, String> value) {
        var normalized = new LinkedHashMap<String, String>();
        value.forEach((key, item) -> {
            if (key != null
                    && key.matches("[A-Za-z0-9_.-]{1,64}")
                    && item != null
                    && item.length() <= 4096
                    && item.chars().noneMatch(Character::isISOControl)) {
                normalized.put(key, item);
            }
        });
        return normalized;
    }

    @Override
    public String toString() {
        return "HongguoCredentials([redacted])";
    }
}
