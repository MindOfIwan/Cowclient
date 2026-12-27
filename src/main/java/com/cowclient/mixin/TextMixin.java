package com.cowclient.mixin;

import com.cowclient.CowClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.font.TextVisitFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(TextVisitFactory.class)
public class TextMixin {
	@ModifyVariable(method = "visitFormatted(Ljava/lang/String;ILnet/minecraft/text/Style;Lnet/minecraft/text/Style;Lnet/minecraft/text/CharacterVisitor;)Z",
			at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private static String cowclient$protect(String text) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc == null || mc.getSession() == null || !CowClient.on("NameProtect")) return text;
		String real = mc.getSession().getUsername();
		return real.isEmpty() ? text : text.replace(real, CowClient.fakeName);
	}
}
