package com.webjing.pluginhongguodrama.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HongguoRequestSignerTest {

    @Test
    void shouldProduceDeterministicSignedRequestsForFixedClockAndRandom() {
        var values = new LinkedHashMap<String, String>();
        values.put("device_id", "10001");
        values.put("device_type", "Test Phone");
        values.put("query", "红果 短剧");

        var first = signer().sign("https://api.example.test/path", values, null);
        var second = signer().sign("https://api.example.test/path", values, null);

        assertEquals(first.url(), second.url());
        assertEquals(first.headers(), second.headers());
        assertTrue(first.url().startsWith("https://api.example.test/path?"));
        assertTrue(first.url().contains("device_id=10001"));
        assertTrue(first.url().contains("query=%E7%BA%A2%E6%9E%9C%20%E7%9F%AD%E5%89%A7"));
        assertTrue(first.url().contains("ts=1700000000"));
        assertTrue(first.url().contains("_rticket="));
        assertNotNull(first.headers().get("x-gorgon"));
        assertTrue(first.headers().get("x-gorgon").matches("[0-9a-f]+"));
        assertNotNull(first.headers().get("x-medusa"));
        assertTrue(first.headers().get("User-Agent").contains("Test Phone"));
        assertFalse(first.toString().contains("api.example.test"));
    }

    @Test
    void shouldProduceStableGroupBranchForFixedInput() {
        var signer = signer();
        String query = "aid=8662&device_id=10001&ts=1700000000";

        int branch = signer.branch(query, null, 1_700_000_000);
        assertTrue(branch >= 0 && branch <= 2);
        String first = signer.gorgon(query, null, 1_700_000_000, 32768);
        String second = signer.gorgon(query, null, 1_700_000_000, 32768);

        assertTrue(first.length() > 16);
        assertEquals(first, second);
        assertTrue(first.startsWith("8404"));
    }

    private static HongguoRequestSigner signer() {
        return new HongguoRequestSigner(
                () -> 1_700_000_000_000L,
                () -> 0.5,
                Map.of(
                        "device_id",
                        "10001",
                        "version_name",
                        "public-ip-test",
                        "device_type",
                        "Test Phone",
                        "device_brand",
                        "Test",
                        "os_version",
                        "16"),
                "fixed-process-nonce",
                1_699_999_000_000L);
    }
}
