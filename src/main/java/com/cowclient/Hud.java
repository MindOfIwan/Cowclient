package com.cowclient;

import java.util.*;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1308;
import net.minecraft.class_1542;
import net.minecraft.class_1569;
import net.minecraft.class_1657;
import net.minecraft.class_1799;
import net.minecraft.class_2338;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_2818;
import net.minecraft.class_2826;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_7923;
import com.cowclient.mixin.GameRendererAccessor;

public class Hud {
	/** Filled in by the camera and FOV mixins every frame. */
	public static class_243 camPos = class_243.field_1353;
	public static float camYaw, camPitch, fov = 70;

	private record Found(class_2338 pos, java.util.function.IntSupplier color, boolean chest) { }
	private static List<Found> storage = List.of(), blocks = List.of();
	private static int timer;

	private static final Map<Long, List<Found>> cache = new HashMap<>();
	private static final ArrayDeque<int[]> queue = new ArrayDeque<>();
	private static int blockHash;

	static void clear() { storage = List.of(); blocks = List.of(); cache.clear(); queue.clear(); }

	/** Block ESP scans a few chunks every tick, nearest first, so long range doesn't freeze the game. */
	static void scan(class_310 mc) {
		int px = mc.field_1724.method_31477() >> 4, pz = mc.field_1724.method_31479() >> 4;
		boolean wantBlocks = CowClient.on("BlockESP") && !CowClient.BLOCKS.isEmpty();
		int br = CowClient.get("BlockESP").get("Reach (chunks)");
		if (!wantBlocks || blockHash != CowClient.BLOCKS.hashCode() + System.identityHashCode(mc.field_1687)) {
			cache.clear(); queue.clear();
			blockHash = CowClient.BLOCKS.hashCode() + System.identityHashCode(mc.field_1687);
		}
		if (wantBlocks) {
			if (queue.isEmpty()) {
				List<int[]> all = new ArrayList<>();
				for (int x = px - br; x <= px + br; x++) for (int z = pz - br; z <= pz + br; z++) all.add(new int[] { x, z });
				all.sort(Comparator.comparingInt((int[] c) -> (c[0] - px) * (c[0] - px) + (c[1] - pz) * (c[1] - pz)));
				queue.addAll(all);
			}
			for (int n = 0; n < 16 && !queue.isEmpty(); n++) {
				int[] c = queue.poll();
				long key = ((long) c[0] << 32) | (c[1] & 0xFFFFFFFFL);
				class_2818 chunk = mc.field_1687.method_2935().method_21730(c[0], c[1]);
				if (chunk == null) { cache.remove(key); continue; }
				List<Found> found = new ArrayList<>();
				scanBlocks(chunk, c[0], c[1], found);
				cache.put(key, found);
			}
		}
		if (++timer % 10 != 0) return;

		Comparator<Found> near = Comparator.comparingDouble(f -> f.pos.method_10262(mc.field_1724.method_24515()));
		List<Found> st = new ArrayList<>(), bl = new ArrayList<>();
		if (CowClient.on("StorageESP")) {
			Module sm = CowClient.get("StorageESP");
			int sr = sm.get("Reach (chunks)");
			for (int cx = px - sr; cx <= px + sr; cx++) for (int cz = pz - sr; cz <= pz + sr; cz++) {
				class_2818 chunk = mc.field_1687.method_2935().method_21730(cx, cz);
				if (chunk == null) continue;
				for (var e : chunk.method_12214().entrySet()) {
					String id = class_7923.field_41175.method_10221(e.getValue().method_11010().method_26204()).method_12832();
					String kind = storageKind(id);
					// chests are a little smaller than a full block
					if (kind != null) st.add(new Found(e.getKey(), () -> sm.get(kind), id.endsWith("chest")));
				}
			}
		}
		cache.keySet().removeIf(k -> Math.abs((int) (k >> 32) - px) > br || Math.abs((int) k.longValue() - pz) > br);
		cache.values().forEach(bl::addAll);
		st.sort(near); bl.sort(near);
		storage = st.subList(0, Math.min(st.size(), 1000));
		blocks = bl.subList(0, Math.min(bl.size(), CowClient.get("BlockESP").get("Max boxes")));
	}

	private static boolean wanted(class_2680 s) {
		return CowClient.BLOCKS.contains(class_7923.field_41175.method_10221(s.method_26204()).toString());
	}

	private static void scanBlocks(class_2818 chunk, int cx, int cz, List<Found> out) {
		class_2826[] sections = chunk.method_12006();
		for (int i = 0; i < sections.length; i++) {
			class_2826 s = sections[i];
			if (s.method_38292() || !s.method_19523(Hud::wanted)) continue;
			int baseY = chunk.method_31604(i) << 4;
			for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
				class_2680 state = s.method_12254(x, y, z);
				// cap keeps very common blocks like stone from eating all your memory
				if (out.size() >= 500 || state.method_26215() || !wanted(state)) continue;
				String id = class_7923.field_41175.method_10221(state.method_26204()).toString();
				out.add(new Found(new class_2338((cx << 4) + x, baseY + y, (cz << 4) + z), () -> CowClient.blockColor(id), false));
			}
		}
	}

	private static String storageKind(String id) {
		if (id.equals("ender_chest")) return "Ender chests";
		if (id.endsWith("shulker_box")) return "Shulkers";
		if (id.endsWith("chest")) return "Chests";
		if (id.equals("barrel")) return "Barrels";
		if (id.endsWith("furnace") || id.equals("smoker")) return "Furnaces";
		if (id.equals("hopper") || id.equals("dropper") || id.equals("dispenser") || id.equals("crafter")) return "Hoppers etc.";
		if (id.equals("brewing_stand") || id.equals("decorated_pot") || id.equals("chiseled_bookshelf") || id.endsWith("_shelf")) return "Other storage";
		return null;
	}

	static void render(class_332 ctx, float tick) {
		class_310 mc = class_310.method_1551();
		if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1690.field_1842) return;

		fov = ((GameRendererAccessor) mc.field_1773).cowclient$getFov(mc.field_1773.method_19418(), tick, true);
		for (Found f : storage) if (CowClient.on("StorageESP")) {
			if (!f.chest) box(ctx, f.pos, f.color.getAsInt());
			else {
				class_243 v = new class_243(f.pos.method_10263(), f.pos.method_10264(), f.pos.method_10260());
				box(ctx, v.method_1031(0.0625, 0, 0.0625), v.method_1031(0.9375, 0.875, 0.9375), f.color.getAsInt());
			}
		}
		for (Found f : blocks) {
			if (!CowClient.on("BlockESP")) break;
			box(ctx, f.pos, f.color.getAsInt());
			if (CowClient.get("BlockESP").get("Tracers") == 1) {
				double[] s = project(toCamera(class_243.method_24953(f.pos)));
				if (s != null) line(ctx, ctx.method_51421() / 2.0, ctx.method_51443() / 2.0, s[0], s[1], f.color.getAsInt());
			}
		}

		for (class_1297 e : mc.field_1687.method_18112()) {
			if (e == mc.field_1724 && !CowClient.on("Freecam")) continue;
			class_243 p = e.method_30950(tick);
			double w = e.method_17681() / 2, h = e.method_17682();
			class_243 min = p.method_1031(-w, 0, -w), max = p.method_1031(w, h, w);
			String id = class_7923.field_41177.method_10221(e.method_5864()).method_12832();

			if (CowClient.on("StorageESP") && (id.contains("chest_") || id.equals("hopper_minecart"))) box(ctx, min, max, CowClient.get("StorageESP").get("Chests"));

			if (e instanceof class_1657 player && e != mc.field_1724) {
				if (CowClient.on("PlayerESP")) box(ctx, min, max, CowClient.isFriend(player.method_5477().getString()) ? 0xFF40FF70 : CowClient.get("PlayerESP").get("Color"));
				if (CowClient.on("Tracers") && !CowClient.isFriend(player.method_5477().getString())) {
					double[] s = project(toCamera(p.method_1031(0, h / 2, 0)));
					if (s != null) line(ctx, ctx.method_51421() / 2.0, ctx.method_51443() / 2.0, s[0], s[1], CowClient.get("Tracers").get("Color"));
				}
				if (CowClient.on("Nametags")) {
					Module tags = CowClient.get("Nametags");
					String s = player.method_5477().getString();
					if (CowClient.isFriend(s)) s = "[Friend] " + s;
					if (tags.get("Health") == 1) s += "  " + (int) Math.ceil(player.method_6032() + player.method_6067()) + " HP";
					nametag(ctx, p.method_1031(0, h + 0.5, 0), s, player, tags);
				}
			} else if (e instanceof class_1308) {
				String mobId = class_7923.field_41177.method_10221(e.method_5864()).method_12832();
				if (CowClient.on("ESP") && (CowClient.get("ESP").mobs.isEmpty() || CowClient.get("ESP").mobs.contains(mobId)))
					box(ctx, min, max, CowClient.get("ESP").get(e instanceof class_1569 ? "Hostile" : "Passive"));
			} else if (e instanceof class_1542 item && CowClient.on("ItemESP")) {
				box(ctx, min, max, CowClient.get("ItemESP").get("Color"));
				if (CowClient.get("ItemESP").get("Labels") == 1) label(ctx, p.method_1031(0, 0.6, 0), item.method_6983().method_7964().getString() + " x" + item.method_6983().method_7947(), item.method_6983(), 0xFFFFFFFF);
			}
		}
		overlay(ctx, mc);
		PvpHud.render(ctx, mc);
	}

	private static void overlay(class_332 ctx, class_310 mc) {
		var text = mc.field_1772;
		if (CowClient.on("gui")) {
			Module gui = CowClient.get("gui");
			boolean leftSide = gui.get("Left side") == 1;
			if (gui.get("Watermark") == 1) ctx.method_51433(text, "CowClient", 4, 4, CowClient.accent(), true);
			var active = CowClient.MODULES.stream().filter(m -> m.on && !m.name.equals("gui"))
					.sorted(Comparator.comparingInt((Module m) -> text.method_1727(m.name)).reversed()).toList();
			int y = leftSide ? 18 : 4;
			for (Module m : active) {
				int x = leftSide ? 6 : ctx.method_51421() - 6 - text.method_1727(m.name);
				ctx.method_25294(x - 3, y - 2, x + text.method_1727(m.name) + 3, y + 9, 0x90000000);
				ctx.method_51433(text, m.name, x, y, CowClient.accent(), true);
				y += 11;
			}
		}
		if (CowClient.on("Info HUD")) {
			Module hud = CowClient.get("Info HUD");
			String info = "";
			if (hud.get("Coordinates") == 1) info += "XYZ " + mc.field_1724.method_31477() + " " + mc.field_1724.method_31478() + " " + mc.field_1724.method_31479() + "   ";
			if (hud.get("FPS") == 1) info += mc.method_47599() + " FPS";
			ctx.method_51433(text, info, 4, ctx.method_51443() - 12, hud.get("Text color"), true);
		}
		if (CowClient.on("Armor HUD")) {
			Module m = CowClient.get("Armor HUD");
			int[] pos = m.pos(ctx.method_51421() / 2 + 10, ctx.method_51443() - m.get("Height"));
			int x = pos[0], y = pos[1];
			for (class_1304 slot : new class_1304[] { class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166 }) {
				class_1799 stack = mc.field_1724.method_6118(slot);
				if (!stack.method_7960()) {
					ctx.method_51427(stack, x, y);
					ctx.method_51431(text, stack, x, y);
				}
				x += 18;
			}
		}
	}

	// ---- 3D to screen ----

	/** Returns {right, up, forward} relative to the camera. */
	private static double[] toCamera(class_243 world) {
		class_243 d = world.method_1020(camPos);
		double yaw = Math.toRadians(camYaw), pitch = Math.toRadians(camPitch);
		double right = -d.field_1352 * Math.cos(yaw) - d.field_1350 * Math.sin(yaw);
		double flat = -d.field_1352 * Math.sin(yaw) + d.field_1350 * Math.cos(yaw);
		double forward = flat * Math.cos(pitch) - d.field_1351 * Math.sin(pitch);
		double up = flat * Math.sin(pitch) + d.field_1351 * Math.cos(pitch);
		return new double[] { right, up, forward };
	}

	private static double[] project(double[] c) {
		if (c[2] < 0.05) return null;
		var window = class_310.method_1551().method_22683();
		double sf = window.method_4495(), w = window.method_4489() / sf, h = window.method_4506() / sf;
		double scale = h / 2 / Math.tan(Math.toRadians(fov) / 2);
		return new double[] { w / 2 + c[0] / c[2] * scale, h / 2 - c[1] / c[2] * scale };
	}

	private static void box(class_332 ctx, class_2338 p, int color) {
		class_243 v = new class_243(p.method_10263(), p.method_10264(), p.method_10260());
		box(ctx, v, v.method_1031(1, 1, 1), color);
	}

	private static void box(class_332 ctx, class_243 a, class_243 b, int color) {
		double[][] c = new double[8][];
		for (int i = 0; i < 8; i++)
			c[i] = toCamera(new class_243((i & 1) == 0 ? a.field_1352 : b.field_1352, (i & 2) == 0 ? a.field_1351 : b.field_1351, (i & 4) == 0 ? a.field_1350 : b.field_1350));
		if (a.method_1019(b).method_1021(0.5).method_1025(camPos) > 48 * 48) {
			double x1 = 1e9, y1 = 1e9, x2 = -1e9, y2 = -1e9;
			for (double[] corner : c) {
				double[] s = project(corner);
				if (s == null) return;
				x1 = Math.min(x1, s[0]); y1 = Math.min(y1, s[1]); x2 = Math.max(x2, s[0]); y2 = Math.max(y2, s[1]);
			}
			// never smaller than 4 pixels, so far things can still be seen
			double gx = Math.max(0, 4 - (x2 - x1)) / 2, gy = Math.max(0, 4 - (y2 - y1)) / 2;
			x1 -= gx; x2 += gx; y1 -= gy; y2 += gy;
			line(ctx, x1, y1, x2, y1, color); line(ctx, x1, y2, x2, y2, color);
			line(ctx, x1, y1, x1, y2, color); line(ctx, x2, y1, x2, y2, color);
			return;
		}
		for (int i = 0; i < 8; i++) for (int bit = 1; bit <= 4; bit <<= 1) {
			if ((i & bit) != 0) continue;
			double[] p = c[i], q = c[i | bit];
			if (p[2] < 0.05 && q[2] < 0.05) continue;
			if (p[2] < 0.05) p = clip(p, q);
			if (q[2] < 0.05) q = clip(q, p);
			double[] s = project(p), t = project(q);
			if (s != null && t != null) line(ctx, s[0], s[1], t[0], t[1], color);
		}
	}

	private static double[] clip(double[] behind, double[] front) {
		double k = (0.051 - behind[2]) / (front[2] - behind[2]);
		return new double[] { behind[0] + (front[0] - behind[0]) * k, behind[1] + (front[1] - behind[1]) * k, 0.051 };
	}

	private static void line(class_332 ctx, double x1, double y1, double x2, double y2, int color) {
		int w = ctx.method_51421(), h = ctx.method_51443();
		if ((x1 < 0 && x2 < 0) || (y1 < 0 && y2 < 0) || (x1 > w && x2 > w) || (y1 > h && y2 > h)) return;
		float length = (float) Math.min(Math.hypot(x2 - x1, y2 - y1), 4000);
		var m = ctx.method_51448();
		m.pushMatrix();
		m.translate((float) x1, (float) y1);
		m.rotate((float) Math.atan2(y2 - y1, x2 - x1));
		m.scale(length, 1f);
		ctx.method_25294(0, 0, 1, 1, color);
		m.popMatrix();
	}

	private static void nametag(class_332 ctx, class_243 at, String s, class_1657 player, Module tags) {
		double[] proj = project(toCamera(at));
		if (proj == null) return;
		var text = class_310.method_1551().field_1772;
		int color = tags.get("Text color");
		int x = (int) proj[0], y = (int) proj[1] - 9;
		int width = text.method_1727(s);
		ctx.method_25294(x - width / 2 - 3, y - 2, x + width / 2 + 3, y + 9, 0xB0000000);
		ctx.method_51433(text, s, x - width / 2, y, color, true);
		if (tags.get("Armor") == 0 && tags.get("Held item") == 0) return;
		int slots = (tags.get("Armor") == 1 ? 4 : 0) + (tags.get("Held item") == 1 ? 2 : 0);
		int ix = x - slots * 9;
		int iy = y + 11;
		if (tags.get("Armor") == 1) for (class_1304 slot : new class_1304[] { class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166 }) {
			class_1799 stack = player.method_6118(slot);
			if (!stack.method_7960()) { ctx.method_51427(stack, ix, iy); ctx.method_51431(text, stack, ix, iy); }
			ix += 18;
		}
		if (tags.get("Held item") == 1) for (class_1799 stack : new class_1799[] { player.method_6047(), player.method_6079() }) {
			if (!stack.method_7960()) { ctx.method_51427(stack, ix, iy); ctx.method_51431(text, stack, ix, iy); }
			ix += 18;
		}
	}

	private static void label(class_332 ctx, class_243 at, String s, class_1799 icon, int color) {
		double[] p = project(toCamera(at));
		if (p == null) return;
		var text = class_310.method_1551().field_1772;
		int w = text.method_1727(s), x = (int) p[0] - w / 2, y = (int) p[1];
		ctx.method_25294(x - 3, y - 2, x + w + 3, y + 10, 0xB0000000);
		ctx.method_51433(text, s, x, y, color, true);
		if (!icon.method_7960()) ctx.method_51427(icon, (int) p[0] - 8, y - 19);
	}
}
