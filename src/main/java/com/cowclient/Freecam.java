package com.cowclient;

import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_3532;
import net.minecraft.class_743;
import net.minecraft.class_744;

public class Freecam {
	public static class_243 pos;
	public static float yaw, pitch;
	private static long last;

	static void set(boolean on) {
		class_310 mc = class_310.method_1551();
		mc.field_1730 = !on;
		if (mc.field_1724 == null) { pos = null; return; }
		if (on) {
			pos = mc.field_1724.method_33571();
			yaw = mc.field_1724.method_36454();
			pitch = mc.field_1724.method_36455();
			mc.field_1724.field_3913 = new class_744();
			last = System.nanoTime();
		} else {
			pos = null;
			mc.field_1724.field_3913 = new class_743(mc.field_1690);
		}
	}

	static void tick() {
		class_310 mc = class_310.method_1551();
		// a respawn or dimension change makes a new player with normal input
		if (pos != null && mc.field_1724.field_3913 instanceof class_743) CowClient.toggle(CowClient.get("Freecam"));
	}

	public static void look(double dx, double dy) {
		yaw += (float) dx * 0.15f;
		pitch = class_3532.method_15363(pitch + (float) dy * 0.15f, -90f, 90f);
	}

	public static void move() {
		class_310 mc = class_310.method_1551();
		long now = System.nanoTime();
		double dt = Math.min((now - last) / 1e9, 0.1);
		last = now;
		if (pos == null || mc.field_1755 != null) return;
		var o = mc.field_1690;
		double f = (o.field_1894.method_1434() ? 1 : 0) - (o.field_1881.method_1434() ? 1 : 0);
		double s = (o.field_1913.method_1434() ? 1 : 0) - (o.field_1849.method_1434() ? 1 : 0);
		double u = (o.field_1903.method_1434() ? 1 : 0) - (o.field_1832.method_1434() ? 1 : 0);
		double speed = (o.field_1867.method_1434() ? 2.5 : 1) * CowClient.get("Freecam").get("Speed") * dt;
		double r = Math.toRadians(yaw);
		pos = pos.method_1031((-Math.sin(r) * f + Math.cos(r) * s) * speed, u * speed, (Math.cos(r) * f + Math.sin(r) * s) * speed);
	}
}
