package com.cowclient.mixin;

import com.cowclient.CowClient;
import net.minecraft.class_312;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(class_312.class)
public abstract class MouseMixin {
	@Inject(method = "onMouseScroll", at = @At("TAIL"))
	private void cowclient$onMouseScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
		CowClient.setWheelDelta(vertical);
	}
}
