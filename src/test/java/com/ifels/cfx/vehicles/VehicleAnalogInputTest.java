package com.ifels.cfx.vehicles;

import com.ifels.controlflex.api.ButtonName;
import com.ifels.controlflex.api.IActionBindingInfo;
import com.ifels.controlflex.api.IControllerState;
import com.ifels.controlflex.api.StateMoveMode;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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

    @Test
    void triggerMagnitudeBypassesGatesInMagnitudeWiring() {
        Double value = VehicleAnalogInput.magnitude(VehicleControl.FORWARD,
                binding(ButtonName.LEFT_TRIGGER), controllerState(),
                false, StateMoveMode.EIGHT_WAY);
        assertEquals(0.75f, value, 0.0001f);
    }

    @Test
    void stickMagnitudeStillHonorsGatesInMagnitudeWiring() {
        assertNull(VehicleAnalogInput.magnitude(VehicleControl.FORWARD,
                binding(ButtonName.LEFT_STICK_UP), controllerState(),
                false, StateMoveMode.ANALOG));
        assertNull(VehicleAnalogInput.magnitude(VehicleControl.FORWARD,
                binding(ButtonName.LEFT_STICK_UP), controllerState(),
                true, StateMoveMode.EIGHT_WAY));
    }

    @Test
    void digitalMagnitudeFallsBackToDiscretePath() {
        assertNull(VehicleAnalogInput.magnitude(VehicleControl.FORWARD,
                binding(ButtonName.A), controllerState(), true, StateMoveMode.ANALOG));
    }

    private static IActionBindingInfo binding(final String... buttons) {
        return (IActionBindingInfo) Proxy.newProxyInstance(
                VehicleAnalogInputTest.class.getClassLoader(),
                new Class<?>[]{IActionBindingInfo.class},
                (proxy, method, args) -> {
                    if ("getButtons".equals(method.getName())) {
                        return Arrays.asList(buttons);
                    }
                    if ("getActionId".equals(method.getName())) {
                        return "test.action";
                    }
                    return defaultValue(method.getReturnType());
                });
    }

    private static IControllerState controllerState() {
        return (IControllerState) Proxy.newProxyInstance(
                VehicleAnalogInputTest.class.getClassLoader(),
                new Class<?>[]{IControllerState.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getLeftTrigger":
                            return 0.75f;
                        case "getRightTrigger":
                            return 0.60f;
                        case "getLeftStickY":
                        case "getRightStickX":
                        case "getRightStickY":
                            return 0.80f;
                        case "getLeftStickX":
                            return -0.80f;
                        default:
                            return defaultValue(method.getReturnType());
                    }
                });
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) {
            return false;
        }
        if (type == float.class) {
            return 0f;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == double.class) {
            return 0d;
        }
        return null;
    }
}
