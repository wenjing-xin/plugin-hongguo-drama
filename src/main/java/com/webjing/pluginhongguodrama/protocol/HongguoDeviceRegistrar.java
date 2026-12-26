package com.webjing.pluginhongguodrama.protocol;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.GZIPOutputStream;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * Anonymous device registration for Hongguo App APIs.
 *
 * <p>Adapted from the GPL-3.0-only hongguo-android reference implementation.
 *
 * @author webjing
 * @since 1.0.0
 */
public class HongguoDeviceRegistrar {
    private static final String REGISTER_URL =
            "https://log5-applog-lf.fqnovel.com/service/2/device_register/"
                    + "?tt_data=a&cronet_version=8d40f833_2026-03-03"
                    + "&ttnet_version=4.2.243.31-douyin&use_store_region_cookie=1";
    private static final byte[] MAGIC = {0x74, 0x63, 0x05, 0x10, 0x00, 0x00};
    private static final byte[] KDF_SALT = hex(
            "4dd4c2e6b83162090e52b3c7a6733ba41cb2462b829ab58a196b39db57177524"
                    + "f49baf7f08e8d68d26a72e37c1a95a2f1f05a51892aef2949732b62a38aadd58");
    private static final List<String> DEVICE_COOKIES =
            List.of("install_id", "ttreq", "store-region", "store-region-src");

    private final WebClient webClient;
    private final SecureRandom secureRandom = new SecureRandom();

    public HongguoDeviceRegistrar() {
        this(HongguoHttpSupport.client(HongguoHttpSupport.DEFAULT_RESPONSE_LIMIT));
    }

    HongguoDeviceRegistrar(WebClient webClient) {
        this.webClient = webClient;
    }

    /**
     * Creates a randomized device profile persisted with the account credentials.
     *
     * @return mutable device profile fields
     */
    public Map<String, String> newDeviceProfile() {
        var device = new LinkedHashMap<String, String>();
        device.put("ac", "wifi");
        device.put("channel", "update_64");
        device.put("aid", "8662");
        device.put("app_name", "novelread");
        device.put("version_code", "71332");
        device.put("version_name", "7.1.3.32");
        device.put("device_platform", "android");
        device.put("os", "android");
        device.put("ssmix", "a");
        device.put("device_type", "25053RT47C");
        device.put("device_brand", "Redmi");
        device.put("device_manufacturer", "Xiaomi");
        device.put("language", "zh");
        device.put("os_api", "36");
        device.put("os_version", "16");
        device.put("manifest_version_code", "71332");
        device.put("resolution", "1280*2772");
        device.put("dpi", "520");
        device.put("update_version_code", "71332");
        device.put("host_abi", "arm64-v8a");
        device.put("dragon_device_type", "phone");
        device.put("pv_player", "71332");
        device.put("compliance_status", "0");
        device.put("need_personal_recommend", "1");
        device.put("player_so_load", "1");
        device.put("is_android_pad_screen", "0");
        device.put("cdid", UUID.randomUUID().toString());
        device.put("openudid", UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        device.put("clientudid", UUID.randomUUID().toString());
        device.put("apk_first_install_time", Long.toString(System.currentTimeMillis()));
        return device;
    }

    /**
     * Registers the anonymous device pair used by personal account APIs.
     *
     * @param device persisted device profile
     * @return device identity and registration cookies
     */
    public Mono<RegisteredDevice> register(Map<String, String> device) {
        byte[] body;
        try {
            body = ttEncrypt(gzip(payload(device, System.currentTimeMillis())));
        } catch (Exception e) {
            return Mono.error(new HongguoProtocolException("账号设备初始化失败，请稍后重试"));
        }
        var request = webClient.post()
                .uri(REGISTER_URL)
                .header(HttpHeaders.USER_AGENT, appUserAgent(device))
                .contentType(MediaType.parseMediaType("application/octet-stream;tt-data=a"))
                .header("log-encode-type", "gzip")
                .header("x-ss-dp", "8662")
                .header("x-ss-req-ticket", Long.toString(System.currentTimeMillis()))
                .header("x-vc-bdturing-sdk-version", "4.0.3.cn")
                .header("lc", "101")
                .header("sdk-version", "2")
                .header("passport-sdk-version", "5051452")
                .header("x-neptune", "-8|50:51:59:30:40:47:49:39")
                .header("x-ss-stub", md5Hex(body).toUpperCase())
                .body(BodyInserters.fromValue(body));
        return HongguoHttpSupport.exchange(request)
                .map(response -> parseRegistered(
                        HongguoHttpSupport.body(response, "账号设备初始化失败，请稍后重试"),
                        response.headers()));
    }

    static RegisteredDevice parseRegistered(String body, HttpHeaders headers) {
        var root = HongguoHttpSupport.parseObject(body, "账号设备初始化响应异常");
        var deviceId = firstNonBlank(root, "device_id_str", "device_id");
        var installId = firstNonBlank(root, "install_id_str", "install_id");
        if (!validIdentifier(deviceId) || !validIdentifier(installId)) {
            throw new HongguoProtocolException("账号设备初始化失败，请稍后重试");
        }
        var cookies = new LinkedHashMap<String, String>();
        for (var setCookie : headers.getOrEmpty(HttpHeaders.SET_COOKIE)) {
            var pair = setCookie.split(";", 2)[0];
            int separator = pair.indexOf('=');
            if (separator <= 0) {
                continue;
            }
            var name = pair.substring(0, separator).trim();
            var value = pair.substring(separator + 1).trim();
            if (DEVICE_COOKIES.contains(name) && !value.isBlank()) {
                cookies.put(name, value);
            }
        }
        var cookieHeader = DEVICE_COOKIES.stream()
                .filter(cookies::containsKey)
                .map(name -> name + "=" + cookies.get(name))
                .reduce((left, right) -> left + "; " + right)
                .orElse("");
        return new RegisteredDevice(deviceId, installId, cookieHeader);
    }

    private static String firstNonBlank(JsonNode node, String... fields) {
        for (var field : fields) {
            var value = node.path(field);
            if (!value.isMissingNode() && !value.isNull()) {
                var text = value.asText("").trim();
                if (!text.isBlank()) {
                    return text;
                }
            }
        }
        return "";
    }

    private static boolean validIdentifier(String value) {
        return value != null && value.matches("[0-9]{1,30}") && !value.matches("0+");
    }

    private static byte[] payload(Map<String, String> device, long now) throws Exception {
        ObjectNode root = HongguoHttpSupport.JSON.createObjectNode();
        root.put("magic_tag", "ss_app_log");
        ObjectNode header = root.putObject("header");
        header.put("display_name", "红果免费短剧");
        header.put("update_version_code", 73932);
        header.put("manifest_version_code", 73932);
        header.put("app_version_minor", "7.3.9.32");
        header.put("aid", 8662);
        header.put("channel", value(device, "channel", "69310258a"));
        header.put("package", "com.phoenix.read");
        header.put("app_version", "7.3.9.32");
        header.put("version_code", 73932);
        header.put("sdk_version", "3.7.0-rc.34-fanqie-xiaoshuo");
        header.put("sdk_target_version", 29);
        header.put("git_hash", "3a88f4e");
        header.put("os", "Android");
        header.put("os_version", value(device, "os_version", "12"));
        header.put("os_api", intValue(device, "os_api", 32));
        header.put("device_model", value(device, "device_type", "AOSP on Intel Platform"));
        header.put("device_brand", value(device, "device_brand", "SAMSUNG"));
        header.put(
                "device_manufacturer",
                value(device, "device_manufacturer", value(device, "device_brand", "Intel")));
        header.put("cpu_abi", value(device, "host_abi", "arm64-v8a"));
        header.put("release_build", "b5e187f");
        header.put("density_dpi", intValue(device, "dpi", 360));
        header.put("display_density", "mdpi");
        header.put("resolution", value(device, "resolution", "1440x2560").replace("*", "x"));
        header.put("language", "zh");
        header.put("timezone", 8);
        header.put("access", "wifi");
        header.put("not_request_sender", 0);
        header.put("carrier", "CHINA MOBILE");
        header.put("mcc_mnc", "46000");
        header.put("rom", "eng.root.20231116.160340");
        header.put("rom_version", value(device, "rom_version", "W528JS release-keys"));
        header.put("cdid", value(device, "cdid", UUID.randomUUID().toString()));
        header.put("sig_hash", "56a962410c494bbaf0b58dba20cae56f");
        header.put(
                "openudid",
                value(
                        device,
                        "openudid",
                        UUID.randomUUID().toString().replace("-", "").substring(0, 16)));
        header.put("clientudid", value(device, "clientudid", UUID.randomUUID().toString()));
        ArrayNode ipv6List = header.putArray("ipv6_list");
        ipv6List.removeAll();
        header.put("region", "CN");
        header.put("tz_name", "Asia/Shanghai");
        header.put("tz_offset", 28800);
        header.put("sim_region", "cn");
        ArrayNode simSerialNumber = header.putArray("sim_serial_number");
        simSerialNumber.removeAll();
        header.put("oaid_may_support", false);
        header.put("req_id", UUID.randomUUID().toString());
        header.put("device_platform", "android");
        ObjectNode custom = header.putObject("custom");
        custom.put("account_region_src", "fallback");
        custom.put("host_bit", 64);
        custom.put("account_region", "cn");
        custom.put("dragon_device_type", value(device, "dragon_device_type", "pad"));
        header.put("pre_installed_channel", "");
        header.put("apk_first_install_time", longValue(device, "apk_first_install_time", now));
        header.put("is_system_app", 0);
        header.put("sdk_flavor", "china");
        header.put("guest_mode", 0);
        root.put("_gen_time", now);
        return HongguoHttpSupport.JSON.writeValueAsBytes(root);
    }

    private byte[] ttEncrypt(byte[] data) throws Exception {
        var random = new byte[32];
        secureRandom.nextBytes(random);
        var derived = sha512(concat(sha512(random), KDF_SALT));
        var body = concat(sha512(data), data);
        int padding = 16 - (body.length % 16);
        var padded = new byte[body.length + padding];
        System.arraycopy(body, 0, padded, 0, body.length);
        for (int i = body.length; i < padded.length; i++) {
            padded[i] = (byte) padding;
        }
        var cipher = Cipher.getInstance("AES/CBC/NoPadding");
        cipher.init(
                Cipher.ENCRYPT_MODE,
                new SecretKeySpec(derived, 0, 16, "AES"),
                new IvParameterSpec(derived, 16, 16));
        var encrypted = cipher.doFinal(padded);
        return concat(concat(MAGIC, random), encrypted);
    }

    private static byte[] gzip(byte[] value) throws Exception {
        var output = new ByteArrayOutputStream();
        try (var gzip = new GZIPOutputStream(output)) {
            gzip.write(value);
        }
        return output.toByteArray();
    }

    private static byte[] sha512(byte[] value) throws Exception {
        return MessageDigest.getInstance("SHA-512").digest(value);
    }

    private static String md5Hex(byte[] value) {
        try {
            return java.util.HexFormat.of()
                    .formatHex(MessageDigest.getInstance("MD5").digest(value));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 is unavailable", e);
        }
    }

    private static byte[] concat(byte[] left, byte[] right) {
        var output = new byte[left.length + right.length];
        System.arraycopy(left, 0, output, 0, left.length);
        System.arraycopy(right, 0, output, left.length, right.length);
        return output;
    }

    private static byte[] hex(String value) {
        return java.util.HexFormat.of().parseHex(value);
    }

    private static String value(Map<String, String> device, String key, String fallback) {
        var value = device.get(key);
        return value == null || value.isBlank() ? fallback : value;
    }

    private static int intValue(Map<String, String> device, String key, int fallback) {
        try {
            return Integer.parseInt(value(device, key, Integer.toString(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static long longValue(Map<String, String> device, String key, long fallback) {
        try {
            return Long.parseLong(value(device, key, Long.toString(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static String appUserAgent(Map<String, String> device) {
        var model = value(device, "device_type", "25053RT47C");
        return "com.phoenix.read/72232 (Linux; U; Android 16; zh_CN; " + model
                + "; Build/BP2A.250605.031.A3)";
    }

    public static String videoUserAgent(Map<String, String> device) {
        var model = value(device, "device_type", "25053RT47C");
        return "com.phoenix.read/71332 (Linux; U; Android 16; zh_CN; " + model
                + "; Build/BP2A.250605.031.A3; Cronet/TTNetVersion:04657795 2026-01-23 "
                + "QuicVersion:c67e9834 2025-09-08)";
    }

    /**
     * Registered anonymous device identity.
     */
    public record RegisteredDevice(String deviceId, String installId, String appDeviceCookie) {
        public RegisteredDevice {
            deviceId = deviceId == null ? "" : deviceId;
            installId = installId == null ? "" : installId;
            appDeviceCookie = appDeviceCookie == null ? "" : appDeviceCookie;
        }

        @Override
        public String toString() {
            return "RegisteredDevice([redacted])";
        }
    }
}
