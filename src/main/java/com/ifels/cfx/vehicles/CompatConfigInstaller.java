package com.ifels.cfx.vehicles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * SHA-1 gate for the bridge-owned compat JSON in
 * {@code config/controlflex/compat/mods/}. The bundled file is only rewritten when
 * its fingerprint differs, so a user edit to the mods-layer file survives restarts
 * as long as the mod does not ship a new version.
 */
public final class CompatConfigInstaller {

    public static final String COMPAT_FILE_NAME = "mts.json";
    public static final String MODS_RELATIVE = "config/controlflex/compat/mods";

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private CompatConfigInstaller() {
    }

    /** SHA-1 of {@code data} as 40-char lowercase hex, or {@code null} if unavailable. */
    public static String sha1Hex(byte[] data) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(data);
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(HEX[(b >> 4) & 0xF]).append(HEX[b & 0xF]);
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return null;
        }
    }

    /**
     * @return {@code false} when {@code bundled} is null (caller must not install);
     *         {@code true} when the destination is missing/unreadable or its SHA-1
     *         differs from the bundled bytes.
     */
    public static boolean needsOverwrite(byte[] bundled, Path dest) {
        if (bundled == null || dest == null) {
            return false;
        }
        String expected = sha1Hex(bundled);
        if (expected == null) {
            return true;
        }
        if (!Files.isRegularFile(dest)) {
            return true;
        }
        try {
            String actual = sha1Hex(Files.readAllBytes(dest));
            return actual == null || !expected.equals(actual);
        } catch (IOException e) {
            return true;
        }
    }
}
