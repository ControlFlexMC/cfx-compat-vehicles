package com.ifels.cfx.vehicles;

import com.ifels.controlflex.api.AnalogValues;
import com.ifels.controlflex.api.ButtonName;
import com.ifels.controlflex.api.ControlFlexApi;
import com.ifels.controlflex.api.IActionBindingInfo;
import com.ifels.controlflex.api.IActionBindingProvider;
import com.ifels.controlflex.api.IControllerState;
import com.ifels.controlflex.api.IInputProvider;
import com.ifels.controlflex.api.IStateAdaptationInfo;
import com.ifels.controlflex.api.IStateAdaptationProvider;
import com.ifels.controlflex.api.StateAdaptationType;
import com.ifels.controlflex.api.StateMoveMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.util.ResourceLocation;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Resolves ControlFlex analog values into Immersive Vehicles joystick axes.
 *
 * <p>A trigger binding bypasses both the global analog-movement setting and the
 * driving adaptation's Move Mode: throttle/brake bound to LT/RT is always
 * continuous. Stick directions keep the previous gates, so non-analog Move
 * Modes still use the discrete key bridge. Digital bindings return
 * {@code null}, letting the existing keyboard bridge handle them.</p>
 *
 * <p>Adapted to Java 8 / Minecraft 1.12.2: no switch expressions or
 * {@code Set.of}; the player type is {@code EntityPlayerSP} and entity ids
 * come from {@code EntityList}.</p>
 */
public final class VehicleAnalogInput {

    private static final Set<String> ANALOG_BUTTONS = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList(
                    ButtonName.LEFT_STICK_UP, ButtonName.LEFT_STICK_DOWN,
                    ButtonName.LEFT_STICK_LEFT, ButtonName.LEFT_STICK_RIGHT,
                    ButtonName.RIGHT_STICK_UP, ButtonName.RIGHT_STICK_DOWN,
                    ButtonName.RIGHT_STICK_LEFT, ButtonName.RIGHT_STICK_RIGHT,
                    ButtonName.LEFT_TRIGGER, ButtonName.RIGHT_TRIGGER)));

    private static final Set<String> TRIGGER_BUTTONS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    ButtonName.LEFT_TRIGGER, ButtonName.RIGHT_TRIGGER)));

    private VehicleAnalogInput() {
    }

    /** Whether a bound analog input may feed the joystick path. */
    static boolean analogAllowed(String button, boolean analogMovementEnabled,
                                 StateMoveMode moveMode) {
        if (button == null || !ANALOG_BUTTONS.contains(button)) {
            return false;
        }
        if (TRIGGER_BUTTONS.contains(button)) {
            return true;
        }
        return analogMovementEnabled && moveMode == StateMoveMode.ANALOG;
    }

    /** @return normalized 0..1 axis value, or null when the discrete path should be used. */
    public static Double axisValue(String controlName, boolean ignoreDeadzone) {
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        if (player == null || player.getRidingEntity() == null) {
            return null;
        }
        IActionBindingProvider bindings = ControlFlexApi.getActionBindingProvider();
        IInputProvider input = ControlFlexApi.getInputProvider();
        if (bindings == null || input == null || !input.isConnected()) {
            return null;
        }
        IControllerState state = input.getControllerState();
        if (state == null) {
            return null;
        }
        boolean analogMovementEnabled = input.isAnalogMovementEnabled();
        StateMoveMode moveMode = currentMoveMode(player);
        if ("CAR_GAS".equals(controlName) || "AIRCRAFT_THROTTLE".equals(controlName)) {
            return magnitude(VehicleControl.FORWARD, bindings, state,
                    analogMovementEnabled, moveMode);
        }
        if ("CAR_BRAKE".equals(controlName) || "AIRCRAFT_BRAKE".equals(controlName)) {
            return magnitude(VehicleControl.BACKWARD, bindings, state,
                    analogMovementEnabled, moveMode);
        }
        if ("CAR_TURN".equals(controlName) || "AIRCRAFT_YAW".equals(controlName)) {
            return turnAxis(bindings, state, analogMovementEnabled, moveMode);
        }
        return null;
    }

    /** True only while the analog input is actually deflected, not merely bound. */
    public static boolean isAnalogControl(String controlName) {
        Double value = axisValue(controlName, false);
        if (value == null) {
            return false;
        }
        if ("CAR_TURN".equals(controlName) || "AIRCRAFT_YAW".equals(controlName)) {
            return Math.abs(value - 0.5) > 0.001;
        }
        return value > 0.001;
    }

    /** @return the active driving Move Mode, or null when no adaptation info is available. */
    private static StateMoveMode currentMoveMode(EntityPlayerSP player) {
        IStateAdaptationProvider provider = ControlFlexApi.getStateAdaptationProvider();
        if (provider == null) {
            return null;
        }
        Entity vehicle = player.getRidingEntity();
        if (vehicle == null) {
            return null;
        }
        ResourceLocation id = EntityList.getKey(vehicle);
        if (id == null) {
            return null;
        }
        IStateAdaptationInfo info = provider.getStateAdaptation(
                StateAdaptationType.DRIVING, id.toString());
        return info == null ? null : info.getMoveMode();
    }

    private static Double magnitude(VehicleControl control, IActionBindingProvider bindings,
                                    IControllerState state, boolean analogMovementEnabled,
                                    StateMoveMode moveMode) {
        return magnitude(control, bindings.getActiveBinding(control.actionId()), state,
                analogMovementEnabled, moveMode);
    }

    /** Testable wiring: applies the gate to the action's active binding. */
    static Double magnitude(VehicleControl control, IActionBindingInfo info,
                            IControllerState state, boolean analogMovementEnabled,
                            StateMoveMode moveMode) {
        if (info == null) {
            return null;
        }
        List<String> buttons = info.getButtons();
        if (buttons.isEmpty()) {
            return null;
        }
        // Shift modifiers come first; the action's own button is last.
        String button = buttons.get(buttons.size() - 1);
        if (!analogAllowed(button, analogMovementEnabled, moveMode)) {
            return null;
        }
        return (double) AnalogValues.magnitude(state, button);
    }

    /** CAR_TURN expects 0..1: 0.5 center, 1 full right, 0 full left. */
    private static Double turnAxis(IActionBindingProvider bindings, IControllerState state,
                                   boolean analogMovementEnabled, StateMoveMode moveMode) {
        Double left = magnitude(VehicleControl.LEFT, bindings, state,
                analogMovementEnabled, moveMode);
        Double right = magnitude(VehicleControl.RIGHT, bindings, state,
                analogMovementEnabled, moveMode);
        if (left == null || right == null) {
            return null;
        }
        return (right - left + 1.0) / 2.0;
    }
}
