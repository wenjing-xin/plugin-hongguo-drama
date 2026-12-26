package com.webjing.pluginhongguodrama.util;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Small normalization helpers shared by protocol parsers and extension storage.
 *
 * @author webjing
 * @since 1.0.0
 */
public final class HongguoValues {
    public static final String MANAGED_BY_LABEL = "app.kubernetes.io/managed-by";
    public static final String MANAGED_BY_VALUE = "plugin-hongguo-drama";

    private HongguoValues() {
    }

    public static boolean isValidIdentifier(String value) {
        return value != null && value.matches("[0-9]{1,30}") && !value.matches("0+");
    }

    public static String cleanText(String value, int maxCodePoints) {
        if (value == null) {
            return "";
        }
        var cleaned = value.codePoints()
                .filter(codePoint -> !Character.isISOControl(codePoint))
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString()
                .trim();
        if (cleaned.codePointCount(0, cleaned.length()) <= maxCodePoints) {
            return cleaned;
        }
        int end = cleaned.offsetByCodePoints(0, maxCodePoints);
        return cleaned.substring(0, end);
    }

    public static String safeImageUrl(String value) {
        if (value == null) {
            return "";
        }
        var candidate = value.trim();
        if (candidate.isEmpty() || candidate.length() > 2048) {
            return "";
        }
        if (candidate.startsWith("//")) {
            candidate = "https:" + candidate;
        } else if (candidate.startsWith("http://")) {
            candidate = "https://" + candidate.substring(7);
        }
        if (candidate.chars().anyMatch(codePoint -> Character.isWhitespace(codePoint)
                || Character.isISOControl(codePoint))) {
            return "";
        }
        try {
            var uri = URI.create(candidate);
            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || uri.getHost() == null
                    || uri.getHost().isBlank()
                    || uri.getRawUserInfo() != null) {
                return "";
            }
            return uri.toString();
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    public static String sha256Hex(String value) {
        try {
            var digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    public static String resourceName(String prefix, String username) {
        return prefix + sha256Hex(username).substring(0, 40);
    }
}
