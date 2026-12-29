package com.cowclient;

import java.util.*;
import net.minecraft.class_1799;
import net.minecraft.class_2960;
import net.minecraft.class_7923;

public class Module {
	public enum Type { NUMBER, BOOL, COLOR }

	public static class Setting {
		public final String name;
		public final Type type;
		public final int min, max;
		public int value;

		Setting(String name, Type type, int value, int min, int max) {
			this.name = name; this.type = type; this.value = value; this.min = min; this.max = max;
		}
	}

	public final String name, tab, info;
	private final String icon;
	public final List<Setting> settings = new ArrayList<>();
	public final Set<String> mobs = new LinkedHashSet<>(); // empty = all mobs
	public final List<Integer> actions = new ArrayList<>(); // legacy Double Bind configuration
	public final List<Integer> binds = new ArrayList<>();
	final Set<Integer> bindsDown = new HashSet<>();
	public boolean on;
	public boolean hidden, actionBind;
	public int action = -1;
	public int key = -1, key2 = -1, key3 = -1; // -1 = no key
	boolean keyDown, key2Down, key3Down;
	public int posX = Integer.MIN_VALUE, posY; // MIN_VALUE = use the default spot

	Module(String name, String tab, String icon, String info) { this(name, tab, icon, info, false); }

	Module(String name, String tab, String icon, String info, boolean mobPicker) {
		this.name = name; this.tab = tab; this.icon = icon; this.info = info; this.mobPicker = mobPicker;
	}

	public final boolean mobPicker;

	Module number(String n, int value, int min, int max) { settings.add(new Setting(n, Type.NUMBER, value, min, max)); return this; }
	Module bool(String n, boolean value) { settings.add(new Setting(n, Type.BOOL, value ? 1 : 0, 0, 1)); return this; }
	Module color(String n, int rgb) { settings.add(new Setting(n, Type.COLOR, 0xFF000000 | rgb, 0, 255)); return this; }

	public int get(String n) {
		for (Setting s : settings) if (s.name.equals(n)) return s.value;
		throw new IllegalArgumentException(name + "." + n);
	}

	public int[] pos(int defaultX, int defaultY) {
		return posX == Integer.MIN_VALUE ? new int[] { defaultX, defaultY } : new int[] { posX, posY };
	}

	public class_1799 icon() {
		return new class_1799(class_7923.field_41178.method_63535(class_2960.method_60655("minecraft", icon)));
	}
}
