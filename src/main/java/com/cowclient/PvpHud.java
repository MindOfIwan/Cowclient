package com.cowclient;

import java.util.ArrayDeque;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.hit.EntityHitResult;

/** TargetHUD, crosshair, hitmarker, keystrokes and item counter. */
class PvpHud {
	private static LivingEntity target;
	private static long seen;
	private static final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
	private static boolean leftDown, rightDown;

	static void render(DrawContext ctx, MinecraftClient mc) {
		int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
		long now = System.currentTimeMillis();
		var text = mc.textRenderer;

		if (CowClient.on("Crosshair") && mc.options.getPerspective().isFirstPerson() && mc.currentScreen == null)
			sprite(ctx, "crosshair" + CowClient.get("Crosshair").get("Style"), w / 2 - 7, h / 2 - 7, CowClient.get("Crosshair").get("Color"));
		if (CowClient.on("Hitmarker") && now - CowClient.lastHit < 200)
			sprite(ctx, "hitmarker", w / 2 - 7, h / 2 - 7, CowClient.get("Hitmarker").get("Color"));

		if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity living) {
			target = living;
			seen = now;
		}
		if (CowClient.on("TargetHUD") && target != null && target.isAlive() && now - seen < 3000) {
			int[] pos = CowClient.get("TargetHUD").pos(w / 2 + 20, h / 2 + 14);
			int x = pos[0], y = pos[1];
			ctx.fill(x, y, x + 120, y + 46, 0xC0101014);
			ctx.fill(x, y, x + 2, y + 46, CowClient.accent());
			ctx.drawText(text, target.getName(), x + 7, y + 4, 0xFFFFFFFF, true);
			float hp = Math.min(1f, target.getHealth() / target.getMaxHealth());
			ctx.fill(x + 7, y + 15, x + 113, y + 20, 0xFF33333D);
			ctx.fill(x + 7, y + 15, x + 7 + (int) (106 * hp), y + 20, 0xFF000000 | java.awt.Color.HSBtoRGB(hp / 3f, 0.8f, 1f));
			EquipmentSlot[] slots = { EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND };
			for (int i = 0; i < slots.length; i++) ctx.drawItem(target.getEquippedStack(slots[i]), x + 7 + i * 18, y + 25);
		}

		if (CowClient.on("ItemCounter")) {
			Item[] items = { Items.TOTEM_OF_UNDYING, Items.ENDER_PEARL, Items.GOLDEN_APPLE, Items.END_CRYSTAL };
			int[] pos = CowClient.get("ItemCounter").pos(4, h / 2 - 40);
			int itemX = pos[0], y = pos[1];
			for (Item item : items) {
				int count = 0;
				for (int i = 0; i < mc.player.getInventory().size(); i++) {
					ItemStack s = mc.player.getInventory().getStack(i);
					if (s.isOf(item)) count += s.getCount();
				}
				ctx.drawItem(new ItemStack(item), itemX, y);
				ctx.drawText(text, "x" + count, itemX + 19, y + 5, count == 0 ? 0xFFFF5555 : 0xFFFFFFFF, true);
				y += 19;
			}
		}

		boolean l = mc.options.attackKey.isPressed(), r = mc.options.useKey.isPressed();
		if (l && !leftDown) left.add(now);
		if (r && !rightDown) right.add(now);
		leftDown = l; rightDown = r;
		while (!left.isEmpty() && now - left.peek() > 1000) left.poll();
		while (!right.isEmpty() && now - right.peek() > 1000) right.poll();

		if (CowClient.on("Keystrokes")) {
			int[] pos = CowClient.get("Keystrokes").pos(4, h - 80);
			int x = pos[0], y = pos[1];
			key(ctx, mc, x + 22, y, 20, "W", mc.options.forwardKey.isPressed());
			key(ctx, mc, x, y + 22, 20, "A", mc.options.leftKey.isPressed());
			key(ctx, mc, x + 22, y + 22, 20, "S", mc.options.backKey.isPressed());
			key(ctx, mc, x + 44, y + 22, 20, "D", mc.options.rightKey.isPressed());
			key(ctx, mc, x, y + 44, 31, left.size() + " L", l);
			key(ctx, mc, x + 33, y + 44, 31, right.size() + " R", r);
		}
	}

	private static void key(DrawContext ctx, MinecraftClient mc, int x, int y, int w, String label, boolean down) {
		ctx.fill(x, y, x + w, y + 20, down ? CowClient.accent() : 0x90000000);
		ctx.drawCenteredTextWithShadow(mc.textRenderer, label, x + w / 2, y + 6, 0xFFFFFFFF);
	}

	private static void sprite(DrawContext ctx, String name, int x, int y, int color) {
		ctx.drawTexture(RenderPipelines.GUI_TEXTURED, Identifier.of("cowclient", "textures/" + name + ".png"), x, y, 0, 0, 15, 15, 15, 15, color);
	}
}
