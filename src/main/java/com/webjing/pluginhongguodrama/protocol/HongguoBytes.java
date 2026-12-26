package com.webjing.pluginhongguodrama.protocol;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Byte primitives shared by the Hongguo request signer.
 *
 * @author webjing
 * @since 1.0.0
 */
final class HongguoBytes {
    private HongguoBytes() {
    }

    static byte[] hex(String value) {
        return HexFormat.of().parseHex(value);
    }

    static String hex(byte[] value) {
        return HexFormat.of().formatHex(value);
    }

    static byte[] base64(String value) {
        return Base64.getDecoder().decode(value);
    }

    static String base64(byte[] value) {
        return Base64.getEncoder().encodeToString(value);
    }

    static byte[] le32(int value) {
        return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array();
    }

    static byte[] be32(int value) {
        return ByteBuffer.allocate(4).putInt(value).array();
    }

    static byte[] le64(long value) {
        return ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(value).array();
    }

    static int i32(byte[] value, int offset) {
        return i32(value, offset, false);
    }

    static int i32(byte[] value, int offset, boolean littleEndian) {
        return ByteBuffer.wrap(value, offset, 4)
                .order(littleEndian ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN)
                .getInt();
    }

    static long i64(byte[] value, int offset, boolean littleEndian) {
        return ByteBuffer.wrap(value, offset, 8)
                .order(littleEndian ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN)
                .getLong();
    }

    static byte[] digest(String algorithm, byte[] value) {
        try {
            return MessageDigest.getInstance(algorithm).digest(value);
        } catch (Exception e) {
            throw new IllegalStateException(algorithm + " is unavailable", e);
        }
    }

    static byte[] xor(byte[] left, byte[] right) {
        var output = new byte[left.length];
        for (int i = 0; i < left.length; i++) {
            output[i] = (byte) (left[i] ^ right[i % right.length]);
        }
        return output;
    }

    static byte[] concat(byte[]... values) {
        int length = 0;
        for (var value : values) {
            length += value.length;
        }
        var output = new byte[length];
        int offset = 0;
        for (var value : values) {
            System.arraycopy(value, 0, output, offset, value.length);
            offset += value.length;
        }
        return output;
    }

    static byte[] reverse(byte[] value) {
        var output = new byte[value.length];
        for (int i = 0; i < value.length; i++) {
            output[i] = value[value.length - i - 1];
        }
        return output;
    }
}
