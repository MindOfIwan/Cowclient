package com.cowclient.mixin;

import com.cowclient.Freecam;
import net.minecraft.entity.Entity;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class EntityMixin {
	@Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
	private void cowclient$look(double dx, double dy, CallbackInfo ci) {
		if (Freecam.pos != null && (Object) this == MinecraftClient.getInstance().player) {
			Freecam.look(dx, dy);
			ci.cancel();
		}
	}
}
