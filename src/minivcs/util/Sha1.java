package minivcs.util;

import java.nio.charset.StandardCharsets;

/**
 * SHA-1 (FIPS 180-4) written from scratch, used to give files and versions content-based ids.
 *
 * <p>Equal content always gets the same id, and changing even one character changes the id
 * completely. Time is O(n) in the length of the input.
 */
public final class Sha1 {
    private static final int BLOCK_BYTES = 64;
    private static final String HEX_DIGITS = "0123456789abcdef";

    private Sha1() {
    }

    /** The 40-character lowercase hex SHA-1 of the UTF-8 bytes of {@code text}. */
    public static String hash(String text) {
        byte[] padded = pad(text.getBytes(StandardCharsets.UTF_8));
        int h0 = 0x67452301;
        int h1 = 0xEFCDAB89;
        int h2 = 0x98BADCFE;
        int h3 = 0x10325476;
        int h4 = 0xC3D2E1F0;

        int[] w = new int[80];
        for (int offset = 0; offset < padded.length; offset += BLOCK_BYTES) {
            for (int i = 0; i < 16; i++) {
                int j = offset + 4 * i;
                w[i] = ((padded[j] & 0xff) << 24) | ((padded[j + 1] & 0xff) << 16)
                        | ((padded[j + 2] & 0xff) << 8) | (padded[j + 3] & 0xff);
            }
            for (int i = 16; i < 80; i++)
                w[i] = Integer.rotateLeft(w[i - 3] ^ w[i - 8] ^ w[i - 14] ^ w[i - 16], 1);

            int a = h0, b = h1, c = h2, d = h3, e = h4;
            for (int i = 0; i < 80; i++) {
                int f;
                int k;
                if (i < 20) {
                    f = (b & c) | (~b & d);
                    k = 0x5A827999;
                } else if (i < 40) {
                    f = b ^ c ^ d;
                    k = 0x6ED9EBA1;
                } else if (i < 60) {
                    f = (b & c) | (b & d) | (c & d);
                    k = 0x8F1BBCDC;
                } else {
                    f = b ^ c ^ d;
                    k = 0xCA62C1D6;
                }
                int temp = Integer.rotateLeft(a, 5) + f + e + k + w[i];
                e = d;
                d = c;
                c = Integer.rotateLeft(b, 30);
                b = a;
                a = temp;
            }
            h0 += a;
            h1 += b;
            h2 += c;
            h3 += d;
            h4 += e;
        }
        return hex(h0) + hex(h1) + hex(h2) + hex(h3) + hex(h4);
    }

    /** Appends the 1 bit, zero padding and the 64-bit message length so the total is a multiple of 64 bytes. */
    private static byte[] pad(byte[] message) {
        long bitLength = (long) message.length * 8;
        int paddedLength = ((message.length + 8) / BLOCK_BYTES + 1) * BLOCK_BYTES;
        byte[] padded = new byte[paddedLength];
        System.arraycopy(message, 0, padded, 0, message.length);
        padded[message.length] = (byte) 0x80;
        for (int i = 0; i < 8; i++) padded[paddedLength - 1 - i] = (byte) (bitLength >>> (8 * i));
        return padded;
    }

    private static String hex(int value) {
        char[] out = new char[8];
        for (int i = 7; i >= 0; i--) {
            out[i] = HEX_DIGITS.charAt(value & 0xf);
            value >>>= 4;
        }
        return new String(out);
    }
}
