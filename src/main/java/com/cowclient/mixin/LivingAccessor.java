package com.cowclient.mixin;

import net.minecraft.class_1309;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(class_1309.class)
public interface LivingAccessor {
	@Accessor("jumpingCooldown") void cowclient$setJumpingCooldown(int ticks);
}
