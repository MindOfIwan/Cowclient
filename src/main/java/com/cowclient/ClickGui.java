package com.cowclient;

import java.util.*;
import net.minecraft.class_10799;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_1799;
import net.minecraft.class_2248;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_332;
import net.minecraft.class_342;
import net.minecraft.class_3675;
import net.minecraft.class_437;
import net.minecraft.class_7923;
import org.lwjgl.glfw.GLFW;

public class ClickGui extends class_437 {
	private static final String[] TABS = { "Combat", "ESP", "Visuals", "Player", "Optimize", "Binds", "Blocks", "Friends" };
	private static final String[] ICONS = { "iron_sword", "ender_eye", "painting", "leather_boots", "end_crystal", "tripwire_hook", "grass_block", "cake" };
	private static final class_2960 COW = class_2960.method_60655("cowclient", "textures/cow.png");
	private static final int W = 400, H = 252, SIDE = 92;
	private static String friendName = "";
	private static String tab = "Combat", search = "";
	private int left, top, scroll;

	// settings page: either a module or a block id is open
	private Module editing;
	private String editingBlock;
	private Module.Setting expanded;
	private boolean binding;
	private boolean actionBinding;
	private int actionBindingIndex = -1;
	private Row dragging;

	private record Row(String label, String value, float fill, int swatch, java.util.function.Consumer<Float> click, boolean slider) { }

	private boolean inSettings() { return editing != null || editingBlock != null; }

	private void open(Module m, String block) {
		editing = m; editingBlock = block; expanded = null; binding = false; actionBinding = false; actionBindingIndex = -1; scroll = 0;
		method_41843();
	}

	private List<Row> rows() {
		List<Row> rows = new ArrayList<>();
		if (editingBlock != null) {
			channels(rows, CowClient.blockColor(editingBlock), c -> CowClient.BLOCK_COLORS.put(editingBlock, c));
			rows.add(new Row("Use the block's own color", "", -1, 0, f -> CowClient.BLOCK_COLORS.remove(editingBlock), false));
			return rows;
		}
		if (editing.actionBind) {
			for (int i = 0; i < editing.binds.size(); i++) {
				String value = actionBinding && actionBindingIndex == i
						? "press a key or click" : CowClient.bindingName(editing.binds.get(i));
				rows.add(new Row("Key " + (i + 1), value, -1, 0, f -> { }, false));
			}
			rows.add(new Row("+ Add keybind", actionBinding && actionBindingIndex == -1
					? "press a key or click" : "click to add", -1, 0, f -> { }, false));
			return rows;
		}
		String key = editing.key < 0 ? "none" : class_3675.class_307.field_1668.method_1447(editing.key).method_27445().getString();
		rows.add(new Row(editing.name.equals("Zoom") ? "Hold key" : "Toggle key", binding ? "press a key (Del = none)" : key, -1, 0, f -> binding = true, false));
		for (Module.Setting s : editing.settings) {
			switch (s.type) {
				case BOOL -> rows.add(new Row(s.name, s.value == 1 ? "ON" : "OFF", -1, 0, f -> s.value = 1 - s.value, false));
				case NUMBER -> rows.add(new Row(s.name, String.valueOf(s.value), (s.value - s.min) / (float) (s.max - s.min), 0,
						f -> s.value = s.min + Math.round(f * (s.max - s.min)), true));
				case COLOR -> {
					rows.add(new Row(s.name, expanded == s ? "close" : "edit", -1, s.value, f -> expanded = expanded == s ? null : s, false));
					if (expanded == s) channels(rows, s.value, c -> s.value = c);
				}
			}
		}
		return rows;
	}

	private void channels(List<Row> rows, int color, java.util.function.IntConsumer set) {
		String[] names = { "   Red", "   Green", "   Blue" };
		for (int i = 0; i < 3; i++) {
			int shift = 16 - i * 8, v = (color >> shift) & 255;
			rows.add(new Row(names[i], String.valueOf(v), v / 255f, color,
					f -> set.accept((color & ~(255 << shift)) | (Math.round(f * 255) << shift)), true));
		}
	}

	private void apply(Row row, double mx) {
		row.click.accept((float) Math.max(0, Math.min(1, (mx - left - SIDE - 8) / (W - SIDE - 18))));
		CowClient.save();
	}

	@Override
	public boolean method_25403(class_11909 click, double dx, double dy) {
		if (dragging == null) return super.method_25403(click, dx, dy);
		apply(dragging, click.comp_4798());
		// rebuild so the next color channel change starts from the new color
		for (Row r : rows()) if (r.label.equals(dragging.label)) dragging = r;
		return true;
	}

	@Override
	public boolean method_25406(class_11909 click) {
		dragging = null;
		return super.method_25406(click);
	}

	ClickGui() { super(class_2561.method_43470("CowClient")); }

	@Override
	protected void method_25426() {
		left = (field_22789 - W) / 2;
		top = (field_22790 - H) / 2;
		if (!inSettings() && tab.equals("Blocks")) field(left + SIDE + 6, top + 32, W - SIDE - 14, search, "Search all blocks...", t -> { search = t; scroll = 0; });
		if (!inSettings() && tab.equals("Friends")) field(left + SIDE + 6, top + 32, W - SIDE - 14, friendName, "Type a name, press Enter", t -> friendName = t);
		if (editing != null && editing.name.equals("NameProtect")) field(left + SIDE + 6, top + H - 24, W - SIDE - 14, CowClient.fakeName, "Fake name", t -> { CowClient.fakeName = t; CowClient.save(); });
	}

	private void field(int x, int y, int w, String value, String hint, java.util.function.Consumer<String> change) {
		class_342 f = new class_342(field_22793, x, y, w, 16, class_2561.method_43470(hint));
		f.method_1880(32);
		f.method_1852(value);
		f.method_47404(class_2561.method_43470(hint));
		f.method_1863(change);
		method_37063(f);
	}

	private List<class_2248> matches() {
		String q = search.toLowerCase(Locale.ROOT).trim().replace(' ', '_');
		return class_7923.field_41175.method_10220()
				.filter(b -> !b.method_9564().method_26215() && class_7923.field_41175.method_10221(b).toString().contains(q))
				.sorted(Comparator.comparing((class_2248 b) -> !CowClient.BLOCKS.contains(class_7923.field_41175.method_10221(b).toString())))
				.toList();
	}

	private List<Module> modules() {
		return CowClient.MODULES.stream().filter(m -> m.tab.equals(tab) && !m.hidden).toList();
	}

	@Override
	public void method_25420(class_332 ctx, int mx, int my, float delta) {
		ctx.method_25296(0, 0, field_22789, field_22790, 0x90000000, 0xC0100818);
		round(ctx, left - 1, top - 1, W + 2, H + 2, CowClient.accent());
		round(ctx, left, top, W, H, 0xFA121217);
		ctx.method_25294(left, top + 1, left + SIDE, top + H - 1, 0xFF191920);
		ctx.method_25290(class_10799.field_56883, COW, left + 1, top + 1, 0, 0, SIDE - 1, 24, 320, 24);
		round(ctx, left + 10, top + 6, 72, 15, 0xF0121217);
		ctx.method_25300(field_22793, "CowClient", left + 46, top + 10, CowClient.accent());
	}

	private static void round(class_332 ctx, int x, int y, int w, int h, int color) {
		ctx.method_25294(x + 2, y, x + w - 2, y + 1, color);
		ctx.method_25294(x + 1, y + 1, x + w - 1, y + 2, color);
		ctx.method_25294(x, y + 2, x + w, y + h - 2, color);
		ctx.method_25294(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
		ctx.method_25294(x + 2, y + h - 1, x + w - 2, y + h, color);
	}

	private class_1799 item(String id) {
		return new class_1799(class_7923.field_41178.method_63535(class_2960.method_60655("minecraft", id)));
	}

	/** Saved friends first, then players near you. */
	private List<String> people() {
		List<String> names = new ArrayList<>(CowClient.FRIENDS);
		if (field_22787.field_1687 != null) for (var p : field_22787.field_1687.method_18456()) {
			String n = p.method_5477().getString();
			if (p != field_22787.field_1724 && !CowClient.isFriend(n)) names.add(n);
		}
		return names;
	}

	private int cardX(int i) { return left + SIDE + 6 + (i % 2) * 151; }
	private int cardY(int i) { return top + 30 + (i / 2) * 31; }
	private int listTop() { return top + 54; }

	@Override
	public void method_25394(class_332 ctx, int mx, int my, float delta) {
		for (int i = 0; i < TABS.length; i++) {
			int y = top + 30 + i * 31;
			boolean active = TABS[i].equals(tab);
			boolean hover = mx >= left && mx < left + SIDE && my >= y && my < y + 28;
			if (active || hover) round(ctx, left + 4, y, SIDE - 8, 28, active ? 0xFF2E2E3A : 0xFF23232C);
			if (active) ctx.method_25294(left + 4, y + 5, left + 6, y + 23, CowClient.accent());
			ctx.method_51427(item(ICONS[i]), left + 10, y + 6);
			ctx.method_51433(field_22793, TABS[i], left + 31, y + 10, active ? 0xFFFFFFFF : 0xFF9999A5, false);
		}
		if (inSettings()) {
			renderSettings(ctx);
			super.method_25394(ctx, mx, my, delta);
			return;
		}
		ctx.method_51433(field_22793, tab, left + SIDE + 8, top + 11, 0xFFFFFFFF, true);
		ctx.method_51433(field_22793, "Right click = settings", left + W - 120, top + 11, 0xFF666670, false);
		String tip = null;
		if (tab.equals("Blocks")) {
			List<class_2248> list = matches();
			for (int i = 0; i < 9 && scroll + i < list.size(); i++) {
				class_2248 b = list.get(scroll + i);
				String id = class_7923.field_41175.method_10221(b).toString();
				int y = listTop() + i * 21;
				boolean picked = CowClient.BLOCKS.contains(id);
				round(ctx, left + SIDE + 6, y, W - SIDE - 14, 19, picked ? 0xFF28402C : 0xFF202029);
				ctx.method_51427(new class_1799(b.method_8389()), left + SIDE + 10, y + 1);
				ctx.method_51439(field_22793, b.method_9518(), left + SIDE + 32, y + 5, 0xFFFFFFFF, false);
				if (picked) ctx.method_25294(left + W - 26, y + 4, left + W - 15, y + 15, CowClient.blockColor(id));
			}
		} else if (tab.equals("Friends")) {
			List<String> list = people();
			for (int i = 0; i < 9 && scroll + i < list.size(); i++) {
				String n = list.get(scroll + i);
				int y = listTop() + i * 21;
				boolean friend = CowClient.isFriend(n);
				round(ctx, left + SIDE + 6, y, W - SIDE - 14, 19, friend ? 0xFF28402C : 0xFF202029);
				ctx.method_51427(item(friend ? "cake" : "player_head"), left + SIDE + 10, y + 1);
				ctx.method_51433(field_22793, n, left + SIDE + 32, y + 5, 0xFFFFFFFF, false);
				ctx.method_51433(field_22793, friend ? "remove" : "add", left + W - 50, y + 5, 0xFFAAAAB5, false);
			}
		} else {
			List<Module> list = modules();
			for (int i = 0; i < list.size(); i++) {
				Module m = list.get(i);
				int x = cardX(i), y = cardY(i);
				boolean hover = mx >= x && mx < x + 147 && my >= y && my < y + 28;
				boolean active = m.actionBind ? !m.binds.isEmpty() : m.on;
				round(ctx, x, y, 147, 28, active ? 0xFF33333F : hover ? 0xFF282831 : 0xFF202029);
				ctx.method_25294(x, y + 5, x + 2, y + 23, active ? CowClient.accent() : 0xFF44444C);
				ctx.method_51427(m.icon(), x + 7, y + 6);
				ctx.method_51433(field_22793, field_22793.method_27523(m.name, 92), x + 27, y + 10, active ? 0xFFFFFFFF : 0xFF9999A5, true);
				round(ctx, x + 123, y + 9, 19, 10, active ? CowClient.accent() : 0xFF0D0D11);
				round(ctx, x + (active ? 133 : 124), y + 10, 8, 8, 0xFFFFFFFF);
				if (hover) tip = m.info;
			}
		}
		super.method_25394(ctx, mx, my, delta);
		if (tip != null) ctx.method_51438(field_22793, class_2561.method_43470(tip), mx, my);
	}

	private List<net.minecraft.class_1299<?>> mobTypes() {
		return net.minecraft.class_7923.field_41177.method_10220()
				.filter(t -> net.minecraft.class_1308.class.isAssignableFrom(t.method_31794()))
				.sorted(Comparator.comparing(t -> net.minecraft.class_7923.field_41177.method_10221(t).method_12832()))
				.toList();
	}

	private void renderSettings(class_332 ctx) {
		if (editing != null && editing.mobPicker) {
			ctx.method_51433(field_22793, "< Back", left + SIDE + 8, top + 11, 0xFFAAAAAA, false);
			ctx.method_25300(field_22793, "Mobs to show (none picked = all)", left + SIDE + (W - SIDE) / 2, top + 11, CowClient.accent());
			var list = mobTypes();
			for (int i = 0; i < visible() && scroll + i < list.size(); i++) {
				var type = list.get(scroll + i);
				String id = net.minecraft.class_7923.field_41177.method_10221(type).method_12832();
				int x = left + SIDE + 6, y = top + 30 + i * 21;
				boolean picked = editing.mobs.contains(id);
				round(ctx, x, y, W - SIDE - 14, 19, picked ? 0xFF28402C : 0xFF202029);
				ctx.method_51433(field_22793, id, x + 6, y + 5, 0xFFFFFFFF, false);
				if (picked) ctx.method_51433(field_22793, "ON", left + W - 30, y + 5, 0xFF60FF80, false);
			}
			return;
		}

		String title = editing != null ? editing.name : class_7923.field_41175.method_63535(class_2960.method_60654(editingBlock)).method_9518().getString();
		ctx.method_51433(field_22793, "< Back", left + SIDE + 8, top + 11, 0xFFAAAAAA, false);
		ctx.method_25300(field_22793, title, left + SIDE + (W - SIDE) / 2, top + 11, CowClient.accent());
		List<Row> rows = rows();
		for (int i = 0; i < visible() && scroll + i < rows.size(); i++) {
			Row r = rows.get(scroll + i);
			int x = left + SIDE + 6, y = top + 30 + i * 21;
			round(ctx, x, y, W - SIDE - 14, 19, 0xFF202029);
			if (r.fill >= 0) ctx.method_25294(x + 2, y + 16, x + 2 + (int) ((W - SIDE - 18) * r.fill), y + 18, CowClient.accent());
			ctx.method_51433(field_22793, r.label, x + 6, y + 5, 0xFFFFFFFF, false);
			int right = left + W - 14;
			if (r.swatch != 0) { ctx.method_25294(right - 12, y + 4, right, y + 15, r.swatch); right -= 18; }
			ctx.method_51433(field_22793, r.value, right - field_22793.method_1727(r.value), y + 5, 0xFFAAAAAA, false);
		}
	}

	private int visible() { return editing != null && editing.name.equals("NameProtect") ? 8 : 10; }

	@Override
	public boolean method_25402(class_11909 click, boolean doubled) {
		double mx = click.comp_4798(), my = click.comp_4799();
		for (int i = 0; i < TABS.length; i++) {
			int y = top + 30 + i * 31;
			if (mx >= left && mx < left + SIDE && my >= y && my < y + 28) {
				tab = TABS[i];
				open(null, null);
				return true;
			}
		}
		boolean inContent = mx >= left + SIDE + 6 && mx < left + W - 8;
		if (inSettings() && editing != null && editing.mobPicker) {
			var list = mobTypes();
			int i = (int) Math.floor((my - top - 30) / 21);
			if (inContent && i >= 0 && i < visible() && scroll + i < list.size()) {
				String id = net.minecraft.class_7923.field_41177.method_10221(list.get(scroll + i)).method_12832();
				if (!editing.mobs.remove(id)) editing.mobs.add(id);
				CowClient.save();
			}
			return true;
		}
		if (actionBinding && editing != null && editing.actionBind) {
			int button = click.method_74245();
			if (button >= 0) setActionBind(1000 + button);
			CowClient.save();
			return true;
		}
		if (inSettings()) {
			if (mx >= left + SIDE && mx < left + SIDE + 60 && my >= top && my < top + 28) { open(null, null); return true; }
			List<Row> rows = rows();
			int i = (int) Math.floor((my - top - 30) / 21);
			if (inContent && i >= 0 && i < visible() && scroll + i < rows.size()) {
				if (editing != null && editing.actionBind) {
					int bindIndex = scroll + i;
					if (bindIndex < editing.binds.size()) {
						if (click.method_74245() == 1) {
							editing.binds.remove(bindIndex);
							editing.bindsDown.removeIf(code -> !editing.binds.contains(code));
						} else {
							actionBinding = true;
							actionBindingIndex = bindIndex;
						}
					} else if (click.method_74245() != 1) {
						actionBinding = true;
						actionBindingIndex = -1;
					}
					CowClient.save();
					return true;
				}
				Row r = rows.get(scroll + i);
				apply(r, mx);
				if (r.slider) dragging = r;
				return true;
			}
		} else if (tab.equals("Blocks") || tab.equals("Friends")) {
			int row = (int) Math.floor((my - listTop()) / 21);
			if (inContent && row >= 0 && row < 9) {
				if (tab.equals("Friends")) {
					List<String> list = people();
					if (scroll + row < list.size()) CowClient.toggleFriend(list.get(scroll + row));
					return true;
				}
				List<class_2248> list = matches();
				if (scroll + row >= list.size()) return true;
				String id = class_7923.field_41175.method_10221(list.get(scroll + row)).toString();
				if (click.method_74245() == 1) {
					CowClient.BLOCKS.add(id);
					CowClient.save();
					open(null, id);
					return true;
				}
				if (!CowClient.BLOCKS.remove(id)) {
					CowClient.BLOCKS.add(id);
					CowClient.get("BlockESP").on = true;
				}
				CowClient.save();
				return true;
			}
		} else {
			List<Module> list = modules();
			for (int i = 0; i < list.size(); i++) {
				int x = cardX(i), y = cardY(i);
				if (mx >= x && mx < x + 147 && my >= y && my < y + 28) {
					if (list.get(i).name.equals("HUD Editor")) { field_22787.method_1507(new HudEditorScreen()); return true; }
					if (click.method_74245() == 1 || list.get(i).actionBind) open(list.get(i), null);
					else CowClient.toggle(list.get(i));
					return true;
				}
			}
		}
		return super.method_25402(click, doubled);
	}

	@Override
	public boolean method_25401(double mx, double my, double h, double v) {
		int step = (int) Math.signum(v);
		int max = inSettings() && editing != null && editing.mobPicker ? mobTypes().size() - visible()
				: inSettings() ? rows().size() - visible() : tab.equals("Blocks") ? matches().size() - 9
				: tab.equals("Friends") ? people().size() - 9 : 0;
		scroll = Math.max(0, Math.min(scroll - step * (tab.equals("Blocks") && !inSettings() ? 3 : 1), max));
		return true;
	}

	@Override
	public boolean method_25404(class_11908 input) {
		if (actionBinding && editing != null && editing.actionBind) {
			int k = input.comp_4795();
			if (k == GLFW.GLFW_KEY_DELETE) removeActionBind();
			else if (k != GLFW.GLFW_KEY_ESCAPE && k != GLFW.GLFW_KEY_RIGHT_SHIFT) setActionBind(k);
			actionBinding = false;
			actionBindingIndex = -1;
			CowClient.save();
			return true;
		}
		if (binding) {
			int k = input.comp_4795();
			editing.key = k == GLFW.GLFW_KEY_DELETE || k == GLFW.GLFW_KEY_ESCAPE || k == GLFW.GLFW_KEY_RIGHT_SHIFT ? -1 : k;
			editing.keyDown = true;
			binding = false;
			CowClient.save();
			return true;
		}
		if (input.comp_4795() == GLFW.GLFW_KEY_RIGHT_SHIFT) { method_25419(); return true; }
		if (tab.equals("Friends") && !inSettings() && input.comp_4795() == GLFW.GLFW_KEY_ENTER && !friendName.isBlank()) {
			if (!CowClient.isFriend(friendName.trim())) CowClient.toggleFriend(friendName.trim());
			friendName = "";
			method_41843();
			return true;
		}
		return super.method_25404(input);
	}

	private void setActionBind(int code) {
		if (actionBindingIndex >= 0 && actionBindingIndex < editing.binds.size()) {
			if (!editing.binds.contains(code) || editing.binds.get(actionBindingIndex) == code)
				editing.binds.set(actionBindingIndex, code);
		} else if (!editing.binds.contains(code)) {
			editing.binds.add(code);
		}
		actionBinding = false;
		actionBindingIndex = -1;
	}

	private void removeActionBind() {
		if (actionBindingIndex >= 0 && actionBindingIndex < editing.binds.size()) {
			editing.binds.remove(actionBindingIndex);
			editing.bindsDown.removeIf(code -> !editing.binds.contains(code));
		}
		actionBinding = false;
		actionBindingIndex = -1;
	}

	@Override
	public boolean method_25421() { return false; }
}
