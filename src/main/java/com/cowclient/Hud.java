package com.cowclient;

import java.util.*;
import com.cowclient.mixin.GameRendererAccessor;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

public class Hud {
	/** Filled in by the camera and FOV mixins every frame. */
	public static Vec3d camPos = Vec3d.ZERO;
	public static float camYaw, camPitch, fov = 70;

	private record Found(BlockPos pos, java.util.function.IntSupplier color, boolean chest) { }
	private static List<Found> storage = List.of(), blocks = List.of();
	private static int timer;

	private static final Map<Long, List<Found>> cache = new HashMap<>();
	private static final ArrayDeque<int[]> queue = new ArrayDeque<>();
	private static int blockHash;

	static void clear() { storage = List.of(); blocks = List.of(); cache.clear(); queue.clear(); }

	/** Block ESP scans a few chunks every tick, nearest first, so long range doesn't freeze the game. */
	static void scan(MinecraftClient mc) {
		int px = mc.player.getBlockX() >> 4, pz = mc.player.getBlockZ() >> 4;
		boolean wantBlocks = CowClient.on("BlockESP") && !CowClient.BLOCKS.isEmpty();
		int br = CowClient.get("BlockESP").get("Reach (chunks)");
		if (!wantBlocks || blockHash != CowClient.BLOCKS.hashCode() + System.identityHashCode(mc.world)) {
			cache.clear(); queue.clear();
			blockHash = CowClient.BLOCKS.hashCode() + System.identityHashCode(mc.world);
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
				WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(c[0], c[1]);
				if (chunk == null) { cache.remove(key); continue; }
				List<Found> found = new ArrayList<>();
				scanBlocks(chunk, c[0], c[1], found);
				cache.put(key, found);
			}
		}
		if (++timer % 10 != 0) return;

		Comparator<Found> near = Comparator.comparingDouble(f -> f.pos.getSquaredDistance(mc.player.getBlockPos()));
		List<Found> st = new ArrayList<>(), bl = new ArrayList<>();
		if (CowClient.on("StorageESP")) {
			Module sm = CowClient.get("StorageESP");
			int sr = sm.get("Reach (chunks)");
			for (int cx = px - sr; cx <= px + sr; cx++) for (int cz = pz - sr; cz <= pz + sr; cz++) {
				WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cx, cz);
				if (chunk == null) continue;
				for (var e : chunk.getBlockEntities().entrySet()) {
					String id = Registries.BLOCK.getId(e.getValue().getCachedState().getBlock()).getPath();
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

	private static boolean wanted(BlockState s) {
		return CowClient.BLOCKS.contains(Registries.BLOCK.getId(s.getBlock()).toString());
	}

	private static void scanBlocks(WorldChunk chunk, int cx, int cz, List<Found> out) {
		ChunkSection[] sections = chunk.getSectionArray();
		for (int i = 0; i < sections.length; i++) {
			ChunkSection s = sections[i];
			if (s.isEmpty() || !s.hasAny(Hud::wanted)) continue;
			int baseY = chunk.sectionIndexToCoord(i) << 4;
			for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
				BlockState state = s.getBlockState(x, y, z);
				// cap keeps very common blocks like stone from eating all your memory
				if (out.size() >= 500 || state.isAir() || !wanted(state)) continue;
				String id = Registries.BLOCK.getId(state.getBlock()).toString();
				out.add(new Found(new BlockPos((cx << 4) + x, baseY + y, (cz << 4) + z), () -> CowClient.blockColor(id), false));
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

	static void render(DrawContext ctx, float tick) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null || mc.world == null || mc.options.hudHidden) return;

		fov = ((GameRendererAccessor) mc.gameRenderer).cowclient$getFov(mc.gameRenderer.getCamera(), tick, true);
		for (Found f : storage) if (CowClient.on("StorageESP")) {
			if (!f.chest) box(ctx, f.pos, f.color.getAsInt());
			else {
				Vec3d v = new Vec3d(f.pos.getX(), f.pos.getY(), f.pos.getZ());
				box(ctx, v.add(0.0625, 0, 0.0625), v.add(0.9375, 0.875, 0.9375), f.color.getAsInt());
			}
		}
		for (Found f : blocks) {
			if (!CowClient.on("BlockESP")) break;
			box(ctx, f.pos, f.color.getAsInt());
			if (CowClient.get("BlockESP").get("Tracers") == 1) {
				double[] s = project(toCamera(Vec3d.ofCenter(f.pos)));
				if (s != null) line(ctx, ctx.getScaledWindowWidth() / 2.0, ctx.getScaledWindowHeight() / 2.0, s[0], s[1], f.color.getAsInt());
			}
		}

		for (Entity e : mc.world.getEntities()) {
			if (e == mc.player && !CowClient.on("Freecam")) continue;
			Vec3d p = e.getLerpedPos(tick);
			double w = e.getWidth() / 2, h = e.getHeight();
			Vec3d min = p.add(-w, 0, -w), max = p.add(w, h, w);
			String id = Registries.ENTITY_TYPE.getId(e.getType()).getPath();

			if (CowClient.on("StorageESP") && (id.contains("chest_") || id.equals("hopper_minecart"))) box(ctx, min, max, CowClient.get("StorageESP").get("Chests"));

			if (e instanceof PlayerEntity player && e != mc.player) {
				if (CowClient.on("PlayerESP")) box(ctx, min, max, CowClient.isFriend(player.getName().getString()) ? 0xFF40FF70 : CowClient.get("PlayerESP").get("Color"));
				if (CowClient.on("Tracers") && !CowClient.isFriend(player.getName().getString())) {
					double[] s = project(toCamera(p.add(0, h / 2, 0)));
					if (s != null) line(ctx, ctx.getScaledWindowWidth() / 2.0, ctx.getScaledWindowHeight() / 2.0, s[0], s[1], CowClient.get("Tracers").get("Color"));
				}
				if (CowClient.on("Nametags")) {
					Module tags = CowClient.get("Nametags");
					String s = player.getName().getString();
					if (CowClient.isFriend(s)) s = "[Friend] " + s;
					if (tags.get("Health") == 1) s += "  " + (int) Math.ceil(player.getHealth() + player.getAbsorptionAmount()) + " HP";
					nametag(ctx, p.add(0, h + 0.5, 0), s, player, tags);
				}
			} else if (e instanceof MobEntity) {
				String mobId = Registries.ENTITY_TYPE.getId(e.getType()).getPath();
				if (CowClient.on("ESP") && (CowClient.get("ESP").mobs.isEmpty() || CowClient.get("ESP").mobs.contains(mobId)))
					box(ctx, min, max, CowClient.get("ESP").get(e instanceof Monster ? "Hostile" : "Passive"));
			} else if (e instanceof ItemEntity item && CowClient.on("ItemESP")) {
				box(ctx, min, max, CowClient.get("ItemESP").get("Color"));
				if (CowClient.get("ItemESP").get("Labels") == 1) label(ctx, p.add(0, 0.6, 0), item.getStack().getName().getString() + " x" + item.getStack().getCount(), item.getStack(), 0xFFFFFFFF);
			}
		}
		overlay(ctx, mc);
		PvpHud.render(ctx, mc);
	}

	private static void overlay(DrawContext ctx, MinecraftClient mc) {
		var text = mc.textRenderer;
		if (CowClient.on("gui")) {
			Module gui = CowClient.get("gui");
			boolean leftSide = gui.get("Left side") == 1;
			if (gui.get("Watermark") == 1) ctx.drawText(text, "CowClient", 4, 4, CowClient.accent(), true);
			var active = CowClient.MODULES.stream().filter(m -> m.on && !m.name.equals("gui"))
					.sorted(Comparator.comparingInt((Module m) -> text.getWidth(m.name)).reversed()).toList();
			int y = leftSide ? 18 : 4;
			for (Module m : active) {
				int x = leftSide ? 6 : ctx.getScaledWindowWidth() - 6 - text.getWidth(m.name);
				ctx.fill(x - 3, y - 2, x + text.getWidth(m.name) + 3, y + 9, 0x90000000);
				ctx.drawText(text, m.name, x, y, CowClient.accent(), true);
				y += 11;
			}
		}
		if (CowClient.on("Info HUD")) {
			Module hud = CowClient.get("Info HUD");
			String info = "";
			if (hud.get("Coordinates") == 1) info += "XYZ " + mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ() + "   ";
			if (hud.get("FPS") == 1) info += mc.getCurrentFps() + " FPS";
			ctx.drawText(text, info, 4, ctx.getScaledWindowHeight() - 12, hud.get("Text color"), true);
		}
		if (CowClient.on("Armor HUD")) {
			Module m = CowClient.get("Armor HUD");
			int[] pos = m.pos(ctx.getScaledWindowWidth() / 2 + 10, ctx.getScaledWindowHeight() - m.get("Height"));
			int x = pos[0], y = pos[1];
			for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
				ItemStack stack = mc.player.getEquippedStack(slot);
				if (!stack.isEmpty()) {
					ctx.drawItem(stack, x, y);
					ctx.drawStackOverlay(text, stack, x, y);
				}
				x += 18;
			}
		}
	}

	// ---- 3D to screen ----

	/** Returns {right, up, forward} relative to the camera. */
	private static double[] toCamera(Vec3d world) {
		Vec3d d = world.subtract(camPos);
		double yaw = Math.toRadians(camYaw), pitch = Math.toRadians(camPitch);
		double right = -d.x * Math.cos(yaw) - d.z * Math.sin(yaw);
		double flat = -d.x * Math.sin(yaw) + d.z * Math.cos(yaw);
		double forward = flat * Math.cos(pitch) - d.y * Math.sin(pitch);
		double up = flat * Math.sin(pitch) + d.y * Math.cos(pitch);
		return new double[] { right, up, forward };
	}

	private static double[] project(double[] c) {
		if (c[2] < 0.05) return null;
		var window = MinecraftClient.getInstance().getWindow();
		double sf = window.getScaleFactor(), w = window.getFramebufferWidth() / sf, h = window.getFramebufferHeight() / sf;
		double scale = h / 2 / Math.tan(Math.toRadians(fov) / 2);
		return new double[] { w / 2 + c[0] / c[2] * scale, h / 2 - c[1] / c[2] * scale };
	}

	private static void box(DrawContext ctx, BlockPos p, int color) {
		Vec3d v = new Vec3d(p.getX(), p.getY(), p.getZ());
		box(ctx, v, v.add(1, 1, 1), color);
	}

	private static void box(DrawContext ctx, Vec3d a, Vec3d b, int color) {
		double[][] c = new double[8][];
		for (int i = 0; i < 8; i++)
			c[i] = toCamera(new Vec3d((i & 1) == 0 ? a.x : b.x, (i & 2) == 0 ? a.y : b.y, (i & 4) == 0 ? a.z : b.z));
		if (a.add(b).multiply(0.5).squaredDistanceTo(camPos) > 48 * 48) {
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

	private static void line(DrawContext ctx, double x1, double y1, double x2, double y2, int color) {
		int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
		if ((x1 < 0 && x2 < 0) || (y1 < 0 && y2 < 0) || (x1 > w && x2 > w) || (y1 > h && y2 > h)) return;
		float length = (float) Math.min(Math.hypot(x2 - x1, y2 - y1), 4000);
		var m = ctx.getMatrices();
		m.pushMatrix();
		m.translate((float) x1, (float) y1);
		m.rotate((float) Math.atan2(y2 - y1, x2 - x1));
		m.scale(length, 1f);
		ctx.fill(0, 0, 1, 1, color);
		m.popMatrix();
	}

	private static void nametag(DrawContext ctx, Vec3d at, String s, PlayerEntity player, Module tags) {
		double[] proj = project(toCamera(at));
		if (proj == null) return;
		var text = MinecraftClient.getInstance().textRenderer;
		int color = tags.get("Text color");
		int x = (int) proj[0], y = (int) proj[1] - 9;
		int width = text.getWidth(s);
		ctx.fill(x - width / 2 - 3, y - 2, x + width / 2 + 3, y + 9, 0xB0000000);
		ctx.drawText(text, s, x - width / 2, y, color, true);
		if (tags.get("Armor") == 0 && tags.get("Held item") == 0) return;
		int slots = (tags.get("Armor") == 1 ? 4 : 0) + (tags.get("Held item") == 1 ? 2 : 0);
		int ix = x - slots * 9;
		int iy = y + 11;
		if (tags.get("Armor") == 1) for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
			ItemStack stack = player.getEquippedStack(slot);
			if (!stack.isEmpty()) { ctx.drawItem(stack, ix, iy); ctx.drawStackOverlay(text, stack, ix, iy); }
			ix += 18;
		}
		if (tags.get("Held item") == 1) for (ItemStack stack : new ItemStack[] { player.getMainHandStack(), player.getOffHandStack() }) {
			if (!stack.isEmpty()) { ctx.drawItem(stack, ix, iy); ctx.drawStackOverlay(text, stack, ix, iy); }
			ix += 18;
		}
	}

	private static void label(DrawContext ctx, Vec3d at, String s, ItemStack icon, int color) {
		double[] p = project(toCamera(at));
		if (p == null) return;
		var text = MinecraftClient.getInstance().textRenderer;
		int w = text.getWidth(s), x = (int) p[0] - w / 2, y = (int) p[1];
		ctx.fill(x - 3, y - 2, x + w + 3, y + 10, 0xB0000000);
		ctx.drawText(text, s, x, y, color, true);
		if (!icon.isEmpty()) ctx.drawItem(icon, (int) p[0] - 8, y - 19);
	}
}
