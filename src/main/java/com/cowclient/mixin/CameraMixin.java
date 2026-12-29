package com.cowclient.mixin;

import com.cowclient.Freecam;
import com.cowclient.Hud;
import net.minecraft.class_243;
import net.minecraft.class_4184;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(class_4184.class)
public abstract class CameraMixin {
	@Shadow private class_243 pos;
	@Shadow private float yaw;
	@Shadow private float pitch;
	@Shadow private boolean thirdPerson;
	@Shadow protected abstract void setPos(double x, double y, double z);
	@Shadow protected abstract void setRotation(float yaw, float pitch);

	@Inject(method = "update", at = @At("TAIL"))
	private void cowclient$update(CallbackInfo ci) {
		if (Freecam.pos != null) {
			Freecam.move();
			setRotation(Freecam.yaw, Freecam.pitch);
			setPos(Freecam.pos.field_1352, Freecam.pos.field_1351, Freecam.pos.field_1350);
			thirdPerson = true; // draws your own body
		}
		Hud.camPos = pos;
		Hud.camYaw = yaw;
		Hud.camPitch = pitch;
	}
}
