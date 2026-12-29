package com.cowclient.mixin;

import com.cowclient.CowClient;
import net.minecraft.class_310;
import net.minecraft.class_3675;
import net.minecraft.class_4184;
import net.minecraft.class_757;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(class_757.class)
public class GameRendererMixin {
	// view bobbing shakes the world but not the overlay, so switch it off while boxes are shown
	@Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
	private void cowclient$bob(CallbackInfo ci) {
		if (CowClient.on("ESP") || CowClient.on("PlayerESP") || CowClient.on("ItemESP") || CowClient.on("StorageESP")
				|| CowClient.on("BlockESP") || CowClient.on("Nametags") || CowClient.on("Tracers")) ci.cancel();
	}

	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void cowclient$fov(class_4184 camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
		if (!changingFov) return; // that call is for the hand
		class_310 mc = class_310.method_1551();
		float fov = cir.getReturnValueF();
		if (CowClient.on("Zoom") && mc.field_1755 == null && CowClient.get("Zoom").key >= 0
				&& class_3675.method_15987(mc.method_22683(), CowClient.get("Zoom").key)) {
			fov /= CowClient.get("Zoom").get("Amount");
			cir.setReturnValue(fov);
		}
	}
}
