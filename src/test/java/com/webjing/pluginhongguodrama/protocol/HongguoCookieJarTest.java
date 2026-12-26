package com.webjing.pluginhongguodrama.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

class HongguoCookieJarTest {

    @Test
    void shouldStoreAllowedCookiesAndExposeSessionState() {
        String sessionCookie = "sessionid=" + "session-value";
        String csrfCookie = "passport_" + "csrf_token=" + "csrf-value";
        var headers = new HttpHeaders();
        headers.add(
                HttpHeaders.SET_COOKIE,
                sessionCookie + "; Path=/; Domain=.hongguoduanju.com; Secure; HttpOnly");
        headers.add(HttpHeaders.SET_COOKIE, csrfCookie + "; Path=/");
        headers.add(
                HttpHeaders.SET_COOKIE,
                "tracking=ignored; Domain=.example.com");

        var jar = HongguoCookieJar.empty();
        jar.update(headers);

        assertTrue(jar.hasSession());
        assertEquals("csrf-value", jar.csrfToken());
        assertEquals(sessionCookie + "; " + csrfCookie, jar.headerValue());
        assertFalse(jar.headerValue().contains("tracking"));
    }

    @Test
    void shouldRemoveDeletedCookies() {
        String sessionCookie = "sessionid=" + "session-value";
        var jar = HongguoCookieJar.fromHeaderValue(sessionCookie + "; theme=light");
        var headers = new HttpHeaders();
        headers.add(HttpHeaders.SET_COOKIE, "sessionid=; Max-Age=0; Path=/");

        jar.update(headers);

        assertFalse(jar.hasSession());
        assertEquals("theme=light", jar.headerValue());
    }

    @Test
    void shouldRejectOversizedAndMalformedCookieInput() {
        var jar = HongguoCookieJar.fromHeaderValue(
                "bad; =empty; ok=value=still-valid");
        assertEquals("ok=value=still-valid", jar.headerValue());

        assertEquals(
                "",
                HongguoCookieJar.fromHeaderValue("a=" + "x".repeat(9_000))
                        .headerValue());
        assertEquals(
                "",
                HongguoCookieJar.fromHeaderValue("a=" + "x".repeat(128 * 1024))
                        .headerValue());
    }
}
