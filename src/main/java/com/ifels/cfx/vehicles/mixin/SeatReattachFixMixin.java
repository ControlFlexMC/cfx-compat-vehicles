package com.ifels.cfx.vehicles.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.List;

/**
 * IV keeps a dismountedRider latch across the client-side seat reload/remount
 * race. Once the rider is attached again, clear the latch before the tick can
 * count it down and discard a valid seat.
 */
@Mixin(targets = "mcinterface1182.BuilderEntityLinkedSeat", remap = false)
public class SeatReattachFixMixin {

    @Inject(method = "m_6075_", at = @At("HEAD"), remap = false, require = 0)
    private void cfx$clearReattachedLatch(CallbackInfo ci) {
        try {
            Field riderField = getClass().getDeclaredField("rider");
            riderField.setAccessible(true);
            if (riderField.get(this) == null) {
                return;
            }
            List<?> passengers = (List<?>) getClass().getMethod("m_20197_").invoke(this);
            if (passengers.isEmpty()) {
                return;
            }
            Field dismounted = getClass().getDeclaredField("dismountedRider");
            dismounted.setAccessible(true);
            dismounted.setBoolean(this, false);
            Field ticks = getClass().getDeclaredField("ticksWithoutRider");
            ticks.setAccessible(true);
            ticks.setInt(this, 0);
        } catch (Throwable ignored) {
            // Never change IV behavior if the target shape changes.
        }
    }
}
