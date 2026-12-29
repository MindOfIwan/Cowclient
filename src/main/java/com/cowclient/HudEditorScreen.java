package com.cowclient;

import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;
import org.lwjgl.glfw.GLFW;

/** Drag CowClient's screen overlays wherever you want. Right click a box to reset it. */
public class HudEditorScreen extends class_437 {
	private static final String[] NAMES = { "Armor HUD", "Keystrokes", "ItemCounter", "TargetHUD" };
	private static final int[][] DEFAULTS = { { 0, 0 }, { 4, 0 }, { 4, 0 }, { 0, 0 } };
	private Module dragging;
	private int dragOffX, dragOffY;

	HudEditorScreen() { super(class_2561.method_43470("HUD Editor")); }

	private int[] boxSize(String name) {
		return switch (name) {
			case "Armor HUD" -> new int[] { 72, 18 };
			case "Keystrokes" -> new int[] { 64, 64 };
			case "ItemCounter" -> new int[] { 60, 76 };
			case "TargetHUD" -> new int[] { 120, 46 };
			default -> new int[] { 90, 60 };
		};
	}

	@Override
	public void method_25394(class_332 ctx, int mx, int my, float delta) {
		ctx.method_25294(0, 0, field_22789, field_22790, 0x80000000);
		ctx.method_25300(field_22793, "Drag boxes to move your HUD. Right click to reset. Right Shift to finish.", field_22789 / 2, 6, 0xFFFFFFFF);
		for (String name : NAMES) {
			Module m = CowClient.get(name);
			int[] size = boxSize(name);
			int[] d = DEFAULTS[java.util.List.of(NAMES).indexOf(name)];
			int[] p = defaultFor(name, d);
			int x = m.posX == Integer.MIN_VALUE ? p[0] : m.posX, y = m.posY == Integer.MIN_VALUE ? p[1] : m.posY;
			boolean right = x < 0; // negative = anchored from the right edge
			int px = right ? field_22789 + x - size[0] : x;
			ctx.method_25294(px, y, px + size[0], y + size[1], dragging == m ? 0x90FFFFFF : 0x6033333F);
			int ac = CowClient.accent();
			ctx.method_25294(px, y, px + size[0], y + 1, ac);
			ctx.method_25294(px, y + size[1] - 1, px + size[0], y + size[1], ac);
			ctx.method_25294(px, y, px + 1, y + size[1], ac);
			ctx.method_25294(px + size[0] - 1, y, px + size[0], y + size[1], ac);
			ctx.method_25300(field_22793, name, px + size[0] / 2, y + size[1] / 2 - 4, 0xFFFFFFFF);
		}
		super.method_25394(ctx, mx, my, delta);
	}

	private int[] defaultFor(String name, int[] d) { return d; }

	@Override
	public boolean method_25402(class_11909 click, boolean doubled) {
		for (String name : NAMES) {
			Module m = CowClient.get(name);
			int[] size = boxSize(name);
			int x = m.posX == Integer.MIN_VALUE ? 4 : m.posX, y = m.posY == Integer.MIN_VALUE ? 4 : m.posY;
			int px = x < 0 ? field_22789 + x - size[0] : x;
			if (click.comp_4798() >= px && click.comp_4798() < px + size[0] && click.comp_4799() >= y && click.comp_4799() < y + size[1]) {
				if (click.method_74245() == 1) { m.posX = Integer.MIN_VALUE; CowClient.save(); return true; }
				dragging = m;
				dragOffX = (int) click.comp_4798() - px;
				dragOffY = (int) click.comp_4799() - y;
				return true;
			}
		}
		return super.method_25402(click, doubled);
	}

	@Override
	public boolean method_25403(class_11909 click, double dx, double dy) {
		if (dragging == null) return super.method_25403(click, dx, dy);
		dragging.posX = (int) click.comp_4798() - dragOffX;
		dragging.posY = (int) click.comp_4799() - dragOffY;
		return true;
	}

	@Override
	public boolean method_25406(class_11909 click) {
		if (dragging != null) CowClient.save();
		dragging = null;
		return super.method_25406(click);
	}

	@Override
	public boolean method_25404(class_11908 input) {
		if (input.comp_4795() == GLFW.GLFW_KEY_RIGHT_SHIFT || input.comp_4795() == GLFW.GLFW_KEY_ESCAPE) { method_25419(); return true; }
		return super.method_25404(input);
	}

	@Override
	public boolean method_25421() { return false; }
}
