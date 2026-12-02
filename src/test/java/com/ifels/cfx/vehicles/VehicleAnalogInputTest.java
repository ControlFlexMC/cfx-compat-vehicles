package com.ifels.cfx.vehicles;

import com.ifels.controlflex.api.ButtonName;
import com.ifels.controlflex.api.StateMoveMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VehicleAnalogInputTest {

    @Test
    void leftTriggerBypassesAnalogGates() {
        assertTrue(VehicleAnalogInput.analogAllowed(
                ButtonName.LEFT_TRIGGER, false, StateMoveMode.EIGHT_WAY));
    }

    @Test
    void rightTriggerBypassesAnalogGates() {
        assertTrue(VehicleAnalogInput.analogAllowed(
                ButtonName.RIGHT_TRIGGER, false, StateMoveMode.WASD));
    }

    @Test
    void stickUsesAnalogWhenBothGatesAreOn() {
        assertTrue(VehicleAnalogInput.analogAllowed(
                ButtonName.LEFT_STICK_UP, true, StateMoveMode.ANALOG));
    }

    @Test
    void stickRequiresGlobalAnalogMovement() {
        assertFalse(VehicleAnalogInput.analogAllowed(
                ButtonName.LEFT_STICK_UP, false, StateMoveMode.ANALOG));
    }

    @Test
    void stickRequiresAnalogMoveMode() {
        assertFalse(VehicleAnalogInput.analogAllowed(
                ButtonName.LEFT_STICK_UP, true, StateMoveMode.EIGHT_WAY));
    }

    @Test
    void digitalButtonNeverUsesAnalogPath() {
        assertFalse(VehicleAnalogInput.analogAllowed(
                ButtonName.A, true, StateMoveMode.ANALOG));
    }
}
