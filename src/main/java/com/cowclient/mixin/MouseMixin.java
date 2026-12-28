package com.cowclient.mixin;

import com.cowclient.CowClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public abstract class MouseMixin {
	@Inject(method = "onMouseScroll", at = @At("TAIL"))
	private void cowclient$onMouseScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
		CowClient.setWheelDelta(vertical);
	}
}
