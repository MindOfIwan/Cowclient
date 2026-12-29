package com.cowclient;

import java.util.ArrayDeque;
import net.minecraft.class_10799;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_3966;

/** TargetHUD, crosshair, hitmarker, keystrokes and item counter. */
class PvpHud {
	private static class_1309 target;
	private static long seen;
	private static final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
	private static boolean leftDown, rightDown;

	static void render(class_332 ctx, class_310 mc) {
		int w = ctx.method_51421(), h = ctx.method_51443();
		long now = System.currentTimeMillis();
		var text = mc.field_1772;

		if (CowClient.on("Crosshair") && mc.field_1690.method_31044().method_31034() && mc.field_1755 == null)
			sprite(ctx, "crosshair" + CowClient.get("Crosshair").get("Style"), w / 2 - 7, h / 2 - 7, CowClient.get("Crosshair").get("Color"));
		if (CowClient.on("Hitmarker") && now - CowClient.lastHit < 200)
			sprite(ctx, "hitmarker", w / 2 - 7, h / 2 - 7, CowClient.get("Hitmarker").get("Color"));

		if (mc.field_1765 instanceof class_3966 hit && hit.method_17782() instanceof class_1309 living) {
			target = living;
			seen = now;
		}
		if (CowClient.on("TargetHUD") && target != null && target.method_5805() && now - seen < 3000) {
			int[] pos = CowClient.get("TargetHUD").pos(w / 2 + 20, h / 2 + 14);
			int x = pos[0], y = pos[1];
			ctx.method_25294(x, y, x + 120, y + 46, 0xC0101014);
			ctx.method_25294(x, y, x + 2, y + 46, CowClient.accent());
			ctx.method_51439(text, target.method_5477(), x + 7, y + 4, 0xFFFFFFFF, true);
			float hp = Math.min(1f, target.method_6032() / target.method_6063());
			ctx.method_25294(x + 7, y + 15, x + 113, y + 20, 0xFF33333D);
			ctx.method_25294(x + 7, y + 15, x + 7 + (int) (106 * hp), y + 20, 0xFF000000 | java.awt.Color.HSBtoRGB(hp / 3f, 0.8f, 1f));
			class_1304[] slots = { class_1304.field_6173, class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166, class_1304.field_6171 };
			for (int i = 0; i < slots.length; i++) ctx.method_51427(target.method_6118(slots[i]), x + 7 + i * 18, y + 25);
		}

		if (CowClient.on("ItemCounter")) {
			class_1792[] items = { class_1802.field_8288, class_1802.field_8634, class_1802.field_8463, class_1802.field_8301 };
			int[] pos = CowClient.get("ItemCounter").pos(4, h / 2 - 40);
			int itemX = pos[0], y = pos[1];
			for (class_1792 item : items) {
				int count = 0;
				for (int i = 0; i < mc.field_1724.method_31548().method_5439(); i++) {
					class_1799 s = mc.field_1724.method_31548().method_5438(i);
					if (s.method_31574(item)) count += s.method_7947();
				}
				ctx.method_51427(new class_1799(item), itemX, y);
				ctx.method_51433(text, "x" + count, itemX + 19, y + 5, count == 0 ? 0xFFFF5555 : 0xFFFFFFFF, true);
				y += 19;
			}
		}

		boolean l = mc.field_1690.field_1886.method_1434(), r = mc.field_1690.field_1904.method_1434();
		if (l && !leftDown) left.add(now);
		if (r && !rightDown) right.add(now);
		leftDown = l; rightDown = r;
		while (!left.isEmpty() && now - left.peek() > 1000) left.poll();
		while (!right.isEmpty() && now - right.peek() > 1000) right.poll();

		if (CowClient.on("Keystrokes")) {
			int[] pos = CowClient.get("Keystrokes").pos(4, h - 80);
			int x = pos[0], y = pos[1];
			key(ctx, mc, x + 22, y, 20, "W", mc.field_1690.field_1894.method_1434());
			key(ctx, mc, x, y + 22, 20, "A", mc.field_1690.field_1913.method_1434());
			key(ctx, mc, x + 22, y + 22, 20, "S", mc.field_1690.field_1881.method_1434());
			key(ctx, mc, x + 44, y + 22, 20, "D", mc.field_1690.field_1849.method_1434());
			key(ctx, mc, x, y + 44, 31, left.size() + " L", l);
			key(ctx, mc, x + 33, y + 44, 31, right.size() + " R", r);
		}
	}

	private static void key(class_332 ctx, class_310 mc, int x, int y, int w, String label, boolean down) {
		ctx.method_25294(x, y, x + w, y + 20, down ? CowClient.accent() : 0x90000000);
		ctx.method_25300(mc.field_1772, label, x + w / 2, y + 6, 0xFFFFFFFF);
	}

	private static void sprite(class_332 ctx, String name, int x, int y, int color) {
		ctx.method_25291(class_10799.field_56883, class_2960.method_60655("cowclient", "textures/" + name + ".png"), x, y, 0, 0, 15, 15, 15, 15, color);
	}
}
