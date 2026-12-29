package com.cowclient.mixin;

import net.minecraft.class_310;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(class_310.class)
public interface ClientAccessor {
	@Accessor("attackCooldown") void cowclient$setAttackCooldown(int ticks);
	@Accessor("itemUseCooldown") void cowclient$setItemUseCooldown(int ticks);
}
