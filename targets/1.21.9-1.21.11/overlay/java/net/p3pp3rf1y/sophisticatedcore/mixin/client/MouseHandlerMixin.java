package net.p3pp3rf1y.sophisticatedcore.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.world.InteractionResult;
import net.p3pp3rf1y.sophisticatedcore.event.client.ClientRawInputEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fires the raw mouse scroll event with the sensitivity-scaled deltas.
 * <p>
 * The scaled deltas are recomputed from the method arguments here because this version keeps them in
 * plain locals rather than a field the hook could target.
 */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getOverlay()Lnet/minecraft/client/gui/screens/Overlay;", shift = At.Shift.BEFORE), cancellable = true)
    private void sophisticatedCore$onScroll(long handle, double xOffset, double yOffset, CallbackInfo ci) {
        if (handle == this.minecraft.getWindow().handle()) {
            boolean discrete = minecraft.options.discreteMouseScroll().get();
            double sensitivity = minecraft.options.mouseWheelSensitivity().get();
            double deltaX = (discrete ? Math.signum(xOffset) : xOffset) * sensitivity;
            double deltaY = (discrete ? Math.signum(yOffset) : yOffset) * sensitivity;
            var result = ClientRawInputEvent.MOUSE_SCROLLED.invoker().mouseScrolled(minecraft, deltaX, deltaY);
            if (result != InteractionResult.PASS)
                ci.cancel();
        }
    }
}
