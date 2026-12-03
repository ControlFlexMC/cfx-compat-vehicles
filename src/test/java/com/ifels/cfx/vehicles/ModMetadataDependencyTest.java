package com.ifels.cfx.vehicles;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Immersive Vehicles must stay optional.
 *
 * <p>Forge and NeoForge read different keys for the same thing: Forge 1.20.1 reads
 * {@code mandatory} and treats it as required, NeoForge 21.1 reads {@code type} only and
 * defaults to {@code REQUIRED} when it is absent. Writing {@code mandatory = false} into a
 * NeoForge manifest is silently ignored, which turns mts into a hard dependency and crashes
 * startup when the mod is not installed.
 */
class ModMetadataDependencyTest {

    private static final Pattern MTS_BLOCK =
            Pattern.compile("modId\\s*=\\s*\"mts\"[^\\[]*");

    @Test
    void mtsDependencyIsOptionalInNeoForgeManifest() throws Exception {
        String text = read("/META-INF/neoforge.mods.toml");
        if (text == null) {
            return; // not a NeoForge branch
        }
        String block = mtsBlock(text);
        assertTrue(block.contains("type = \"optional\""),
                "NeoForge ignores 'mandatory'; mts must use type = \"optional\"");
        assertFalse(block.contains("mandatory"),
                "NeoForge does not read 'mandatory'; keep the manifest honest");
    }

    @Test
    void mtsDependencyIsOptionalInForgeManifest() throws Exception {
        String text = read("/META-INF/mods.toml");
        if (text == null) {
            return; // not a Forge branch
        }
        String block = mtsBlock(text);
        assertTrue(block.contains("mandatory = false"),
                "Forge requires the 'mandatory' field; mts must stay optional");
    }

    private static String mtsBlock(String text) {
        Matcher matcher = MTS_BLOCK.matcher(text);
        assertTrue(matcher.find(), "no mts dependency block found in the mod manifest");
        return matcher.group();
    }

    private static String read(String resource) throws Exception {
        try (InputStream in = ModMetadataDependencyTest.class.getResourceAsStream(resource)) {
            if (in == null) {
                return null;
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
