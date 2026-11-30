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
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import java.util.List;
import java.util.Set;

/**
 * Resolves ControlFlex analog values into Immersive Vehicles joystick axes.
 *
 * <p>Only active when the current driving adaptation reports
 * {@link StateMoveMode#ANALOG} and the corresponding action is bound to an
 * analog-capable controller input. Digital bindings deliberately return
 * {@code null}, letting the existing keyboard bridge handle them.</p>
 */
public final class VehicleAnalogInput {

    private static final Set<String> ANALOG_BUTTONS = Set.of(
            ButtonName.LEFT_STICK_UP, ButtonName.LEFT_STICK_DOWN,
            ButtonName.LEFT_STICK_LEFT, ButtonName.LEFT_STICK_RIGHT,
            ButtonName.RIGHT_STICK_UP, ButtonName.RIGHT_STICK_DOWN,
            ButtonName.RIGHT_STICK_LEFT, ButtonName.RIGHT_STICK_RIGHT,
            ButtonName.LEFT_TRIGGER, ButtonName.RIGHT_TRIGGER);

    private VehicleAnalogInput() {
    }

    /** @return normalized 0..1 axis value, or null when the discrete path should be used. */
    public static Double axisValue(String controlName, boolean ignoreDeadzone) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.input == null || !isAnalogDriving(player)) {
            return null;
        }
        IActionBindingProvider bindings = ControlFlexApi.getActionBindingProvider();
        IInputProvider input = ControlFlexApi.getInputProvider();
        if (bindings == null || input == null || !input.isAnalogMovementEnabled()
                || !input.isConnected()) {
            return null;
        }
        IControllerState state = input.getControllerState();
        if (state == null) {
            return null;
        }
        return switch (controlName) {
            case "CAR_GAS", "AIRCRAFT_THROTTLE" ->
                    magnitude(VehicleControl.FORWARD, bindings, state);
            case "CAR_BRAKE", "AIRCRAFT_BRAKE" ->
                    magnitude(VehicleControl.BACKWARD, bindings, state);
            case "CAR_TURN", "AIRCRAFT_YAW" -> turnAxis(bindings, state);
            default -> null;
        };
    }

    /** True only while the analog input is actually deflected, not merely bound. */
    public static boolean isAnalogControl(String controlName) {
        Double value = axisValue(controlName, false);
        if (value == null) {
            return false;
        }
        return switch (controlName) {
            case "CAR_TURN", "AIRCRAFT_YAW" -> Math.abs(value - 0.5) > 0.001;
            default -> value > 0.001;
        };
    }

    private static boolean isAnalogDriving(LocalPlayer player) {
        IStateAdaptationProvider provider = ControlFlexApi.getStateAdaptationProvider();
        if (provider == null) {
            return false;
        }
        Entity vehicle = player.getVehicle();
        if (vehicle == null) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType());
        if (id == null) {
            return false;
        }
        IStateAdaptationInfo info = provider.getStateAdaptation(
                StateAdaptationType.DRIVING, id.toString());
        return info != null && info.getMoveMode() == StateMoveMode.ANALOG;
    }

    private static Double magnitude(VehicleControl control, IActionBindingProvider bindings,
                                    IControllerState state) {
        IActionBindingInfo info = bindings.getActiveBinding(control.actionId());
        if (info == null) {
            return null;
        }
        List<String> buttons = info.getButtons();
        if (buttons.isEmpty()) {
            return null;
        }
        // Shift modifiers come first; the action's own button is last.
        String button = buttons.get(buttons.size() - 1);
        if (!ANALOG_BUTTONS.contains(button)) {
            return null;
        }
        return (double) AnalogValues.magnitude(state, button);
    }

    /** CAR_TURN expects 0..1: 0.5 center, 1 full right, 0 full left. */
    private static Double turnAxis(IActionBindingProvider bindings, IControllerState state) {
        Double left = magnitude(VehicleControl.LEFT, bindings, state);
        Double right = magnitude(VehicleControl.RIGHT, bindings, state);
        if (left == null || right == null) {
            return null;
        }
        return (right - left + 1.0) / 2.0;
    }
}
