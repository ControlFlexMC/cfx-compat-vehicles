package com.ifels.cfx.vehicles;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MtsCompatConfigTest {

    @Test
    void drivingConfigDeclaresTargetsAndMainDefaults() throws Exception {
        String text;
        try (InputStream in = MtsCompatConfigTest.class.getResourceAsStream(
                "/assets/cfx_compat_vehicles/compat/mts.json")) {
            if (in == null) {
                throw new AssertionError("bundled mts.json is missing");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            text = new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
        assertTrue(text.contains("\"targets\": [\n            \"mts:builder_seat\""));
        assertTrue(text.contains("cfx_compat_vehicles:forward_throttle"));
        assertTrue(text.contains("cfx_compat_vehicles:brake_reverse"));
        assertTrue(text.contains("cfx_compat_vehicles:steer_left"));
        assertTrue(text.contains("cfx_compat_vehicles:steer_right"));
        assertTrue(text.contains("leftStickUp|HOLD"));
        assertTrue(text.contains("leftStickDown|HOLD"));
        assertTrue(text.contains("leftStickLeft|HOLD"));
        assertTrue(text.contains("leftStickRight|HOLD"));
    }
}
