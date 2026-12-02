package com.ifels.cfx.vehicles.mixin;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertFalse;

class InterfaceInputMixinTest {

    @Test
    void discreteBridgeDoesNotReadMovementImpulses() throws IOException {
        Path source = Paths.get("src/main/java/com/ifels/cfx/vehicles/mixin/InterfaceInputMixin.java");
        String text = new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
        String[] forbidden = {"forwardImpulse", "leftImpulse", "moveForward", "moveStrafing",
                "getMoveVector", "isHeld("};
        for (String token : forbidden) {
            assertFalse(text.contains(token),
                    "vehicle controls must come from registered actions, not " + token);
        }
    }
}
