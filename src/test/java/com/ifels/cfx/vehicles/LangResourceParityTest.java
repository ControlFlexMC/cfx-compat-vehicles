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

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * MC 1.12.2 only ever loads {@code assets/<modid>/lang/<locale>.lang}.
 *
 * <p>{@code net.minecraft.client.resources.Locale#loadLocaleDataFiles} formats the literal
 * {@code lang/%s.lang} and parses it line by line; the {@code .json} files next to it are the 1.13+
 * format and are read by NOTHING on this branch. A {@code nameKey} the mod registers but the
 * {@code .lang} does not carry is therefore handed back to ControlFlex as the raw key, and
 * ControlFlex falls back to the action id -- which is how the state override table ended up listing
 * {@code cfx_compat_vehicles:forward_throttle} instead of "Forward / Throttle".</p>
 *
 * <p>Parser contract, from the shipped class ({@code cfb} in the obfuscated 1.12.2 jar): the splitter
 * is {@code Splitter.on('=').limit(2)} and a line is kept only when the split yields two parts. So a
 * line needs at least one '='; a second '=' stays inside the value; a line without '=' is dropped
 * with "Skipping bad locale entry".</p>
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
    void everyLangLineSurvivesTheParser() throws Exception {
        List<String> problems = new ArrayList<>();
        for (String locale : LOCALES) {
            for (String line : rawLines(locale)) {
                if (line.isEmpty() || line.charAt(0) == '#') {
                    continue;
                }
                int eq = line.indexOf('=');
                if (eq < 0) {
                    problems.add(locale + ": no '=' -> MC skips the line: " + line);
                } else if (eq == 0) {
                    problems.add(locale + ": empty key -> nothing can look it up: " + line);
                }
            }
        }
        assertTrue(problems.isEmpty(), problems.toString());
    }

    @Test
    void noLocaleDeclaresTheSameKeyTwice() throws Exception {
        List<String> problems = new ArrayList<>();
        for (String locale : LOCALES) {
            Map<String, Integer> seen = new LinkedHashMap<>();
            for (String line : rawLines(locale)) {
                if (line.isEmpty() || line.charAt(0) == '#') {
                    continue;
                }
                int eq = line.indexOf('=');
                String key = eq <= 0 ? line : line.substring(0, eq).trim();
                Integer times = seen.get(key);
                seen.put(key, times == null ? 1 : times + 1);
            }
            for (Map.Entry<String, Integer> entry : seen.entrySet()) {
                if (entry.getValue() > 1) {
                    problems.add(locale + ": " + entry.getKey() + " appears "
                            + entry.getValue() + " times; MC keeps the last one");
                }
            }
        }
        assertTrue(problems.isEmpty(), problems.toString());
    }

    private static List<String> rawLines(String locale) throws Exception {
        String text = read("/assets/cfx_compat_vehicles/lang/" + locale + ".lang");
        List<String> out = new ArrayList<>();
        for (String line : text.split("\n")) {
            out.add(line.trim());
        }
        return out;
    }

    private static Map<String, String> langEntries(String locale) throws Exception {
        Map<String, String> out = new LinkedHashMap<>();
        for (String line : rawLines(locale)) {
            if (line.isEmpty() || line.charAt(0) == '#') {
                continue;
            }
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            out.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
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
