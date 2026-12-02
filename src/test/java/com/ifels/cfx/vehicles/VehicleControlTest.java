package com.ifels.cfx.vehicles;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VehicleControlTest {

    @Test
    void noImpulseBasedHeldMethodRemains() {
        try {
            VehicleControl.class.getDeclaredMethod("isHeld", float.class, float.class);
            org.junit.jupiter.api.Assertions.fail("isHeld(float,float) must be removed");
        } catch (NoSuchMethodException expected) {
            // expected: vehicle controls are driven only by registered actions
        }
    }

    @Test
    void eachSlotHasItsOwnActionAndDefault() {
        assertEquals("cfx_compat_vehicles:forward_throttle", VehicleControl.FORWARD.actionId());
        assertEquals("cfx_compat_vehicles:brake_reverse", VehicleControl.BACKWARD.actionId());
        assertEquals("cfx_compat_vehicles:steer_left", VehicleControl.LEFT.actionId());
        assertEquals("cfx_compat_vehicles:steer_right", VehicleControl.RIGHT.actionId());
        assertEquals("leftStickUp", VehicleControl.FORWARD.defaultButton());
        assertEquals("leftStickDown", VehicleControl.BACKWARD.defaultButton());
        assertEquals("leftStickLeft", VehicleControl.LEFT.defaultButton());
        assertEquals("leftStickRight", VehicleControl.RIGHT.defaultButton());
    }
}
