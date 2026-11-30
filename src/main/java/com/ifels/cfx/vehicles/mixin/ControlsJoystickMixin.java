package com.ifels.cfx.vehicles.mixin;

import com.ifels.cfx.vehicles.VehicleAnalogInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Feeds ControlFlex analog values into IV's joystick control path. */
@Mixin(targets = "minecrafttransportsimulator.systems.ControlSystem$ControlsJoystick",
        remap = false)
public class ControlsJoystickMixin {

    @Inject(method = "isJoystickActive", at = @At("RETURN"),
            cancellable = true, remap = false, require = 0)
    private void cfx$analogJoystickActive(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && VehicleAnalogInput.isAnalogControl(cfx$controlName())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getAxisState(Z)D", at = @At("HEAD"),
            cancellable = true, remap = false, require = 0)
    private void cfx$analogJoystickAxis(boolean ignoreDeadzone,
                                        CallbackInfoReturnable<Double> cir) {
        Double value = VehicleAnalogInput.axisValue(cfx$controlName(), ignoreDeadzone);
        if (value != null) {
            cir.setReturnValue(value);
        }
    }

    @Unique
    private String cfx$controlName() {
        return ((Enum<?>) (Object) this).name();
    }
}
