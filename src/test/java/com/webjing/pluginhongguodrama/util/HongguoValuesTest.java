package com.webjing.pluginhongguodrama.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HongguoValuesTest {

    @Test
    void shouldValidateNumericIdentifiers() {
        assertTrue(HongguoValues.isValidIdentifier("1234567890"));
        assertFalse(HongguoValues.isValidIdentifier("0"));
        assertFalse(HongguoValues.isValidIdentifier("0000"));
        assertFalse(HongguoValues.isValidIdentifier("123abc"));
        assertFalse(HongguoValues.isValidIdentifier(""));
        assertFalse(HongguoValues.isValidIdentifier("1".repeat(31)));
    }

    @Test
    void shouldCleanAndTruncateTextByCodePoint() {
        assertEquals("红果短剧", HongguoValues.cleanText("  红果\n短剧  ", 20));
        assertEquals("红果", HongguoValues.cleanText("红果短剧", 2));
        assertEquals("", HongguoValues.cleanText(null, 20));
    }

    @Test
    void shouldOnlyAllowHttpsImageUrls() {
        assertEquals(
                "https://cdn.example.com/cover.jpg",
                HongguoValues.safeImageUrl(" //cdn.example.com/cover.jpg "));
        assertEquals(
                "https://cdn.example.com/cover.jpg",
                HongguoValues.safeImageUrl("http://cdn.example.com/cover.jpg"));
        assertEquals("", HongguoValues.safeImageUrl("javascript:alert(1)"));
        assertEquals("", HongguoValues.safeImageUrl("https://user:pass@example.com/a.jpg"));
        assertEquals("", HongguoValues.safeImageUrl("https://example.com/a b.jpg"));
    }

    @Test
    void shouldCreateStableHashedResourceNames() {
        String first = HongguoValues.resourceName("prefix-", "alice");
        String second = HongguoValues.resourceName("prefix-", "alice");
        String other = HongguoValues.resourceName("prefix-", "bob");

        assertEquals("prefix-" + HongguoValues.sha256Hex("alice").substring(0, 40), first);
        assertTrue(first.startsWith("prefix-"));
        assertEquals(first, second);
        assertNotEquals(first, other);
        assertFalse(first.contains("alice"));
    }
}
