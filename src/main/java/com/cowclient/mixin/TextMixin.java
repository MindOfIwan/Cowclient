package com.cowclient.mixin;

import com.cowclient.CowClient;
import net.minecraft.class_310;
import net.minecraft.class_5223;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(class_5223.class)
public class TextMixin {
	@ModifyVariable(method = "visitFormatted(Ljava/lang/String;ILnet/minecraft/text/Style;Lnet/minecraft/text/Style;Lnet/minecraft/text/CharacterVisitor;)Z",
			at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private static String cowclient$protect(String text) {
		class_310 mc = class_310.method_1551();
		if (mc == null || mc.method_1548() == null || !CowClient.on("NameProtect")) return text;
		String real = mc.method_1548().method_1676();
		return real.isEmpty() ? text : text.replace(real, CowClient.fakeName);
	}
}
