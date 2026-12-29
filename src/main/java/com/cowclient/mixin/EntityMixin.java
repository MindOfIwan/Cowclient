package com.cowclient.mixin;

import com.cowclient.Freecam;
import net.minecraft.class_1297;
import net.minecraft.class_310;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(class_1297.class)
public class EntityMixin {
	@Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
	private void cowclient$look(double dx, double dy, CallbackInfo ci) {
		if (Freecam.pos != null && (Object) this == class_310.method_1551().field_1724) {
			Freecam.look(dx, dy);
			ci.cancel();
		}
	}
}
