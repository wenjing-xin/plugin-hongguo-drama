package com.webjing.pluginhongguodrama.protocol;

import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;
import java.util.function.LongSupplier;
import org.bouncycastle.crypto.digests.SM3Digest;

/**
 * Hongguo App request signer for the classic account APIs.
 *
 * <p>Adapted from the GPL-3.0-only hongguo-android reference implementation.
 *
 * @author webjing
 * @since 1.0.0
 */
public class HongguoRequestSigner {
    private static final String PROCESS_NONCE = createProcessNonce();
    private static final String DEVICE_TOKEN = "A" + (PROCESS_NONCE + "AAAAAAAAAAAAAAAAAAAAAAAA").substring(0, 24);
    private static final long PROCESS_STARTED = System.currentTimeMillis();
    private static final int[] HASH_TABLE = {
        0xebb64faf, 0x07aadcc2, 0xcf3187bf, 0xe01138ff, 0x6d0bfcff, 0x5a30a3be, 0xb41ad638, 0x34180eb8,
        0xf233eb6f, 0xb1a584cc, 0xccc30dc7, 0x47d1db51, 0xd55653de, 0x70a84fa1, 0x57473c12, 0xf76f0288,
        0x2c077f0a, 0xda0dcad0, 0xfbb86f6c, 0xfdc4cf00, 0x688a020d, 0xe676c6a6, 0x8cd6338b, 0x1a3c8d0e,
        0xcce8b06b, 0x6ad0ed0b, 0xa0522717, 0xdc71ac83, 0x2285db71, 0xd5b4dda6, 0x736f8650, 0x6560306c,
        0x617ce2a6, 0xe423417e, 0x0a40e143, 0x544e4032, 0x88dffb2a, 0x716c1ae0, 0x4c467a88, 0x05b23bb3,
        0xe1d0b866, 0xbaa3dcb8, 0xae3374d3, 0xc3381a50, 0x1702f75b, 0xfe6da368, 0xf0b4cf48, 0x4e0ffbb8,
        0x72aad10d, 0x26c53a3d, 0xf2bce0f6, 0xb4557581, 0x4a257fdd, 0x8c3182a2, 0xab0b3b86, 0x3d5dfb14,
        0x4f103634, 0xd37b52d7, 0x444eff16, 0xeb0a33d1, 0x6ca86f6e, 0x00284ba7, 0x08387cfa, 0x5fb37586
    };
    private static final int[][] HASH_CHOICES = {
        {101, 5, 7, 6, 3, 2, 1, 0, 5, 4, 3},
        {96, 0, 6, 7, 5, 3, 2, 1, 5, 4, 4},
        {96, 7, 6, 2, 1, 4, 0, 5, 4, 3, 5},
        {99, 3, 6, 2, 4, 5, 1, 0, 0, 7, 6},
        {96, 0, 5, 6, 7, 3, 1, 2, 5, 4, 4},
        {100, 2, 0, 3, 5, 4, 6, 7, 2, 1, 5}
    };

    private final LongSupplier clock;
    private final DoubleSupplier random;
    private final Map<String, String> device;
    private final String processNonce;
    private final long processStarted;

    public HongguoRequestSigner(Map<String, String> device) {
        this(System::currentTimeMillis, Math::random, device, PROCESS_NONCE, PROCESS_STARTED);
    }

    HongguoRequestSigner(
            LongSupplier clock,
            DoubleSupplier random,
            Map<String, String> device,
            String processNonce,
            long processStarted) {
        this.clock = clock;
        this.random = random;
        this.device = device;
        this.processNonce = processNonce;
        this.processStarted = processStarted;
    }

    /**
     * Produces a signed query string and headers.
     *
     * @param base fixed API base URL without query
     * @param values ordered query values
     * @param body optional JSON request body
     * @return signed request
     */
    public SignedRequest sign(String base, Map<String, String> values, byte[] body) {
        long now = clock.getAsLong();
        int ts = (int) (now / 1000);
        for (int offset = 0; offset < 128; offset++) {
            long ticket = now + offset;
            var signedValues = new LinkedHashMap<>(values);
            signedValues.put("ts", Integer.toString(ts));
            signedValues.put("_rticket", Long.toString(ticket));
            String query = encode(signedValues);
            if (branch(query, body, ts) != 0) {
                continue;
            }
            String url = base + "?" + query;
            int randomValue = (int) (random.getAsDouble() * 65_536.0);
            var headers = new LinkedHashMap<String, String>();
            headers.put(
                    "User-Agent",
                    body != null
                            ? HongguoDeviceRegistrar.videoUserAgent(device)
                            : HongguoDeviceRegistrar.appUserAgent(device));
            headers.put("Accept", "application/json; charset=utf-8,application/x-protobuf");
            headers.put("x-ss-req-ticket", Long.toString(ticket));
            headers.put("x-tt-request-tag", "t=0;n=0");
            headers.put("sdk-version", "2");
            headers.put("passport-sdk-version", "50561");
            headers.put("x-xs-from-web", "0");
            headers.put("x-khronos", Integer.toString(ts));
            headers.put("x-ladon", HongguoBytes.base64(HongguoBytes.be32(ts)));
            headers.put("x-argus", HongguoBytes.base64(HongguoBytes.le32(ts)));
            headers.put("x-gorgon", gorgon(query, body, ts, randomValue));
            headers.put("x-helios", helios(ts));
            headers.put("x-medusa", medusa(url, body, ts));
            headers.put("x-tt-dt", "");
            if (body != null) {
                headers.put("Content-Type", "application/json; charset=UTF-8");
                headers.put("x-vc-bdturing-sdk-version", "3.7.2.cn");
                headers.put("x-ss-stub", HongguoBytes.hex(HongguoBytes.digest("MD5", body)).toUpperCase());
            }
            return new SignedRequest(url, headers, body);
        }
        throw new HongguoProtocolException("无法生成红果请求签名");
    }

    int branch(String query, byte[] body, int ts) {
        var querySm3 = sm3(query.getBytes(StandardCharsets.UTF_8));
        var bodyMd5 = body == null ? new byte[16] : HongguoBytes.digest("MD5", body);
        return (iv(querySm3, bodyMd5, ts) & 15) % 3;
    }

    byte[] hashF13(byte[] query, byte[] body, int ts) {
        int iv = iv(query, body, ts);
        if ((iv & 15) % 3 != 0) {
            throw new IllegalArgumentException("Unsupported hash branch");
        }
        int index = (iv & 15) / 3;
        int ivV1 = new int[] {
            0xc4a78580, 0xb3c0fd39, 0xc58c5686, 0xc9aa3ba7, 0xf5a7adf2, 0x963c2ed1
        }[index];
        int count = ivV1 + ts;
        int[] tt = new int[64];
        for (int i = 0; i < tt.length; i++) {
            tt[i] = Integer.rotateRight(HASH_TABLE[i], (count + 1) & 255);
        }
        int shift = (count + 2) & 7;
        int[] padSource = {0xfa, 0x45, 0x61, 0xd7};
        byte[] pad = new byte[4];
        for (int i = 0; i < 4; i++) {
            pad[i] = (byte) ((padSource[i] | (padSource[i] << 8)) >>> shift);
        }
        byte[] data = HongguoBytes.concat(
                query,
                body,
                HongguoBytes.le32(ts),
                pad,
                HongguoBytes.hex("00000000000001a0"));
        var di = new ArrayList<Integer>();
        for (int offset = 0; offset < data.length; offset += 4) {
            di.add(HongguoBytes.i32(data, offset));
        }
        for (int i = 0; i < 112; i++) {
            int x = di.get(i + 1);
            int y = di.get(i + 14);
            di.add(di.get(i)
                    + di.get(i + 9)
                    + (Integer.rotateLeft(x, 14)
                            ^ Integer.rotateLeft(x, 25)
                            ^ (x >>> 3))
                    + (Integer.rotateLeft(y, 13)
                            ^ Integer.rotateLeft(y, 15)
                            ^ (y >>> 10)));
        }
        int[] initialSource = {
            0x7aba4fc8,
            0x67166507,
            0x6403fa00,
            0x340f512f,
            984304912,
            (int) 3005047866L,
            (int) 2874125293L,
            (int) 2152413264L
        };
        int[] initial = new int[8];
        for (int i = 0; i < initial.length; i++) {
            initial[i] = Integer.rotateRight(initialSource[i], count);
        }
        int[] chosen = HASH_CHOICES[index];
        var d = new ArrayList<Integer>();
        for (int value : initial) {
            d.add(value);
        }
        for (int i = 0; i < chosen[0]; i++) {
            int base = ivV1 + i;
            int n1 = ((d.get(chosen[3]) ^ d.get(chosen[4])) & d.get(chosen[1])) ^ d.get(chosen[3]);
            int n2 = Integer.rotateLeft(d.get(chosen[1]), 26)
                    ^ Integer.rotateLeft(d.get(chosen[1]), 21)
                    ^ Integer.rotateLeft(d.get(chosen[1]), 7);
            int n4 = di.get(base & 127) + n1 + n2 + tt[base & 63] + d.get(chosen[5]);
            int n5 = Integer.rotateLeft(d.get(chosen[2]), 30)
                    ^ Integer.rotateLeft(d.get(chosen[2]), 19)
                    ^ Integer.rotateLeft(d.get(chosen[2]), 10);
            int n6 = (d.get(chosen[2]) & d.get(chosen[6]))
                    | ((d.get(chosen[2]) | d.get(chosen[6])) & d.get(chosen[7]));
            int old = d.get(chosen[9]);
            d.add(0, d.remove(7));
            d.set(chosen[10], n5 + n6 + n4);
            d.set(chosen[8], old + n4);
        }
        byte[] result = new byte[32];
        for (int i = 0; i < 8; i++) {
            System.arraycopy(HongguoBytes.be32(d.get(i) + initial[i]), 0, result, i * 4, 4);
        }
        byte[] folded = HongguoBytes.xor(Arrays.copyOfRange(result, 0, 16), Arrays.copyOfRange(result, 16, 32));
        return HongguoBytes.concat(folded, HongguoBytes.le32(sumMd5(folded)));
    }

    String gorgon(String query, byte[] body, int ts, int randomValue) {
        byte[] queryMd5 = HongguoBytes.digest("MD5", query.getBytes(StandardCharsets.UTF_8));
        byte[] bodyMd5 = body == null ? new byte[16] : HongguoBytes.digest("MD5", body);
        byte[] input = HongguoBytes.concat(
                Arrays.copyOf(queryMd5, 4),
                Arrays.copyOf(bodyMd5, 4),
                new byte[4],
                HongguoBytes.le32(67503104),
                HongguoBytes.be32(ts));
        int[] key = {
            0x4a,
            0x40,
            0x16,
            (randomValue >>> 8) & 255,
            0x47,
            0x6c,
            1,
            randomValue & 255
        };
        int[] state = new int[256];
        for (int i = 0; i < 256; i++) {
            state[i] = i;
        }
        int j = 0;
        for (int i = 0; i < 256; i++) {
            j = (j + state[i] + key[i % 8]) & 255;
            state[i] = state[j];
        }
        j = 0;
        byte[] output = new byte[input.length];
        for (int n = 0; n < input.length; n++) {
            int i = n + 1;
            j += state[i];
            int y = state[j & 255];
            state[i] = y;
            output[n] = (byte) ((input[n] & 255) ^ state[(y + y) & 255]);
        }
        for (int i = 0; i < output.length; i++) {
            int value = (((output[i] & 255) >>> 4) | ((output[i] & 255) << 4)) & 255;
            int next = output[i + 1 < output.length ? i + 1 : 0] & 255;
            int reversed = Integer.reverse((next ^ value) & 255) >>> 24;
            output[i] = (byte) ~(reversed ^ 20);
        }
        return HongguoBytes.hex(HongguoBytes.concat(
                HongguoBytes.hex("8404"),
                new byte[] {
                    (byte) randomValue,
                    (byte) (randomValue >>> 8),
                    0x40,
                    1
                },
                output));
    }

    private byte[] deviceProto(Map<String, String> identity) {
        String deviceId = identity.get("device_id");
        return proto(
                field(1, 1, "sint"),
                field(2, 2, "sint"),
                field(3, "8662"),
                field(4, deviceId),
                field(5, processNonce),
                field(6, "!noperm!"),
                field(7, -888888, "sint"),
                field(8, -888888, "sint"),
                field(9, 3, "sint"),
                field(10, -888888, "sint"),
                field(11, "!notset!"),
                field(12, "Asia/Shanghai,8"),
                field(13, "zh_CN"),
                field(14, 4, "sint"),
                field(16, 0f, "float"),
                field(17, 0f, "float"),
                field(18, 0f, "float"),
                field(19, 0f, "float"),
                field(20, 0f, "float"),
                field(21, 0f, "float"),
                field(22, "16"),
                field(23, 41, "sint"),
                field(24, 36, "sint"),
                field(25, processStarted, "sint"),
                field(26, processStarted, "sint"),
                field(27, processStarted, "sint"),
                field(28, processStarted, "sint"),
                field(29, -1, "sint"),
                field(30, "25053RT47C"),
                field(31, "Redmi"),
                field(32, "25053RT47C"),
                field(33, "25053RT47C"),
                field(34, "Xiaomi"),
                field(35, "Redmi"),
                field(36, "Redmi"),
                field(38, 31, "sint"));
    }

    private byte[] xmxor(byte[] data, byte[] key) {
        int[] encoded = new int[data.length];
        for (int i = 0; i < data.length; i++) {
            int at = (i * 4) & 28;
            int d0 = key[at] & 255;
            int d1 = key[at + 1] & 255;
            int value = data[i] & 255;
            int d2 = ((((value << 4) | (value >>> 4)) & 255) + d0);
            d2 = ~d2 ^ d1;
            d2 = ((((d2 & 255) << 3) | ((d2 & 255) >>> 5)) & 255);
            d2 = (d2 + d1) & 255;
            d2 = (d2 ^ d0) & 255;
            encoded[data.length - i - 1] = (~d2) & 255;
        }
        int last = encoded[encoded.length - 1] ^ encoded[encoded.length - 2];
        int first = encoded[0];
        encoded[0] = ((~last) + first) & 255;
        encoded[1] = ((encoded[0] ^ encoded[encoded.length - 1] ^ 254) + encoded[1]) & 255;
        encoded[2] = (encoded[2]
                + ((last - first)
                        ^ (((encoded[1] << 3) | (encoded[1] >>> 5)) & 255)
                        ^ 2))
                & 255;
        for (int i = 0; i < encoded.length - 4; i++) {
            int temp = (((encoded[i + 2] << 3) | (encoded[i + 2] >>> 5)) & 255)
                    ^ encoded[i + 1]
                    ^ (i + 3);
            encoded[i + 3] = ((~temp) + encoded[i + 3]) & 255;
        }
        encoded[encoded.length - 1] = encoded[encoded.length - 1] ^ encoded[encoded.length - 2];
        int tail = 0;
        for (int i = 1; i < encoded.length; i++) {
            tail += encoded[i];
        }
        encoded[0] = ((encoded[0] ^ encoded[1]) + tail) & 255;
        byte[] output = new byte[encoded.length];
        for (int i = 0; i < encoded.length; i++) {
            output[i] = (byte) encoded[i];
        }
        return output;
    }

    String medusa(String url, byte[] body, int ts) {
        byte[] bodyMd5 = body == null ? new byte[16] : HongguoBytes.digest("MD5", body);
        String rawQuery = url.indexOf('?') >= 0 ? url.substring(url.indexOf('?') + 1) : "";
        byte[] query = rawQuery.getBytes(StandardCharsets.UTF_8);
        byte[] querySm3 = sm3(query);
        byte[] queryBodyTs = hashF13(querySm3, bodyMd5, ts);
        byte[] nested = proto(
                field(1, 111, "sint"),
                field(2, 10, "sint"),
                field(3, 694367, "sint"),
                field(5, 586952199, "sint"));
        long messageRandom = unsigned(rand());
        int envLaunch = (int) (random.getAsDouble() * 21) + 100;
        int envPid = (int) (random.getAsDouble() * 2000) + 10001;
        String version = device.get("version_name");
        byte[] env = proto(
                field(1, envLaunch, "sint"),
                field(2, 146331399, "sint"),
                field(3, 146331396, "sint"),
                field(5, 7, "sint"),
                field(6, "v04.06.04.03-bugfix"),
                field(7, envPid, "sint"),
                field(12, deviceProto(device)),
                field(
                        13,
                        proto(
                                field(1, clock.getAsLong() / 1000, "sint"),
                                field(2, -2, "sint"),
                                field(4, 200, "sint"))),
                field(14, version));
        byte[] queryHash = sm3(HongguoBytes.concat(
                query, bodyMd5, "none".getBytes(StandardCharsets.UTF_8)));
        byte[] message = proto(
                field(1, HongguoBytes.hex("f7e85ffad7d7dc3bd62ac87057cf6118")),
                field(2, 3, "sint"),
                field(3, messageRandom, "sint"),
                field(4, "8662"),
                field(5, device.get("device_id")),
                field(6, "1588093228"),
                field(7, version),
                field(8, "v04.06.04-ml-android"),
                field(9, 67503104, "sint"),
                field(10, HongguoBytes.hex("4001000000000000")),
                field(12, ts, "sint"),
                field(13, queryBodyTs),
                field(14, Arrays.copyOf(querySm3, 6)),
                field(15, nested),
                field(16, processNonce),
                field(17, ts, "sint"),
                field(19, queryHash),
                field(20, "none"),
                field(21, 312, "sint"),
                field(23, env),
                field(
                        24,
                        "{\"cmr\":16777216,\"cmr2\":16777216,\"un_h\":1879194040,"
                                + "\"vpn\":0,\"kd\":0,\"fkd\":3672518972,\"pd\":-1872573247,"
                                + "\"dyn\":\"\",\"do\":0,\"tk\":true}"));
        int nonce = rand();
        byte[] signKey =
                HongguoBytes.hex("8ebdfa3806ecc5cee79423e6029ed82540bc2218bb7eaef71cb691f7aa8aa2f5");
        byte[] hash = sm3(HongguoBytes.concat(signKey, HongguoBytes.le32(nonce), signKey));
        int d1 = (nonce >> 16) & 255;
        byte[] seed = HongguoBytes.le32(~(((d1 << 11) | (nonce >>> 24)) ^ (d1 >> 5) ^ d1));
        byte[] transformed = HongguoBytes.reverse(HongguoBytes.concat(
                HongguoBytes.hex("4001000000000000"), xmxor(message, hash)));
        for (int i = 0; i < transformed.length; i++) {
            transformed[i] = (byte) ((transformed[i] & 255) ^ (seed[(~i) & 3] & 255));
        }
        int check = ((querySm3[0] & 63) << 14)
                | 0x18000001
                | ((queryBodyTs[0] & 63) << 8);
        byte[] packed = HongguoBytes.concat(
                new byte[] {0x35},
                HongguoBytes.le32(rand()),
                HongguoBytes.le32(check),
                transformed,
                new byte[] {(byte) (nonce >> 16), (byte) (nonce >> 24)});
        byte[] encrypted = new HongguoAesV3(
                        HongguoBytes.hex("f1593376766ea98d34f31b057a9d5be4"), ts)
                .encrypt(packed, HongguoBytes.hex("1fe109a4125283f418de9e051a969e12"));
        byte[] versionBytes = HongguoBytes.hex("03000000f7e85ffad7d7dc3bd62ac87057cf6118");
        byte[] prefix = new byte[20];
        for (int i = 0; i < 20; i += 4) {
            System.arraycopy(
                    HongguoBytes.le32(HongguoBytes.i32(versionBytes, i, true) ^ ts),
                    0,
                    prefix,
                    i,
                    4);
        }
        return HongguoBytes.base64(HongguoBytes.concat(
                prefix,
                new byte[] {(byte) nonce, (byte) (nonce >>> 8), 0, 1},
                encrypted));
    }

    String helios(int ts) {
        int randomValue = rand();
        byte[] ascii = HongguoBytes.hex(HongguoBytes.digest(
                        "MD5",
                        HongguoBytes.concat(
                                HongguoBytes.le32(randomValue),
                                "8662".getBytes(StandardCharsets.UTF_8))))
                .toString()
                .getBytes(StandardCharsets.US_ASCII);
        var words = new ArrayList<Long>();
        for (int i = 0; i < 4; i++) {
            words.add(HongguoBytes.i64(ascii, i * 8, true));
        }
        var table = new ArrayList<Long>();
        table.add(words.get(0));
        words.remove(0);
        long b0 = words.remove(0);
        long b8 = words.remove(0);
        for (int i = 0; i < 34; i++) {
            long x8 = Long.rotateRight(b8, 8) + b0;
            x8 ^= i;
            words.add(x8);
            x8 ^= Long.rotateRight(b0, 61);
            table.add(x8);
            b0 = x8;
            b8 = words.remove(0);
        }
        byte[] text = (ts + "-1588093228-8662").getBytes(StandardCharsets.UTF_8);
        int padding = 16 - (text.length % 16);
        byte[] data = Arrays.copyOf(text, text.length + padding);
        Arrays.fill(data, text.length, data.length, (byte) padding);
        var output = new ByteArrayOutputStream();
        output.writeBytes(HongguoBytes.le32(randomValue));
        for (int offset = 0; offset < data.length; offset += 16) {
            long a = HongguoBytes.i64(data, offset, true);
            long b = HongguoBytes.i64(data, offset + 8, true);
            for (int i = 0; i < 34; i++) {
                b = table.get(i) ^ (a + Long.rotateRight(b, 8));
                a = b ^ Long.rotateRight(a, 61);
            }
            output.writeBytes(HongguoBytes.le64(a));
            output.writeBytes(HongguoBytes.le64(b));
        }
        return Base64.getEncoder().encodeToString(output.toByteArray());
    }

    private int iv(byte[] query, byte[] body, int ts) {
        return getIv(getIv(getIv(0x20230928, query), body), HongguoBytes.le32(ts));
    }

    private static int getIv(int initial, byte[] data) {
        int value = initial;
        for (int i = 0; i < data.length; i++) {
            if ((i & 1) == 0) {
                value = (value >>> 4) ^ value ^ (value << 6) ^ (data[i] & 255);
            } else {
                value = ~((value >>> 7) ^ value ^ ((data[i] & 255) | (value << 12)));
            }
        }
        return value;
    }

    private static int sumMd5(byte[] data) {
        int check = 0x20220420;
        for (int i = 0; i < 12; i++) {
            int temp = (check >>> ((i & 1) == 0 ? 3 : 5)) ^ check;
            if ((i & 1) == 0) {
                check = (data[i] & 255) ^ (check << 7);
            } else {
                check = ~((data[i] & 255) | (check << 11));
            }
            check ^= temp;
        }
        return (check | 4) ^ 0x1000000;
    }

    private int rand() {
        return (int) (long) (random.getAsDouble() * 4_294_967_296.0);
    }

    private static long unsigned(int value) {
        return value & 0xffffffffL;
    }

    private static byte[] proto(Field... fields) {
        var output = new ByteArrayOutputStream();
        for (var field : fields) {
            if ("sint".equals(field.type())) {
                long number = ((Number) field.value()).longValue();
                output.writeBytes(varint((long) field.tag() << 3));
                output.writeBytes(varint(number < 0 ? -number * 2 - 1 : number * 2));
            } else if ("float".equals(field.type())) {
                output.writeBytes(varint(((long) field.tag() << 3) | 5));
                output.writeBytes(ByteBuffer.allocate(4)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .putFloat(((Number) field.value()).floatValue())
                        .array());
            } else {
                byte[] bytes = field.value() instanceof byte[] value
                        ? value
                        : field.value().toString().getBytes(StandardCharsets.UTF_8);
                if (bytes.length > 0) {
                    output.writeBytes(varint(((long) field.tag() << 3) | 2));
                    output.writeBytes(varint(bytes.length));
                    output.writeBytes(bytes);
                }
            }
        }
        return output.toByteArray();
    }

    private static byte[] varint(long value) {
        long remaining = value;
        var output = new ByteArrayOutputStream();
        while (remaining > 127) {
            output.write((int) ((remaining & 127) | 128));
            remaining >>>= 7;
        }
        output.write((int) remaining);
        return output.toByteArray();
    }

    private static Field field(int tag, Object value, String type) {
        return new Field(tag, value, type);
    }

    private static Field field(int tag, Object value) {
        return new Field(tag, value, "bytes");
    }

    private static String encode(Map<String, String> values) {
        return values.entrySet().stream()
                .map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue()))
                .reduce((left, right) -> left + "&" + right)
                .orElse("");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8)
                .replace("+", "%20")
                .replace("%7E", "~");
    }

    private static byte[] sm3(byte[] value) {
        var digest = new SM3Digest();
        digest.update(value, 0, value.length);
        byte[] output = new byte[digest.getDigestSize()];
        digest.doFinal(output, 0);
        return output;
    }

    private static String createProcessNonce() {
        byte[] random = new byte[18];
        new SecureRandom().nextBytes(random);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    }

    private record Field(int tag, Object value, String type) {
    }

    /**
     * Signed request that is sent directly to a fixed API host.
     */
    public record SignedRequest(String url, Map<String, String> headers, byte[] body) {
        public SignedRequest {
            headers = Map.copyOf(headers);
        }

        @Override
        public String toString() {
            return "SignedRequest([redacted])";
        }
    }
}
