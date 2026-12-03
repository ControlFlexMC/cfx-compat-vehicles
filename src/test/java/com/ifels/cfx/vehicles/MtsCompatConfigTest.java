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
        // IV 1.12.2 registers the seat entity as mts:mts_entity_seat
        // (mcinterface1122.BuilderEntityLinkedSeat builds new ResourceLocation("mts",
        // "mts_entity_seat")); 1.16.5+ uses mts:builder_seat. Naming the newer id here made
        // the DRIVING state unreachable, so every layer override fell back to the defaults.
        assertTrue(text.contains("\"targets\": [\n            \"mts:mts_entity_seat\""));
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
