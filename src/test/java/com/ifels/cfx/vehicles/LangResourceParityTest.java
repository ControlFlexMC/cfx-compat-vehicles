package com.ifels.cfx.vehicles;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * MC 1.12.2 only ever loads {@code assets/<modid>/lang/<locale>.lang}.
 *
 * <p>{@code net.minecraft.client.resources.Locale#loadLocaleDataFiles} builds that file name
 * literally and parses it line by line; the {@code .json} files next to it are the 1.13+ format
 * and are read by NOTHING on this branch. A {@code nameKey} the mod registers but the {@code .lang}
 * does not carry is therefore handed back to ControlFlex as the raw key, and ControlFlex falls back
 * to the action id -- which is exactly how the state override table ended up listing
 * {@code cfx_compat_vehicles:forward_throttle} instead of "Forward / Throttle".</p>
 *
 * <p>The tests below pin both halves of that contract: every registered name key resolves in both
 * shipped locales, and every {@code .lang} line survives MC's parser (which splits on '=' with no
 * limit and silently drops any line that does not yield exactly two parts).</p>
 */
class LangResourceParityTest {

    private static final String[] LOCALES = {"en_us", "zh_cn"};

    private static final Pattern JSON_KEY = Pattern.compile("\"([^\"]+)\"\\s*:");

    @Test
    void everyRegisteredActionNameKeyIsTranslated() throws Exception {
        List<String> problems = new ArrayList<>();
        for (String locale : LOCALES) {
            Map<String, String> lang = langEntries(locale);
            Map<String, String> json = jsonKeys(locale);
            for (VehicleControl control : VehicleControl.values()) {
                String key = control.nameKey();
                if (!lang.containsKey(key)) {
                    problems.add(locale + ": " + key + " is missing from " + locale + ".lang"
                            + (json.containsKey(key)
                            ? " (present in " + locale + ".json)" : ""));
                }
            }
            for (String key : json.keySet()) {
                if (!lang.containsKey(key)) {
                    problems.add(locale + ": " + key + " is in " + locale
                            + ".json but not in " + locale + ".lang");
                }
            }
        }
        assertTrue(problems.isEmpty(),
                "1.12.2 resolves translations from .lang only; raw keys reach the screen as raw"
                        + " action ids: " + problems);
    }

    @Test
    void everyLangLineParsesIntoExactlyTwoParts() throws Exception {
        List<String> problems = new ArrayList<>();
        for (String locale : LOCALES) {
            for (Map.Entry<String, String> entry : readLangLines(locale).entrySet()) {
                String raw = entry.getValue();
                if (raw.indexOf('=') != raw.lastIndexOf('=')) {
                    problems.add(locale + ": " + entry.getKey()
                            + " has more than one '=' -- MC drops the whole line");
                }
            }
        }
        assertTrue(problems.isEmpty(), problems.toString());
    }

    @Test
    void localesShipASingleLinePerKey() throws Exception {
        for (String locale : LOCALES) {
            Map<String, String> entries = readLangLines(locale);
            assertEquals(entries.size(), langEntries(locale).size(),
                    locale + ".lang declares duplicate keys; MC keeps only the last one");
        }
    }

    /** key -> value for the shipped {@code .lang}, values still raw (they may carry '='). */
    private static Map<String, String> readLangLines(String locale) throws Exception {
        String text = read("/assets/cfx_compat_vehicles/lang/" + locale + ".lang");
        Map<String, String> out = new LinkedHashMap<>();
        for (String line : text.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            int eq = trimmed.indexOf('=');
            if (eq <= 0) {
                throw new AssertionError(locale + ".lang has a line MC would drop: " + trimmed);
            }
            out.put(trimmed.substring(0, eq).trim(), trimmed.substring(eq + 1));
        }
        return out;
    }

    private static Map<String, String> langEntries(String locale) throws Exception {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : readLangLines(locale).entrySet()) {
            out.put(entry.getKey(), entry.getValue().trim());
        }
        return out;
    }

    private static Map<String, String> jsonKeys(String locale) throws Exception {
        String text = read("/assets/cfx_compat_vehicles/lang/" + locale + ".json");
        Map<String, String> out = new LinkedHashMap<>();
        Matcher matcher = JSON_KEY.matcher(text);
        while (matcher.find()) {
            out.put(matcher.group(1), "");
        }
        return out;
    }

    private static String read(String path) throws Exception {
        try (InputStream in = LangResourceParityTest.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new AssertionError("missing classpath resource " + path);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
