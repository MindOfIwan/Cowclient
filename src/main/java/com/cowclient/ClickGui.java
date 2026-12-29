package com.cowclient;

import java.util.*;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.Click;
import net.minecraft.item.ItemStack;
import net.minecraft.block.Block;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.registry.Registries;
import org.lwjgl.glfw.GLFW;

public class ClickGui extends Screen {
	private static final String[] TABS = { "Combat", "ESP", "Visuals", "Player", "Optimize", "Binds", "Blocks", "Friends" };
	private static final String[] ICONS = { "iron_sword", "ender_eye", "painting", "leather_boots", "end_crystal", "tripwire_hook", "grass_block", "cake" };
	private static final Identifier COW = Identifier.of("cowclient", "textures/cow.png");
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
		clearAndInit();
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
		String key = editing.key < 0 ? "none" : InputUtil.Type.KEYSYM.createFromCode(editing.key).getLocalizedText().getString();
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
	public boolean mouseDragged(Click click, double dx, double dy) {
		if (dragging == null) return super.mouseDragged(click, dx, dy);
		apply(dragging, click.x());
		// rebuild so the next color channel change starts from the new color
		for (Row r : rows()) if (r.label.equals(dragging.label)) dragging = r;
		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		dragging = null;
		return super.mouseReleased(click);
	}

	ClickGui() { super(Text.literal("CowClient")); }

	@Override
	protected void init() {
		left = (width - W) / 2;
		top = (height - H) / 2;
		if (!inSettings() && tab.equals("Blocks")) field(left + SIDE + 6, top + 32, W - SIDE - 14, search, "Search all blocks...", t -> { search = t; scroll = 0; });
		if (!inSettings() && tab.equals("Friends")) field(left + SIDE + 6, top + 32, W - SIDE - 14, friendName, "Type a name, press Enter", t -> friendName = t);
		if (editing != null && editing.name.equals("NameProtect")) field(left + SIDE + 6, top + H - 24, W - SIDE - 14, CowClient.fakeName, "Fake name", t -> { CowClient.fakeName = t; CowClient.save(); });
	}

	private void field(int x, int y, int w, String value, String hint, java.util.function.Consumer<String> change) {
		TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, w, 16, Text.literal(hint));
		f.setMaxLength(32);
		f.setText(value);
		f.setPlaceholder(Text.literal(hint));
		f.setChangedListener(change);
		addDrawableChild(f);
	}

	private List<Block> matches() {
		String q = search.toLowerCase(Locale.ROOT).trim().replace(' ', '_');
		return Registries.BLOCK.stream()
				.filter(b -> !b.getDefaultState().isAir() && Registries.BLOCK.getId(b).toString().contains(q))
				.sorted(Comparator.comparing((Block b) -> !CowClient.BLOCKS.contains(Registries.BLOCK.getId(b).toString())))
				.toList();
	}

	private List<Module> modules() {
		return CowClient.MODULES.stream().filter(m -> m.tab.equals(tab) && !m.hidden).toList();
	}

	@Override
	public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
		ctx.fillGradient(0, 0, width, height, 0x90000000, 0xC0100818);
		round(ctx, left - 1, top - 1, W + 2, H + 2, CowClient.accent());
		round(ctx, left, top, W, H, 0xFA121217);
		ctx.fill(left, top + 1, left + SIDE, top + H - 1, 0xFF191920);
		ctx.drawTexture(RenderPipelines.GUI_TEXTURED, COW, left + 1, top + 1, 0, 0, SIDE - 1, 24, 320, 24);
		round(ctx, left + 10, top + 6, 72, 15, 0xF0121217);
		ctx.drawCenteredTextWithShadow(textRenderer, "CowClient", left + 46, top + 10, CowClient.accent());
	}

	private static void round(DrawContext ctx, int x, int y, int w, int h, int color) {
		ctx.fill(x + 2, y, x + w - 2, y + 1, color);
		ctx.fill(x + 1, y + 1, x + w - 1, y + 2, color);
		ctx.fill(x, y + 2, x + w, y + h - 2, color);
		ctx.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
		ctx.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
	}

	private ItemStack item(String id) {
		return new ItemStack(Registries.ITEM.get(Identifier.of("minecraft", id)));
	}

	/** Saved friends first, then players near you. */
	private List<String> people() {
		List<String> names = new ArrayList<>(CowClient.FRIENDS);
		if (client.world != null) for (var p : client.world.getPlayers()) {
			String n = p.getName().getString();
			if (p != client.player && !CowClient.isFriend(n)) names.add(n);
		}
		return names;
	}

	private int cardX(int i) { return left + SIDE + 6 + (i % 2) * 151; }
	private int cardY(int i) { return top + 30 + (i / 2) * 31; }
	private int listTop() { return top + 54; }

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		for (int i = 0; i < TABS.length; i++) {
			int y = top + 30 + i * 31;
			boolean active = TABS[i].equals(tab);
			boolean hover = mx >= left && mx < left + SIDE && my >= y && my < y + 28;
			if (active || hover) round(ctx, left + 4, y, SIDE - 8, 28, active ? 0xFF2E2E3A : 0xFF23232C);
			if (active) ctx.fill(left + 4, y + 5, left + 6, y + 23, CowClient.accent());
			ctx.drawItem(item(ICONS[i]), left + 10, y + 6);
			ctx.drawText(textRenderer, TABS[i], left + 31, y + 10, active ? 0xFFFFFFFF : 0xFF9999A5, false);
		}
		if (inSettings()) {
			renderSettings(ctx);
			super.render(ctx, mx, my, delta);
			return;
		}
		ctx.drawText(textRenderer, tab, left + SIDE + 8, top + 11, 0xFFFFFFFF, true);
		ctx.drawText(textRenderer, "Right click = settings", left + W - 120, top + 11, 0xFF666670, false);
		String tip = null;
		if (tab.equals("Blocks")) {
			List<Block> list = matches();
			for (int i = 0; i < 9 && scroll + i < list.size(); i++) {
				Block b = list.get(scroll + i);
				String id = Registries.BLOCK.getId(b).toString();
				int y = listTop() + i * 21;
				boolean picked = CowClient.BLOCKS.contains(id);
				round(ctx, left + SIDE + 6, y, W - SIDE - 14, 19, picked ? 0xFF28402C : 0xFF202029);
				ctx.drawItem(new ItemStack(b.asItem()), left + SIDE + 10, y + 1);
				ctx.drawText(textRenderer, b.getName(), left + SIDE + 32, y + 5, 0xFFFFFFFF, false);
				if (picked) ctx.fill(left + W - 26, y + 4, left + W - 15, y + 15, CowClient.blockColor(id));
			}
		} else if (tab.equals("Friends")) {
			List<String> list = people();
			for (int i = 0; i < 9 && scroll + i < list.size(); i++) {
				String n = list.get(scroll + i);
				int y = listTop() + i * 21;
				boolean friend = CowClient.isFriend(n);
				round(ctx, left + SIDE + 6, y, W - SIDE - 14, 19, friend ? 0xFF28402C : 0xFF202029);
				ctx.drawItem(item(friend ? "cake" : "player_head"), left + SIDE + 10, y + 1);
				ctx.drawText(textRenderer, n, left + SIDE + 32, y + 5, 0xFFFFFFFF, false);
				ctx.drawText(textRenderer, friend ? "remove" : "add", left + W - 50, y + 5, 0xFFAAAAB5, false);
			}
		} else {
			List<Module> list = modules();
			for (int i = 0; i < list.size(); i++) {
				Module m = list.get(i);
				int x = cardX(i), y = cardY(i);
				boolean hover = mx >= x && mx < x + 147 && my >= y && my < y + 28;
				boolean active = m.actionBind ? !m.binds.isEmpty() : m.on;
				round(ctx, x, y, 147, 28, active ? 0xFF33333F : hover ? 0xFF282831 : 0xFF202029);
				ctx.fill(x, y + 5, x + 2, y + 23, active ? CowClient.accent() : 0xFF44444C);
				ctx.drawItem(m.icon(), x + 7, y + 6);
				ctx.drawText(textRenderer, textRenderer.trimToWidth(m.name, 92), x + 27, y + 10, active ? 0xFFFFFFFF : 0xFF9999A5, true);
				round(ctx, x + 123, y + 9, 19, 10, active ? CowClient.accent() : 0xFF0D0D11);
				round(ctx, x + (active ? 133 : 124), y + 10, 8, 8, 0xFFFFFFFF);
				if (hover) tip = m.info;
			}
		}
		super.render(ctx, mx, my, delta);
		if (tip != null) ctx.drawTooltip(textRenderer, Text.literal(tip), mx, my);
	}

	private List<net.minecraft.entity.EntityType<?>> mobTypes() {
		return net.minecraft.registry.Registries.ENTITY_TYPE.stream()
				.filter(t -> net.minecraft.entity.mob.MobEntity.class.isAssignableFrom(t.getBaseClass()))
				.sorted(Comparator.comparing(t -> net.minecraft.registry.Registries.ENTITY_TYPE.getId(t).getPath()))
				.toList();
	}

	private void renderSettings(DrawContext ctx) {
		if (editing != null && editing.mobPicker) {
			ctx.drawText(textRenderer, "< Back", left + SIDE + 8, top + 11, 0xFFAAAAAA, false);
			ctx.drawCenteredTextWithShadow(textRenderer, "Mobs to show (none picked = all)", left + SIDE + (W - SIDE) / 2, top + 11, CowClient.accent());
			var list = mobTypes();
			for (int i = 0; i < visible() && scroll + i < list.size(); i++) {
				var type = list.get(scroll + i);
				String id = net.minecraft.registry.Registries.ENTITY_TYPE.getId(type).getPath();
				int x = left + SIDE + 6, y = top + 30 + i * 21;
				boolean picked = editing.mobs.contains(id);
				round(ctx, x, y, W - SIDE - 14, 19, picked ? 0xFF28402C : 0xFF202029);
				ctx.drawText(textRenderer, id, x + 6, y + 5, 0xFFFFFFFF, false);
				if (picked) ctx.drawText(textRenderer, "ON", left + W - 30, y + 5, 0xFF60FF80, false);
			}
			return;
		}

		String title = editing != null ? editing.name : Registries.BLOCK.get(Identifier.of(editingBlock)).getName().getString();
		ctx.drawText(textRenderer, "< Back", left + SIDE + 8, top + 11, 0xFFAAAAAA, false);
		ctx.drawCenteredTextWithShadow(textRenderer, title, left + SIDE + (W - SIDE) / 2, top + 11, CowClient.accent());
		List<Row> rows = rows();
		for (int i = 0; i < visible() && scroll + i < rows.size(); i++) {
			Row r = rows.get(scroll + i);
			int x = left + SIDE + 6, y = top + 30 + i * 21;
			round(ctx, x, y, W - SIDE - 14, 19, 0xFF202029);
			if (r.fill >= 0) ctx.fill(x + 2, y + 16, x + 2 + (int) ((W - SIDE - 18) * r.fill), y + 18, CowClient.accent());
			ctx.drawText(textRenderer, r.label, x + 6, y + 5, 0xFFFFFFFF, false);
			int right = left + W - 14;
			if (r.swatch != 0) { ctx.fill(right - 12, y + 4, right, y + 15, r.swatch); right -= 18; }
			ctx.drawText(textRenderer, r.value, right - textRenderer.getWidth(r.value), y + 5, 0xFFAAAAAA, false);
		}
	}

	private int visible() { return editing != null && editing.name.equals("NameProtect") ? 8 : 10; }

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		double mx = click.x(), my = click.y();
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
				String id = net.minecraft.registry.Registries.ENTITY_TYPE.getId(list.get(scroll + i)).getPath();
				if (!editing.mobs.remove(id)) editing.mobs.add(id);
				CowClient.save();
			}
			return true;
		}
		if (actionBinding && editing != null && editing.actionBind) {
			int button = click.button();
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
						if (click.button() == 1) {
							editing.binds.remove(bindIndex);
							editing.bindsDown.removeIf(code -> !editing.binds.contains(code));
						} else {
							actionBinding = true;
							actionBindingIndex = bindIndex;
						}
					} else if (click.button() != 1) {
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
				List<Block> list = matches();
				if (scroll + row >= list.size()) return true;
				String id = Registries.BLOCK.getId(list.get(scroll + row)).toString();
				if (click.button() == 1) {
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
					if (list.get(i).name.equals("HUD Editor")) { client.setScreen(new HudEditorScreen()); return true; }
					if (click.button() == 1 || list.get(i).actionBind) open(list.get(i), null);
					else CowClient.toggle(list.get(i));
					return true;
				}
			}
		}
		return super.mouseClicked(click, doubled);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		int step = (int) Math.signum(v);
		int max = inSettings() && editing != null && editing.mobPicker ? mobTypes().size() - visible()
				: inSettings() ? rows().size() - visible() : tab.equals("Blocks") ? matches().size() - 9
				: tab.equals("Friends") ? people().size() - 9 : 0;
		scroll = Math.max(0, Math.min(scroll - step * (tab.equals("Blocks") && !inSettings() ? 3 : 1), max));
		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (actionBinding && editing != null && editing.actionBind) {
			int k = input.key();
			if (k == GLFW.GLFW_KEY_DELETE) removeActionBind();
			else if (k != GLFW.GLFW_KEY_ESCAPE && k != GLFW.GLFW_KEY_RIGHT_SHIFT) setActionBind(k);
			actionBinding = false;
			actionBindingIndex = -1;
			CowClient.save();
			return true;
		}
		if (binding) {
			int k = input.key();
			editing.key = k == GLFW.GLFW_KEY_DELETE || k == GLFW.GLFW_KEY_ESCAPE || k == GLFW.GLFW_KEY_RIGHT_SHIFT ? -1 : k;
			editing.keyDown = true;
			binding = false;
			CowClient.save();
			return true;
		}
		if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) { close(); return true; }
		if (tab.equals("Friends") && !inSettings() && input.key() == GLFW.GLFW_KEY_ENTER && !friendName.isBlank()) {
			if (!CowClient.isFriend(friendName.trim())) CowClient.toggleFriend(friendName.trim());
			friendName = "";
			clearAndInit();
			return true;
		}
		return super.keyPressed(input);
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
	public boolean shouldPause() { return false; }
}
