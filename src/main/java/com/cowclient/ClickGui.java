package com.cowclient;

import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class ClickGui extends Screen {
	private static final String[] TABS = { "Combat", "ESP", "Visuals", "Player", "Optimize", "Blocks" };
	private static final Identifier COW = Identifier.of("cowclient", "textures/cow.png");
	private static final int W = 320, H = 232;
	private static String tab = "Combat", search = "";
	private int left, top, scroll;

	// settings page: either a module or a block id is open
	private Module editing;
	private String editingBlock;
	private Module.Setting expanded;
	private boolean binding;
	private Row dragging;

	private record Row(String label, String value, float fill, int swatch, java.util.function.Consumer<Float> click, boolean slider) { }

	private boolean inSettings() { return editing != null || editingBlock != null; }

	private void open(Module m, String block) {
		editing = m; editingBlock = block; expanded = null; binding = false; scroll = 0;
		clearAndInit();
	}

	private List<Row> rows() {
		List<Row> rows = new ArrayList<>();
		if (editingBlock != null) {
			channels(rows, CowClient.blockColor(editingBlock), c -> CowClient.BLOCK_COLORS.put(editingBlock, c));
			rows.add(new Row("Use the block's own color", "", -1, 0, f -> CowClient.BLOCK_COLORS.remove(editingBlock), false));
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
		row.click.accept((float) Math.max(0, Math.min(1, (mx - left - 8) / (W - 16))));
		CowClient.save();
	}

	private void renderSettings(DrawContext ctx) {
		String title = editing != null ? editing.name : Registries.BLOCK.get(Identifier.of(editingBlock)).getName().getString();
		ctx.drawText(textRenderer, "< Back", left + 10, top + 31, 0xFFAAAAAA, false);
		ctx.drawCenteredTextWithShadow(textRenderer, title, left + W / 2, top + 31, CowClient.accent());
		List<Row> rows = rows();
		int visible = editing != null && editing.name.equals("NameProtect") ? 7 : 9;
		for (int i = 0; i < visible && scroll + i < rows.size(); i++) {
			Row r = rows.get(scroll + i);
			int y = top + 48 + i * 19;
			ctx.fill(left + 8, y, left + W - 8, y + 17, 0xFF202027);
			if (r.fill >= 0) ctx.fill(left + 8, y + 15, left + 8 + (int) ((W - 16) * r.fill), y + 17, CowClient.accent());
			ctx.drawText(textRenderer, r.label, left + 14, y + 4, 0xFFFFFFFF, false);
			int right = left + W - 14;
			if (r.swatch != 0) { ctx.fill(right - 12, y + 3, right, y + 14, r.swatch); right -= 18; }
			ctx.drawText(textRenderer, r.value, right - textRenderer.getWidth(r.value), y + 4, 0xFFAAAAAA, false);
		}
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
		if (!inSettings() && tab.equals("Blocks")) field(left + 8, top + 48, W - 16, search, "Search all blocks...", s -> { search = s; scroll = 0; });
		if (editing != null && editing.name.equals("NameProtect")) field(left + 8, top + H - 26, W - 16, CowClient.fakeName, "Fake name", s -> { CowClient.fakeName = s; CowClient.save(); });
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
		return CowClient.MODULES.stream().filter(m -> m.tab.equals(tab)).toList();
	}

	@Override
	public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
		ctx.fill(0, 0, width, height, 0x80000000);
		ctx.fill(left - 2, top - 2, left + W + 2, top + H + 2, CowClient.accent());
		ctx.fill(left, top, left + W, top + H, 0xF0141418);
		ctx.drawTexture(RenderPipelines.GUI_TEXTURED, COW, left, top, 0, 0, W, 24, W, 24);
		ctx.fill(left + 6, top + 5, left + 72, top + 19, 0xE0141418);
		ctx.drawText(textRenderer, "CowClient", left + 14, top + 8, CowClient.accent(), true);
	}

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		if (inSettings()) {
			renderSettings(ctx);
			super.render(ctx, mx, my, delta);
			return;
		}
		for (int i = 0; i < TABS.length; i++) {
			int x = left + 4 + i * 52;
			boolean active = TABS[i].equals(tab);
			ctx.fill(x, top + 27, x + 50, top + 43, active ? 0xFF33333D : 0xFF202027);
			if (active) ctx.fill(x, top + 41, x + 50, top + 43, CowClient.accent());
			ctx.drawCenteredTextWithShadow(textRenderer, TABS[i], x + 25, top + 31, active ? 0xFFFFFFFF : 0xFF999999);
		}
		String tip = null;
		if (tab.equals("Blocks")) {
			List<Block> list = matches();
			for (int i = 0; i < 8 && scroll + i < list.size(); i++) {
				Block b = list.get(scroll + i);
				String id = Registries.BLOCK.getId(b).toString();
				int y = top + 68 + i * 20;
				boolean picked = CowClient.BLOCKS.contains(id);
				ctx.fill(left + 8, y, left + W - 8, y + 18, picked ? 0xFF28402C : 0xFF202027);
				ctx.drawItem(new ItemStack(b.asItem()), left + 11, y + 1);
				ctx.drawText(textRenderer, b.getName(), left + 32, y + 5, 0xFFFFFFFF, false);
				if (picked) ctx.fill(left + W - 24, y + 4, left + W - 14, y + 14, CowClient.blockColor(id));
			}
		} else {
			List<Module> list = modules();
			for (int i = 0; i < list.size(); i++) {
				Module m = list.get(i);
				int x = left + 8 + (i % 2) * 154, y = top + 48 + (i / 2) * 30;
				boolean hover = mx >= x && mx < x + 150 && my >= y && my < y + 27;
				ctx.fill(x, y, x + 150, y + 27, m.on ? 0xFF34343F : hover ? 0xFF2A2A32 : 0xFF202027);
				ctx.fill(x, y, x + 3, y + 27, m.on ? CowClient.accent() : 0xFF44444C);
				ctx.drawItem(m.icon(), x + 9, y + 5);
				ctx.drawText(textRenderer, m.name, x + 31, y + 10, m.on ? 0xFFFFFFFF : 0xFFAAAAAA, true);
				ctx.fill(x + 126, y + 9, x + 144, y + 18, m.on ? CowClient.accent() : 0xFF111114);
				ctx.fill(x + (m.on ? 136 : 127), y + 10, x + (m.on ? 143 : 134), y + 17, 0xFFFFFFFF);
				if (hover) tip = m.info;
			}
			ctx.drawText(textRenderer, "Left click: on/off   Right click: settings", left + 8, top + H - 12, 0xFF777777, false);
		}
		super.render(ctx, mx, my, delta);
		if (tip != null) ctx.drawTooltip(textRenderer, Text.literal(tip), mx, my);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		double mx = click.x(), my = click.y();
		if (inSettings()) {
			if (mx >= left && mx < left + 60 && my >= top + 27 && my < top + 43) { open(null, null); return true; }
			List<Row> rows = rows();
			int i = (int) Math.floor((my - top - 48) / 19);
			int visible = editing != null && editing.name.equals("NameProtect") ? 7 : 9;
			if (mx >= left + 8 && mx < left + W - 8 && i >= 0 && i < visible && scroll + i < rows.size()) {
				Row r = rows.get(scroll + i);
				apply(r, mx);
				if (r.slider) dragging = r;
				return true;
			}
			return super.mouseClicked(click, doubled);
		}
		for (int i = 0; i < TABS.length; i++) {
			int x = left + 4 + i * 52;
			if (mx >= x && mx < x + 50 && my >= top + 27 && my < top + 43) {
				tab = TABS[i];
				scroll = 0;
				clearAndInit();
				return true;
			}
		}
		if (tab.equals("Blocks")) {
			List<Block> list = matches();
			int row = (int) Math.floor((my - top - 68) / 20);
			if (mx >= left + 8 && mx < left + W - 8 && row >= 0 && row < 8 && scroll + row < list.size()) {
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
				int x = left + 8 + (i % 2) * 154, y = top + 48 + (i / 2) * 30;
				if (mx >= x && mx < x + 150 && my >= y && my < y + 27) {
					if (click.button() == 1) open(list.get(i), null);
					else CowClient.toggle(list.get(i));
					return true;
				}
			}
		}
		return super.mouseClicked(click, doubled);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		if (inSettings()) scroll = Math.max(0, Math.min(scroll - (int) Math.signum(v), rows().size() - 7));
		else if (tab.equals("Blocks")) scroll = Math.max(0, Math.min(scroll - (int) Math.signum(v) * 3, matches().size() - 8));
		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (binding) {
			int k = input.key();
			editing.key = k == GLFW.GLFW_KEY_DELETE || k == GLFW.GLFW_KEY_ESCAPE || k == GLFW.GLFW_KEY_RIGHT_SHIFT ? -1 : k;
			editing.keyDown = true;
			binding = false;
			CowClient.save();
			return true;
		}
		if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) { close(); return true; }
		return super.keyPressed(input);
	}

	@Override
	public boolean shouldPause() { return false; }
}
