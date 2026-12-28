package com.cowclient.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MinecraftClient.class)
public interface ClientAccessor {
	@Accessor("attackCooldown") void cowclient$setAttackCooldown(int ticks);
	@Accessor("itemUseCooldown") void cowclient$setItemUseCooldown(int ticks);
}
