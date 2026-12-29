package com.cowclient.mixin;

import com.cowclient.CowClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	// view bobbing shakes the world but not the overlay, so switch it off while boxes are shown
	@Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
	private void cowclient$bob(CallbackInfo ci) {
		if (CowClient.on("ESP") || CowClient.on("PlayerESP") || CowClient.on("ItemESP") || CowClient.on("StorageESP")
				|| CowClient.on("BlockESP") || CowClient.on("Nametags") || CowClient.on("Tracers")) ci.cancel();
	}

	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void cowclient$fov(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
		if (!changingFov) return; // that call is for the hand
		MinecraftClient mc = MinecraftClient.getInstance();
		float fov = cir.getReturnValueF();
		if (CowClient.on("Zoom") && mc.currentScreen == null && CowClient.get("Zoom").key >= 0
				&& InputUtil.isKeyPressed(mc.getWindow(), CowClient.get("Zoom").key)) {
			fov /= CowClient.get("Zoom").get("Amount");
			cir.setReturnValue(fov);
		}
	}
}
