package com.webjing.pluginhongguodrama.protocol;

/**
 * Hongguo Medusa v3 block transform.
 *
 * <p>Adapted from the GPL-3.0-only AesV3.kt implementation in hongguoTV and hongguo-android.
 *
 * @author webjing
 * @since 1.0.0
 */
final class HongguoAesV3 {
    private static final int[] SBOX = {
        250, 125, 8, 107, 156, 89, 179, 75, 4, 95, 57, 208, 56, 74, 145, 153,
        0, 103, 166, 32, 159, 245, 77, 130, 115, 38, 238, 223, 24, 102, 131, 51,
        128, 3, 25, 251, 217, 254, 174, 170, 169, 176, 82, 198, 11, 243, 121, 37,
        78, 120, 180, 54, 172, 93, 26, 39, 158, 136, 219, 189, 60, 99, 236, 73,
        21, 193, 48, 31, 220, 184, 86, 212, 108, 205, 202, 9, 67, 200, 53, 163,
        239, 30, 244, 150, 210, 252, 14, 114, 123, 148, 132, 209, 234, 69, 90, 98,
        2, 63, 211, 18, 129, 52, 43, 221, 126, 230, 40, 242, 165, 70, 19, 1,
        59, 33, 246, 97, 55, 41, 42, 13, 237, 140, 175, 191, 157, 92, 187, 36,
        118, 15, 117, 228, 83, 137, 225, 152, 141, 177, 154, 101, 112, 79, 84, 76,
        88, 171, 110, 111, 139, 35, 196, 7, 17, 12, 186, 207, 160, 164, 142, 216,
        5, 61, 20, 178, 218, 116, 195, 215, 231, 190, 214, 127, 222, 72, 22, 62,
        133, 144, 161, 85, 183, 119, 66, 34, 201, 134, 80, 46, 23, 249, 100, 49,
        44, 155, 241, 109, 28, 68, 104, 227, 233, 168, 147, 151, 203, 50, 87, 235,
        229, 113, 106, 173, 192, 204, 199, 197, 253, 96, 29, 162, 45, 71, 167, 226,
        81, 105, 94, 122, 206, 10, 65, 182, 149, 143, 247, 185, 135, 224, 58, 6,
        16, 138, 181, 248, 91, 213, 240, 188, 146, 255, 124, 47, 194, 232, 27, 64,
        236, 27, 218, 189, 186, 152, 145, 12, 178, 43, 131, 65, 52, 103, 251, 10,
        216, 118, 181, 70, 5, 89, 97, 35, 117, 144, 135, 42, 227, 80, 21, 76,
        172, 177, 121, 235, 174, 229, 149, 71, 4, 104, 240, 134, 61, 81, 139, 15,
        202, 142, 228, 185, 78, 242, 18, 130, 188, 14, 213, 247, 239, 40, 37, 207,
        91, 93, 233, 106, 85, 2, 225, 51, 190, 147, 231, 245, 173, 157, 62, 57,
        36, 168, 226, 250, 23, 87, 208, 122, 13, 8, 48, 214, 184, 163, 141, 253,
        7, 154, 196, 30, 110, 34, 100, 151, 210, 29, 176, 191, 69, 102, 63, 108,
        221, 219, 39, 128, 167, 17, 220, 166, 197, 82, 248, 192, 182, 200, 92, 0,
        115, 96, 123, 160, 25, 19, 170, 201, 53, 72, 75, 211, 164, 205, 159, 153,
        243, 16, 68, 64, 84, 126, 41, 244, 6, 31, 162, 171, 161, 47, 60, 246,
        175, 133, 98, 54, 33, 127, 94, 223, 32, 26, 179, 180, 230, 255, 114, 132,
        143, 101, 38, 148, 90, 119, 234, 67, 120, 199, 74, 204, 44, 20, 107, 198,
        232, 116, 83, 252, 212, 28, 206, 49, 112, 3, 24, 140, 150, 56, 50, 137,
        241, 58, 95, 215, 249, 169, 105, 183, 99, 55, 88, 194, 59, 195, 113, 203,
        158, 146, 1, 138, 11, 77, 136, 155, 187, 79, 109, 111, 224, 254, 165, 73,
        222, 86, 22, 9, 237, 156, 193, 45, 238, 129, 125, 217, 124, 209, 46, 66,
        91, 77, 193, 166, 93, 234, 68, 253, 69, 78, 27, 161, 63, 209, 137, 225,
        125, 47, 170, 219, 171, 173, 89, 203, 177, 206, 154, 40, 201, 224, 246, 112,
        57, 74, 215, 255, 48, 245, 221, 188, 87, 59, 17, 141, 178, 238, 0, 182,
        230, 26, 90, 124, 249, 222, 196, 205, 46, 128, 187, 185, 76, 165, 159, 132,
        8, 198, 111, 66, 108, 240, 39, 231, 139, 58, 156, 81, 251, 103, 33, 117,
        65, 49, 167, 202, 32, 67, 42, 183, 191, 217, 122, 242, 181, 248, 140, 44,
        35, 131, 79, 143, 96, 160, 4, 19, 55, 20, 227, 1, 197, 99, 102, 92,
        116, 129, 223, 88, 189, 104, 144, 61, 210, 179, 52, 244, 25, 147, 50, 41,
        214, 73, 174, 13, 75, 216, 7, 158, 172, 30, 45, 11, 64, 184, 114, 186,
        118, 16, 113, 168, 228, 86, 29, 72, 254, 229, 194, 71, 145, 218, 135, 38,
        157, 31, 136, 107, 192, 152, 190, 37, 9, 151, 51, 163, 133, 22, 94, 127,
        220, 110, 84, 233, 247, 169, 200, 232, 195, 119, 208, 130, 43, 236, 2, 98,
        138, 146, 14, 62, 176, 15, 5, 243, 241, 150, 120, 56, 134, 54, 24, 60,
        36, 207, 10, 180, 83, 204, 97, 101, 164, 199, 148, 213, 21, 126, 109, 239,
        121, 34, 53, 18, 106, 142, 82, 6, 85, 123, 70, 100, 80, 149, 226, 12,
        237, 211, 23, 3, 162, 155, 153, 235, 28, 252, 175, 212, 115, 105, 250, 95,
        247, 44, 30, 191, 200, 225, 243, 159, 118, 128, 113, 72, 170, 148, 173, 100,
        251, 137, 198, 96, 195, 50, 179, 77, 210, 224, 68, 221, 95, 168, 177, 199,
        104, 35, 52, 201, 109, 18, 127, 183, 235, 21, 190, 169, 209, 120, 147, 160,
        12, 146, 164, 215, 71, 227, 138, 194, 112, 171, 38, 65, 154, 121, 167, 216,
        20, 133, 143, 192, 111, 86, 208, 140, 17, 185, 46, 60, 226, 157, 207, 14,
        222, 3, 93, 70, 62, 205, 56, 67, 15, 51, 90, 217, 26, 101, 108, 34,
        59, 252, 48, 166, 136, 234, 55, 162, 180, 141, 142, 81, 156, 214, 64, 238,
        249, 248, 132, 244, 174, 151, 233, 202, 10, 69, 103, 87, 4, 47, 131, 92,
        213, 197, 196, 130, 182, 163, 145, 152, 31, 74, 172, 150, 129, 110, 203, 27,
        9, 8, 175, 24, 149, 73, 125, 84, 237, 250, 22, 49, 58, 218, 184, 102,
        245, 165, 241, 254, 16, 1, 6, 116, 204, 99, 223, 124, 40, 37, 246, 206,
        178, 79, 139, 229, 188, 135, 105, 187, 134, 33, 7, 0, 54, 231, 11, 80,
        89, 155, 28, 232, 98, 88, 25, 97, 242, 189, 39, 94, 186, 29, 230, 153,
        66, 61, 13, 42, 181, 220, 91, 41, 240, 45, 76, 83, 123, 106, 115, 78,
        63, 117, 255, 75, 161, 53, 23, 85, 114, 57, 32, 211, 176, 253, 239, 2,
        236, 119, 126, 228, 43, 219, 144, 193, 5, 158, 122, 212, 82, 107, 36, 19
    };
    private static final int[][] CON = {
        {1, 0, 2, 3},
        {2, 0, 3, 1},
        {0, 1, 3, 2},
        {1, 0, 2, 3}
    };
    private static final int[][] ORDER = {
        {0, 9, 14, 11, 4, 13, 2, 7, 8, 1, 6, 15, 12, 5, 10, 3},
        {0, 9, 14, 15, 4, 13, 2, 7, 8, 1, 6, 3, 12, 5, 10, 11},
        {0, 9, 14, 7, 4, 13, 2, 11, 8, 1, 6, 3, 12, 5, 10, 15},
        {0, 9, 14, 11, 4, 13, 2, 7, 8, 1, 6, 15, 12, 5, 10, 3}
    };
    private static final int[] INITIAL = {
        0xca025ddc, 0x823dc546, 0xc9420583, 0xc298225f
    };

    private final int word;
    private final int[] box = new int[256];
    private final int[] con;
    private final int[] order;
    private final int[][] keys;

    HongguoAesV3(byte[] key, int timestamp) {
        this.word = timestamp & 3;
        for (int i = 0; i < 256; i++) {
            box[i] = SBOX[word * 256 + i];
        }
        this.con = CON[word];
        this.order = ORDER[word];

        int initial = INITIAL[word];
        var initialBytes = HongguoBytes.le32(initial);
        var expanded = new int[48];
        for (int i = 0; i < 16; i++) {
            expanded[i] = (initialBytes[i % 4] ^ key[i]) & 0xff;
        }

        int rounds = 8;
        for (int i = 4; i < 12; i++) {
            int at = 4 * (i - 1);
            int a = expanded[at];
            int b = expanded[at + 1];
            int c = expanded[at + 2];
            int d = expanded[at + 3];
            if ((i & 3) == 0) {
                int t = ((initial >>> (rounds & 24)) ^ box[b & 0xff]) & 0xff;
                b = box[c & 0xff];
                c = box[d & 0xff];
                d = box[a & 0xff];
                a = t;
            }
            rounds += 2;
            expanded[at + 4] = a ^ expanded[at - 12];
            expanded[at + 5] = b ^ expanded[at - 11];
            expanded[at + 6] = c ^ expanded[at - 10];
            expanded[at + 7] = d ^ expanded[at - 9];
        }

        this.keys = new int[12][4];
        for (int i = 0; i < 12; i++) {
            System.arraycopy(expanded, i * 4, keys[i], 0, 4);
        }
    }

    byte[] encrypt(byte[] source, byte[] iv) {
        if (source.length < 248 || iv.length != 16) {
            throw new IllegalArgumentException("Invalid Medusa input");
        }
        var plaintext = new byte[32];
        for (int i = 0; i < 31; i++) {
            int at = i * 8;
            plaintext[i] = (byte) ((((source[at] & 0xff) >>> 4) & 2)
                    | ((source[at + 1] & 0xff) & 64)
                    | (((source[at + 2] & 0xff) >>> 2) & 1)
                    | (((source[at + 3] & 0xff) << 3) & 128)
                    | (((source[at + 4] & 0xff) >>> 1) & 4)
                    | (((source[at + 5] & 0xff) << 3) & 16)
                    | (((source[at + 6] & 0xff) << 5) & 32)
                    | (((source[at + 7] & 0xff) >>> 4) & 8));
        }
        plaintext[31] = 1;

        var first = block(xor(plaintext, 0, 16, iv));
        var key = new byte[32];
        System.arraycopy(first, 0, key, 0, 16);
        System.arraycopy(block(xor(plaintext, 16, 16, first)), 0, key, 16, 16);

        var output = source.clone();
        for (int i = 0; i < 31; i++) {
            int at = i * 8;
            int k = key[i] & 0xff;
            output[at] = (byte) ((output[at] & 0xdf) | ((k << 4) & 32));
            output[at + 1] = (byte) ((output[at + 1] & 0xbf) | (k & 64));
            output[at + 2] = (byte) ((output[at + 2] & 0xfb) | ((k << 2) & 4));
            output[at + 3] = (byte) ((output[at + 3] & 0xef) | ((k >>> 3) & 16));
            output[at + 4] = (byte) ((output[at + 4] & 0xf7) | ((k + k) & 8));
            output[at + 5] = (byte) ((output[at + 5] & 0xfd) | ((k >>> 3) & 2));
            output[at + 6] = (byte) ((output[at + 6] & 0xfe) | ((k >>> 5) & 1));
            output[at + 7] = (byte) ((output[at + 7] & 0x7f) | ((k << 4) & 128));
        }
        var result = new byte[output.length + 1];
        result[0] = key[31];
        System.arraycopy(output, 0, result, 1, output.length);
        return result;
    }

    private byte[] block(byte[] value) {
        int[][] rows = new int[4][4];
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                rows[i][j] = value[i * 4 + j] & 0xff;
            }
        }
        addCon(rows, 0);
        for (int round = 1; round <= 2; round++) {
            for (int i = 0; i < 4; i++) {
                for (int j = 0; j < 4; j++) {
                    rows[i][j] = box[rows[i][j]];
                }
            }
            var before = new int[4][4];
            for (int i = 0; i < 4; i++) {
                System.arraycopy(rows[i], 0, before[i], 0, 4);
            }
            for (int i = 0; i < 4; i++) {
                System.arraycopy(before[con[i]], 0, rows[i], 0, 4);
            }
            var flat = new int[16];
            for (int i = 0; i < 4; i++) {
                System.arraycopy(rows[i], 0, flat, i * 4, 4);
            }
            for (int i = 0; i < 16; i++) {
                rows[i / 4][i % 4] = flat[order[i]];
            }
            if (round == 1) {
                for (int i = 0; i < 4; i++) {
                    var old = rows[i].clone();
                    for (int j = 0; j < 4; j++) {
                        rows[i][j] = old[con[j]];
                    }
                }
                for (int i = 0; i < 4; i++) {
                    int total = rows[0][i] ^ rows[1][i] ^ rows[2][i] ^ rows[3][i];
                    int original = rows[0][i];
                    rows[0][i] ^= total ^ xtime(rows[0][i] ^ rows[1][i]);
                    rows[1][i] ^= total ^ xtime(rows[1][i] ^ rows[2][i]);
                    rows[2][i] ^= total ^ xtime(rows[2][i] ^ rows[3][i]);
                    rows[3][i] ^= total ^ xtime(rows[3][i] ^ original);
                }
            }
            addCon(rows, round * 4);
        }
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                rows[i][j] ^= keys[4 + i][j];
            }
        }
        var output = new byte[16];
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                output[i * 4 + j] = (byte) rows[i][j];
            }
        }
        return output;
    }

    private void addCon(int[][] rows, int offset) {
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                rows[i][j] ^= keys[offset + i][con[j]];
            }
        }
    }

    private static int xtime(int value) {
        return ((value << 1) ^ ((value & 128) != 0 ? 0x1b : 0)) & 0xff;
    }

    private static byte[] xor(byte[] source, int offset, int length, byte[] key) {
        var result = new byte[length];
        for (int i = 0; i < length; i++) {
            result[i] = (byte) (source[offset + i] ^ key[i % key.length]);
        }
        return result;
    }
}
