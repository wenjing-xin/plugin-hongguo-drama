package com.webjing.pluginhongguodrama.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class HongguoCredentialsTest {

    @Test
    void shouldRoundTripCredentialsThroughJson() {
        var original = new HongguoCredentials(
                "sessionid=abc123; uid=42",
                "10001",
                "20002",
                "install_id=20002; ttreq=req; store-region=cn",
                Map.of("device_type", "Pixel 9", "aid", "8662"),
                HongguoCredentials.Source.APP);

        var restored = HongguoCredentials.fromJson(original.toJson());

        assertEquals(original, restored);
        assertEquals("sessionid=abc123; uid=42", restored.cookie());
        assertEquals("10001", restored.deviceId());
        assertEquals("20002", restored.installId());
        assertEquals(HongguoCredentials.Source.APP, restored.source());
        assertEquals("Pixel 9", restored.device().get("device_type"));
    }

    @Test
    void shouldBuildSafeAppCookieHeader() {
        var credentials = new HongguoCredentials(
                "sessionid=abc123; ignored=value",
                "10001",
                "20002",
                "install_id=999; ttreq=req; store-region=cn; unsafe=value",
                Map.of(),
                HongguoCredentials.Source.APP);

        String header = credentials.appRequestCookieHeader();

        assertTrue(header.contains("sessionid=abc123"));
        assertTrue(header.contains("install_id=20002"));
        assertTrue(header.contains("ttreq=req"));
        assertFalse(header.contains("unsafe=value"));
    }

    @Test
    void shouldRedactCredentialsAndRejectInvalidValues() {
        var credentials = new HongguoCredentials(
                "sessionid=secret",
                "10001",
                "20002",
                "",
                Map.of(),
                HongguoCredentials.Source.WEBSITE);

        assertFalse(credentials.toString().contains("secret"));
        assertThrows(
                HongguoProtocolException.class,
                () -> new HongguoCredentials("", "", "", "", Map.of(), null));
        assertThrows(
                HongguoProtocolException.class,
                () -> new HongguoCredentials("sessionid=x", "000", "", "", Map.of(), null));
        assertThrows(
                HongguoProtocolException.class, () -> HongguoCredentials.fromJson("{invalid"));
    }
}
