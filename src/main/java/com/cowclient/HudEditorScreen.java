package com.cowclient;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Drag CowClient's screen overlays wherever you want. Right click a box to reset it. */
public class HudEditorScreen extends Screen {
	private static final String[] NAMES = { "Armor HUD", "Keystrokes", "ItemCounter", "TargetHUD" };
	private static final int[][] DEFAULTS = { { 0, 0 }, { 4, 0 }, { 4, 0 }, { 0, 0 } };
	private Module dragging;
	private int dragOffX, dragOffY;

	HudEditorScreen() { super(Text.literal("HUD Editor")); }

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
	public void render(DrawContext ctx, int mx, int my, float delta) {
		ctx.fill(0, 0, width, height, 0x80000000);
		ctx.drawCenteredTextWithShadow(textRenderer, "Drag boxes to move your HUD. Right click to reset. Right Shift to finish.", width / 2, 6, 0xFFFFFFFF);
		for (String name : NAMES) {
			Module m = CowClient.get(name);
			int[] size = boxSize(name);
			int[] d = DEFAULTS[java.util.List.of(NAMES).indexOf(name)];
			int[] p = defaultFor(name, d);
			int x = m.posX == Integer.MIN_VALUE ? p[0] : m.posX, y = m.posY == Integer.MIN_VALUE ? p[1] : m.posY;
			boolean right = x < 0; // negative = anchored from the right edge
			int px = right ? width + x - size[0] : x;
			ctx.fill(px, y, px + size[0], y + size[1], dragging == m ? 0x90FFFFFF : 0x6033333F);
			int border = CowClient.accent();
			ctx.fill(px, y, px + size[0], y + 1, border);
			ctx.fill(px, y + size[1] - 1, px + size[0], y + size[1], border);
			ctx.fill(px, y, px + 1, y + size[1], border);
			ctx.fill(px + size[0] - 1, y, px + size[0], y + size[1], border);
			ctx.drawCenteredTextWithShadow(textRenderer, name, px + size[0] / 2, y + size[1] / 2 - 4, 0xFFFFFFFF);
		}
		super.render(ctx, mx, my, delta);
	}

	private int[] defaultFor(String name, int[] d) { return d; }

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		for (String name : NAMES) {
			Module m = CowClient.get(name);
			int[] size = boxSize(name);
			int x = m.posX == Integer.MIN_VALUE ? 4 : m.posX, y = m.posY == Integer.MIN_VALUE ? 4 : m.posY;
			int px = x < 0 ? width + x - size[0] : x;
			if (click.x() >= px && click.x() < px + size[0] && click.y() >= y && click.y() < y + size[1]) {
				if (click.button() == 1) { m.posX = Integer.MIN_VALUE; CowClient.save(); return true; }
				dragging = m;
				dragOffX = (int) click.x() - px;
				dragOffY = (int) click.y() - y;
				return true;
			}
		}
		return super.mouseClicked(click, doubled);
	}

	@Override
	public boolean mouseDragged(Click click, double dx, double dy) {
		if (dragging == null) return super.mouseDragged(click, dx, dy);
		dragging.posX = (int) click.x() - dragOffX;
		dragging.posY = (int) click.y() - dragOffY;
		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (dragging != null) CowClient.save();
		dragging = null;
		return super.mouseReleased(click);
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT || input.key() == GLFW.GLFW_KEY_ESCAPE) { close(); return true; }
		return super.keyPressed(input);
	}

	@Override
	public boolean shouldPause() { return false; }
}
