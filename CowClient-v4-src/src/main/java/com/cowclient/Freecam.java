package com.cowclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class Freecam {
	public static Vec3d pos;
	public static float yaw, pitch;
	private static long last;

	static void set(boolean on) {
		MinecraftClient mc = MinecraftClient.getInstance();
		mc.chunkCullingEnabled = !on;
		if (mc.player == null) { pos = null; return; }
		if (on) {
			pos = mc.player.getEyePos();
			yaw = mc.player.getYaw();
			pitch = mc.player.getPitch();
			mc.player.input = new Input();
			last = System.nanoTime();
		} else {
			pos = null;
			mc.player.input = new KeyboardInput(mc.options);
		}
	}

	static void tick() {
		MinecraftClient mc = MinecraftClient.getInstance();
		// a respawn or dimension change makes a new player with normal input
		if (pos != null && mc.player.input instanceof KeyboardInput) CowClient.toggle(CowClient.get("Freecam"));
	}

	public static void look(double dx, double dy) {
		yaw += (float) dx * 0.15f;
		pitch = MathHelper.clamp(pitch + (float) dy * 0.15f, -90f, 90f);
	}

	public static void move() {
		MinecraftClient mc = MinecraftClient.getInstance();
		long now = System.nanoTime();
		double dt = Math.min((now - last) / 1e9, 0.1);
		last = now;
		if (pos == null || mc.currentScreen != null) return;
		var o = mc.options;
		double f = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
		double s = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
		double u = (o.jumpKey.isPressed() ? 1 : 0) - (o.sneakKey.isPressed() ? 1 : 0);
		double speed = (o.sprintKey.isPressed() ? 2.5 : 1) * CowClient.get("Freecam").get("Speed") * dt;
		double r = Math.toRadians(yaw);
		pos = pos.add((-Math.sin(r) * f + Math.cos(r) * s) * speed, u * speed, (Math.cos(r) * f + Math.sin(r) * s) * speed);
	}
}
