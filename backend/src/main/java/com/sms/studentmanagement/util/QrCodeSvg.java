package com.sms.studentmanagement.util;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * শূন্য-ডিপেন্ডেন্সি ISO/IEC 18004 QR Code (Version 1-5, ECC Level L, Byte Mode) জেনারেটর।
 * SVG `<path d="...">` ফেরায় যাতে React ও Print-এ ঝকঝকে ভেক্টর QR দেখানো যায়।
 */
public final class QrCodeSvg {

    public record QrData(int size, String pathData) {
    }

    // Version 1..5 Level-L (সর্বোচ্চ পেলোড: ১৭, ৩২, ৫৩, ৭৮, ১০৬ বাইট) - সবগুলো একক RS ব্লক
    private static final int[] DATA_CODEWORDS = {0, 19, 34, 55, 80, 108};
    private static final int[] ECC_CODEWORDS = {0, 7, 10, 15, 20, 26};
    private static final int[] ALIGN_POS = {0, 0, 18, 22, 26, 30};

    private static final int[] GF_EXP = new int[512];
    private static final int[] GF_LOG = new int[256];

    static {
        int x = 1;
        for (int i = 0; i < 255; i++) {
            GF_EXP[i] = x;
            GF_LOG[x] = i;
            x <<= 1;
            if ((x & 0x100) != 0) {
                x ^= 0x11D;
            }
        }
        for (int i = 255; i < 512; i++) {
            GF_EXP[i] = GF_EXP[i - 255];
        }
    }

    private QrCodeSvg() {
    }

    public static QrData generate(String text) {
        byte[] payload = (text == null ? "" : text).getBytes(StandardCharsets.UTF_8);
        int version = chooseVersion(payload.length);
        int size = 17 + 4 * version;

        int dataCap = DATA_CODEWORDS[version];
        int eccLen = ECC_CODEWORDS[version];
        byte[] data = encodeByteMode(payload, dataCap);
        byte[] ecc = computeEcc(data, eccLen);

        byte[] allBytes = new byte[dataCap + eccLen];
        System.arraycopy(data, 0, allBytes, 0, dataCap);
        System.arraycopy(ecc, 0, allBytes, dataCap, eccLen);

        boolean[][] modules = new boolean[size][size];
        boolean[][] isFunction = new boolean[size][size];

        drawFunctionPatterns(version, size, modules, isFunction);
        drawCodewords(size, allBytes, modules, isFunction);

        int bestMask = 0;
        long lowestPenalty = Long.MAX_VALUE;
        for (int mask = 0; mask < 8; mask++) {
            applyMask(size, mask, modules, isFunction);
            drawFormatBits(size, mask, modules, isFunction);
            long penalty = penaltyScore(size, modules);
            if (penalty < lowestPenalty) {
                lowestPenalty = penalty;
                bestMask = mask;
            }
            applyMask(size, mask, modules, isFunction);
        }

        applyMask(size, bestMask, modules, isFunction);
        drawFormatBits(size, bestMask, modules, isFunction);

        int quiet = 2;
        int fullSize = size + quiet * 2;
        StringBuilder sb = new StringBuilder();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (modules[y][x]) {
                    sb.append('M').append(x + quiet).append(',').append(y + quiet).append("h1v1h-1z");
                }
            }
        }
        return new QrData(fullSize, sb.toString());
    }

    private static int chooseVersion(int byteLen) {
        for (int v = 1; v <= 5; v++) {
            // 4 bits mode + 8 bits length = 12 bits -> needs 2 bytes overhead
            if (byteLen + 2 <= DATA_CODEWORDS[v]) {
                return v;
            }
        }
        throw new IllegalArgumentException("QR পেলোড খুব বড় (" + byteLen + " বাইট)");
    }

    private static byte[] encodeByteMode(byte[] payload, int dataCap) {
        int[] bits = new int[dataCap * 8];
        int pos = 0;
        pos = appendBits(bits, pos, 0b0100, 4); // Byte mode
        pos = appendBits(bits, pos, payload.length, 8);
        for (byte b : payload) {
            pos = appendBits(bits, pos, b & 0xFF, 8);
        }
        int terminator = Math.min(4, dataCap * 8 - pos);
        pos += terminator;
        while (pos % 8 != 0) {
            pos++;
        }
        byte[] out = new byte[dataCap];
        int byteCount = pos / 8;
        for (int i = 0; i < byteCount; i++) {
            int val = 0;
            for (int b = 0; b < 8; b++) {
                val = (val << 1) | bits[i * 8 + b];
            }
            out[i] = (byte) val;
        }
        int padIdx = 0;
        for (int i = byteCount; i < dataCap; i++) {
            out[i] = (byte) (padIdx % 2 == 0 ? 0xEC : 0x11);
            padIdx++;
        }
        return out;
    }

    private static int appendBits(int[] bits, int pos, int val, int len) {
        for (int i = len - 1; i >= 0; i--) {
            bits[pos++] = (val >>> i) & 1;
        }
        return pos;
    }

    private static byte[] computeEcc(byte[] data, int eccLen) {
        int[] gen = generatorPoly(eccLen);
        int[] rem = new int[eccLen];
        for (byte b : data) {
            int factor = (b & 0xFF) ^ rem[0];
            System.arraycopy(rem, 1, rem, 0, eccLen - 1);
            rem[eccLen - 1] = 0;
            if (factor != 0) {
                for (int j = 0; j < eccLen; j++) {
                    rem[j] ^= gfMul(gen[j], factor);
                }
            }
        }
        byte[] out = new byte[eccLen];
        for (int i = 0; i < eccLen; i++) {
            out[i] = (byte) rem[i];
        }
        return out;
    }

    private static int[] generatorPoly(int degree) {
        int[] poly = new int[degree];
        poly[degree - 1] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = 0; j < degree; j++) {
                poly[j] = gfMul(poly[j], root);
                if (j + 1 < degree) {
                    poly[j] ^= poly[j + 1];
                }
            }
            root = gfMul(root, 2);
        }
        return poly;
    }

    private static int gfMul(int a, int b) {
        if (a == 0 || b == 0) return 0;
        return GF_EXP[GF_LOG[a] + GF_LOG[b]];
    }

    private static void drawFunctionPatterns(int version, int size, boolean[][] modules, boolean[][] isFunc) {
        for (int i = 0; i < size; i++) {
            setFunc(6, i, i % 2 == 0, modules, isFunc);
            setFunc(i, 6, i % 2 == 0, modules, isFunc);
        }
        drawFinderPattern(3, 3, size, modules, isFunc);
        drawFinderPattern(size - 4, 3, size, modules, isFunc);
        drawFinderPattern(3, size - 4, size, modules, isFunc);

        if (version >= 2) {
            int pos = ALIGN_POS[version];
            drawAlignmentPattern(pos, pos, modules, isFunc);
        }

        // Format info reserves
        for (int i = 0; i < 9; i++) {
            if (i != 6) {
                setFunc(8, i, false, modules, isFunc);
                setFunc(i, 8, false, modules, isFunc);
            }
        }
        for (int i = 0; i < 8; i++) {
            setFunc(8, size - 1 - i, false, modules, isFunc);
            setFunc(size - 1 - i, 8, false, modules, isFunc);
        }
        setFunc(8, size - 8, true, modules, isFunc); // Dark module
    }

    private static void drawFinderPattern(int cx, int cy, int size, boolean[][] modules, boolean[][] isFunc) {
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                int xx = cx + dx;
                int yy = cy + dy;
                if (xx >= 0 && xx < size && yy >= 0 && yy < size) {
                    int dist = Math.max(Math.abs(dx), Math.abs(dy));
                    setFunc(xx, yy, dist != 2 && dist != 4, modules, isFunc);
                }
            }
        }
    }

    private static void drawAlignmentPattern(int cx, int cy, boolean[][] modules, boolean[][] isFunc) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                setFunc(cx + dx, cy + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1, modules, isFunc);
            }
        }
    }

    private static void drawFormatBits(int size, int mask, boolean[][] modules, boolean[][] isFunc) {
        // ECC Level L = 01
        int data = (0b01 << 3) | mask;
        int rem = data;
        for (int i = 0; i < 10; i++) {
            rem = (rem << 1) ^ (((rem >>> 9) & 1) * 0x537);
        }
        int bits = ((data << 10) | rem) ^ 0x5412;

        for (int i = 0; i <= 5; i++) setFunc(8, i, getBit(bits, i), modules, isFunc);
        setFunc(8, 7, getBit(bits, 6), modules, isFunc);
        setFunc(8, 8, getBit(bits, 7), modules, isFunc);
        setFunc(7, 8, getBit(bits, 8), modules, isFunc);
        for (int i = 9; i < 15; i++) setFunc(14 - i, 8, getBit(bits, i), modules, isFunc);

        for (int i = 0; i < 8; i++) setFunc(size - 1 - i, 8, getBit(bits, i), modules, isFunc);
        for (int i = 8; i < 15; i++) setFunc(8, size - 15 + i, getBit(bits, i), modules, isFunc);
        setFunc(8, size - 8, true, modules, isFunc);
    }

    private static void drawCodewords(int size, byte[] data, boolean[][] modules, boolean[][] isFunc) {
        int i = 0;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            for (int vert = 0; vert < size; vert++) {
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    boolean upward = ((right + 1) & 2) == 0;
                    int y = upward ? size - 1 - vert : vert;
                    if (!isFunc[y][x] && i < data.length * 8) {
                        modules[y][x] = getBit(data[i >>> 3] & 0xFF, 7 - (i & 7));
                        i++;
                    }
                }
            }
        }
    }

    private static void applyMask(int size, int mask, boolean[][] modules, boolean[][] isFunc) {
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (!isFunc[y][x]) {
                    boolean invert = switch (mask) {
                        case 0 -> (x + y) % 2 == 0;
                        case 1 -> y % 2 == 0;
                        case 2 -> x % 3 == 0;
                        case 3 -> (x + y) % 3 == 0;
                        case 4 -> (x / 3 + y / 2) % 2 == 0;
                        case 5 -> x * y % 2 + x * y % 3 == 0;
                        case 6 -> (x * y % 2 + x * y % 3) % 2 == 0;
                        case 7 -> ((x + y) % 2 + x * y % 3) % 2 == 0;
                        default -> false;
                    };
                    if (invert) modules[y][x] = !modules[y][x];
                }
            }
        }
    }

    private static long penaltyScore(int size, boolean[][] modules) {
        long penalty = 0;
        for (int y = 0; y < size; y++) {
            int runLen = 1;
            for (int x = 1; x < size; x++) {
                if (modules[y][x] == modules[y][x - 1]) {
                    runLen++;
                    if (runLen == 5) penalty += 3;
                    else if (runLen > 5) penalty++;
                } else {
                    runLen = 1;
                }
            }
        }
        for (int x = 0; x < size; x++) {
            int runLen = 1;
            for (int y = 1; y < size; y++) {
                if (modules[y][x] == modules[y - 1][x]) {
                    runLen++;
                    if (runLen == 5) penalty += 3;
                    else if (runLen > 5) penalty++;
                } else {
                    runLen = 1;
                }
            }
        }
        for (int y = 0; y < size - 1; y++) {
            for (int x = 0; x < size - 1; x++) {
                boolean c = modules[y][x];
                if (c == modules[y][x + 1] && c == modules[y + 1][x] && c == modules[y + 1][x + 1]) {
                    penalty += 3;
                }
            }
        }
        int dark = 0;
        for (boolean[] row : modules) {
            for (boolean m : row) if (m) dark++;
        }
        int total = size * size;
        int k = Math.abs(dark * 20 - total * 10) / total;
        return penalty + k * 10L;
    }

    private static void setFunc(int x, int y, boolean val, boolean[][] modules, boolean[][] isFunc) {
        modules[y][x] = val;
        isFunc[y][x] = true;
    }

    private static boolean getBit(int x, int i) {
        return ((x >>> i) & 1) != 0;
    }
}
