package com.cowclient;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import com.cowclient.mixin.ClientAccessor;
import com.cowclient.mixin.LivingAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_1268;
import net.minecraft.class_1269;
import net.minecraft.class_1293;
import net.minecraft.class_1294;
import net.minecraft.class_1309;
import net.minecraft.class_1511;
import net.minecraft.class_1657;
import net.minecraft.class_1684;
import net.minecraft.class_1713;
import net.minecraft.class_1802;
import net.minecraft.class_239;
import net.minecraft.class_2561;
import net.minecraft.class_2680;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_3489;
import net.minecraft.class_3675;
import net.minecraft.class_3965;
import net.minecraft.class_3966;
import net.minecraft.class_7923;
import org.lwjgl.glfw.GLFW;

public class CowClient implements ClientModInitializer {
	public static final List<Module> MODULES = new ArrayList<>();
	public static final Set<String> BLOCKS = new LinkedHashSet<>(List.of("minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:ancient_debris"));
	public static final Set<String> FRIENDS = new LinkedHashSet<>();
	public static long lastHit;
	private static boolean middleWasDown;

	public static boolean isFriend(String name) { return FRIENDS.stream().anyMatch(name::equalsIgnoreCase); }

	public static void toggleFriend(String name) {
		if (name.isBlank()) return;
		if (!FRIENDS.removeIf(name::equalsIgnoreCase)) FRIENDS.add(name.trim());
		save();
	}

	public static String fakeName = "CowUser";
	private static long lastAttack, lastTotemCheck, lastPlace, pearlLanded;
	private static class_1684 pearlFlying;
	private static boolean shiftWasDown, gaveNightVision;
	private static double wheelDelta;

	// Stun Slam: fall onto an enemy while holding an axe, then swap to a mace for the finishing hit
	private static long stunAt, stunHitAt;
	private static int stunSlot = -1, stunTarget = -1;
	private static boolean stunHit;

	static {
		add("Triggerbot", "Combat", "iron_sword", "Attacks what your crosshair is on").bool("Players only", false).number("Extra delay (ms)", 0, 0, 1000).number("Charge needed %", 100, 50, 100);
		add("AutoTotem", "Combat", "totem_of_undying", "Keeps a totem in your off hand").number("Below health", 20, 1, 20).number("Check every (ms)", 0, 0, 500);
		add("PlayerESP", "ESP", "diamond_chestplate", "Boxes around players").color("Color", 0xFF4040);
		add("ESP", "ESP", "zombie_head", "Boxes around mobs").color("Hostile", 0xFF9030).color("Passive", 0x50FF70);
		add("ItemESP", "ESP", "diamond", "Shows dropped items").color("Color", 0x40E0FF).bool("Labels", true);
		add("StorageESP", "ESP", "chest", "Chests, shulkers, barrels and more").number("Reach (chunks)", 24, 1, 32)
				.color("Chests", 0xFFAA00).color("Ender chests", 0xB050FF).color("Shulkers", 0xFF55CC).color("Barrels", 0xC08040)
				.color("Furnaces", 0xAAAAAA).color("Hoppers etc.", 0x55DDFF).color("Other storage", 0x55FF88);
		add("BlockESP", "ESP", "diamond_ore", "Blocks picked in the Blocks tab").number("Reach (chunks)", 24, 1, 32).number("Max boxes", 800, 50, 2000).bool("Tracers", false);
		add("Tracers", "ESP", "arrow", "Lines to players").color("Color", 0xFF4040);
		add("Nametags", "Visuals", "name_tag", "Name, health, armor and held item").bool("Health", true).bool("Armor", true).bool("Held item", true).color("Text color", 0xFFFFFF);
		add("NameProtect", "Visuals", "writable_book", "Hides your name on your screen");
		add("Freecam", "Visuals", "ender_eye", "Fly the camera, body stays put").number("Speed", 12, 2, 60);
		add("Fullbright", "Visuals", "glowstone", "See in the dark");
		add("Zoom", "Visuals", "spyglass", "Hold its key to zoom").number("Amount", 4, 2, 12);
		add("gui", "Visuals", "item_frame", "Shows enabled cheats on screen").color("Theme color", 0xFF7EB6).bool("Left side", false).bool("Watermark", true);
		add("Info HUD", "Visuals", "compass", "Coordinates and FPS").bool("Coordinates", true).bool("FPS", true).color("Text color", 0xFFFFFF);
		add("Armor HUD", "Visuals", "golden_helmet", "Armor and durability").number("Height", 58, 20, 200);
		add("Rainbow", "Visuals", "amethyst_shard", "Rainbow theme color").number("Seconds per cycle", 4, 1, 20);
		add("HUD Editor", "Visuals", "painting", "Opens a screen to drag your HUD elements where you want");
		add("AutoSprint", "Player", "leather_boots", "Sprints when you walk forward");
		add("AutoTool", "Player", "diamond_pickaxe", "Picks the fastest hotbar tool");
		add("AutoRespawn", "Player", "red_bed", "Respawns instantly");
		add("CrystalOptimizer", "Optimize", "end_crystal", "Hit crystals vanish instantly");
		add("FastCrystal", "Optimize", "obsidian", "No delay placing crystals");
		add("NoMissDelay", "Optimize", "diamond_sword", "No pause after a missed swing");
		add("NoJumpDelay", "Optimize", "rabbit_foot", "Jump again with no delay");
		add("ShieldBreaker", "Optimize", "diamond_axe", "Swaps to an axe on blocking players");
		add("FastPlace", "Optimize", "cobblestone", "No delay placing blocks").number("Blocks per second", 20, 5, 40);
		add("PearlCatch", "Optimize", "wind_charge", "Throws a wind charge right after your pearl lands").number("Delay (ms)", 150, 0, 500);
		add("MiddleClickFriend", "Combat", "cake", "Middle click a player to add or remove them");
		add("TargetHUD", "Visuals", "netherite_sword", "Health and gear of who you're fighting");
		add("Crosshair", "Visuals", "target", "Custom crosshair").number("Style", 1, 1, 3).color("Color", 0x50FF90);
		add("Hitmarker", "Visuals", "arrow", "Flashes when you hit").color("Color", 0xFFFFFF);
		add("Keystrokes", "Visuals", "lever", "Shows WASD and clicks");
		add("ItemCounter", "Visuals", "golden_apple", "Totems, pearls, apples and crystals left");
		add("Stun Slam", "Binds", "piston", "While falling, hitting an entity with an axe swaps to your mace and attacks").number("Fall distance", 3, 1, 20).number("Hit delay (ms)", 150, 0, 1000).number("Swap back after (ms)", 150, 50, 600);
		for (int i = 1; i <= 5; i++) {
			Module legacy = add("Double Bind " + i, "Binds", "tripwire_hook", "Legacy bind configuration");
			legacy.hidden = true;
		}
		addActionBind("Hit", 0);
		addActionBind("Jump", 1);
		addActionBind("Sneak", 2);
		addActionBind("Sprint", 3);
		addActionBind("Use", 4);
		get("MiddleClickFriend").on = true;
		get("gui").on = true;
		get("Zoom").key = GLFW.GLFW_KEY_C;
		get("ESP").mobs.addAll(List.of("zombie", "skeleton", "creeper", "spider", "enderman", "cow", "pig", "sheep", "chicken", "villager"));
	}

	private static Module add(String n, String t, String i, String d) {
		Module m = new Module(n, t, i, d, t.equals("ESP") && i.equals("zombie_head"));
		MODULES.add(m);
		return m;
	}

	private static void addActionBind(String name, int action) {
		Module m = add(name, "Binds", "tripwire_hook", "Each key triggers this action; right-click a key in settings to remove it");
		m.actionBind = true;
		m.action = action;
	}

	/** Custom BlockESP colors, by block id. */
	public static final Map<String, Integer> BLOCK_COLORS = new HashMap<>();

	public static int blockColor(String id) {
		Integer c = BLOCK_COLORS.get(id);
		if (c != null) return c;
		if (id.contains("diamond")) return 0xFF30F0FF;
		if (id.contains("emerald")) return 0xFF30FF60;
		if (id.contains("gold")) return 0xFFFFE030;
		if (id.contains("iron")) return 0xFFFFC0A0;
		if (id.contains("redstone")) return 0xFFFF3030;
		if (id.contains("lapis")) return 0xFF4070FF;
		if (id.contains("debris")) return 0xFFFF7030;
		if (id.contains("copper")) return 0xFFFF9050;
		int map = class_7923.field_41175.method_63535(class_2960.method_60654(id)).method_26403().field_16011;
		// mix with white so dark blocks stay visible
		return 0xFF000000 | (((map >> 1) & 0x7F7F7F) + 0x7F7F7F);
	}

	public static Module get(String name) {
		for (Module m : MODULES) if (m.name.equals(name)) return m;
		throw new IllegalArgumentException(name);
	}

	public static boolean on(String name) { return get(name).on; }

	public static int accent() {
		if (!on("Rainbow")) return get("gui").get("Theme color");
		long period = get("Rainbow").get("Seconds per cycle") * 1000L;
		return 0xFF000000 | java.awt.Color.HSBtoRGB((System.currentTimeMillis() % period) / (float) period, 0.55f, 1f);
	}

	public static void toggle(Module m) {
		m.on = !m.on;
		if (m.name.equals("Freecam")) Freecam.set(m.on);
		save();
	}

	@Override
	public void onInitializeClient() {
		load();
		ResourceManagerHelper.registerBuiltinResourcePack(class_2960.method_60655("cowclient", "cowpvp"),
				FabricLoader.getInstance().getModContainer("cowclient").orElseThrow(),
				class_2561.method_43470("CowClient PvP textures"), ResourcePackActivationType.NORMAL);
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			// with weakness the hit may not break it, so leave the crystal alone
			if (world.method_8608() && on("CrystalOptimizer") && entity instanceof class_1511
					&& !player.method_6059(class_1294.field_5911)) entity.method_31472();
			if (world.method_8608()) {
				lastHit = System.currentTimeMillis();
				if (on("Stun Slam") && player.field_6017 >= get("Stun Slam").get("Fall distance")
						&& player.method_6047().method_31573(class_3489.field_42612) && stunAt == 0) {
					for (int i = 0; i < 9; i++) if (player.method_31548().method_5438(i).method_31574(class_1802.field_49814)) {
						stunSlot = player.method_31548().method_67532();
						player.method_31548().method_61496(i);
						stunTarget = entity.method_5628();
						stunAt = System.currentTimeMillis();
						break;
					}
				}
			}
			return class_1269.field_5811;
		});
		ClientTickEvents.END_CLIENT_TICK.register(CowClient::tick);
		HudElementRegistry.addLast(class_2960.method_60655("cowclient", "hud"),
				(context, counter) -> Hud.render(context, counter.method_60637(false)));
	}

	private static void tick(class_310 mc) {
		boolean shift = class_3675.method_15987(mc.method_22683(), GLFW.GLFW_KEY_RIGHT_SHIFT);
		if (shift && !shiftWasDown && mc.field_1755 == null) mc.method_1507(new ClickGui());
		shiftWasDown = shift;

		List<Integer> actionTriggers = new ArrayList<>();
		for (Module m : MODULES) {
			if (m.hidden) continue;
			if (m.actionBind) {
				Set<Integer> downNow = new HashSet<>();
				boolean triggered = false;
				boolean handledByGame = false;
				for (int code : m.binds) {
					if (isBindingPressed(code, mc)) {
						downNow.add(code);
						if (!m.bindsDown.contains(code)) {
							triggered = true;
							if ((m.action == 0 && code == 1000) || (m.action == 4 && code == 1001))
								handledByGame = true;
						}
					}
				}
				m.bindsDown.clear();
				m.bindsDown.addAll(downNow);
				if (mc.field_1755 == null && mc.field_1724 != null && triggered && !handledByGame)
					actionTriggers.add(m.action);
				continue;
			}
			boolean down = bindingPressed(m, 1, mc);
			boolean down2 = bindingPressed(m, 2, mc);
			boolean down3 = bindingPressed(m, 3, mc);
			boolean ready = mc.field_1755 == null && mc.field_1724 != null;
			boolean quick = !m.name.equals("Zoom");
			if (ready && quick) {
				if (down && !m.keyDown) toggle(m);
				if (down2 && !m.key2Down) toggle(m);
				if (down3 && !m.key3Down) toggle(m);
			}
			m.keyDown = down; m.key2Down = down2; m.key3Down = down3;
		}

		if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1761 == null) {
			if (on("Freecam")) { get("Freecam").on = false; Freecam.set(false); }
			Hud.clear();
			return;
		}
		var p = mc.field_1724;
		for (int action : actionTriggers) performAction(mc, p, action);
		if (on("AutoRespawn") && p.method_29504()) p.method_7331();
		Freecam.tick();
		Hud.scan(mc);
		if (on("PearlCatch")) {
			var found = mc.field_1687.method_8390(class_1684.class, p.method_5829().method_1014(64), e -> e.method_24921() == p);
			if (!found.isEmpty()) pearlFlying = found.get(0);
			else if (pearlFlying != null) { pearlLanded = System.currentTimeMillis(); pearlFlying = null; }
		}

		if (on("Fullbright")) {
			p.method_6092(new class_1293(class_1294.field_5925, 400, 0, false, false, false));
			gaveNightVision = true;
		} else if (gaveNightVision) {
			p.method_6016(class_1294.field_5925);
			gaveNightVision = false;
		}

		if (mc.field_1755 != null || on("Freecam")) return;

		boolean middle = mc.field_1690.field_1871.method_1434();
		if (middle && !middleWasDown && on("MiddleClickFriend") && mc.field_1765 instanceof class_3966 look
				&& look.method_17782() instanceof class_1657 other) toggleFriend(other.method_5477().getString());
		middleWasDown = middle;

		if (on("NoMissDelay")) ((ClientAccessor) mc).cowclient$setAttackCooldown(0);
		if (on("NoJumpDelay")) ((LivingAccessor) p).cowclient$setJumpingCooldown(0);
		if (on("FastCrystal") && p.method_6047().method_31574(class_1802.field_8301)) ((ClientAccessor) mc).cowclient$setItemUseCooldown(0);

		if (stunTarget >= 0 && !stunHit && System.currentTimeMillis() - stunAt >= get("Stun Slam").get("Hit delay (ms)")) {
			var target = mc.field_1687.method_8469(stunTarget);
			if (target instanceof class_1309 living) {
				mc.field_1761.method_2918(p, living);
				p.method_6104(class_1268.field_5808);
			}
			stunHit = true;
			stunHitAt = System.currentTimeMillis();
		}
		if (stunHit && System.currentTimeMillis() - stunHitAt >= get("Stun Slam").get("Swap back after (ms)")) {
			if (stunSlot >= 0) p.method_31548().method_61496(stunSlot);
			stunAt = 0; stunTarget = -1; stunSlot = -1; stunHit = false;
		}

		if (on("PearlCatch") && pearlFlying != null && !mc.field_1724.method_6030().method_31574(class_1802.field_49098)
				&& System.currentTimeMillis() - pearlLanded >= get("PearlCatch").get("Delay (ms)") && pearlLanded > 0) {
			for (int i = 0; i < 9; i++) if (p.method_31548().method_5438(i).method_31574(class_1802.field_49098)) {
				p.method_31548().method_61496(i);
				mc.field_1761.method_2919(p, class_1268.field_5808);
				p.method_6104(class_1268.field_5808);
				pearlFlying = null; pearlLanded = 0;
				break;
			}
		}

		if (on("ShieldBreaker") && mc.field_1765 instanceof class_3966 aim
				&& aim.method_17782() instanceof class_1657 enemy && enemy.method_6039() && !isFriend(enemy.method_5477().getString())) {
			for (int i = 0; i < 9; i++) {
				if (!p.method_31548().method_5438(i).method_31573(class_3489.field_42612)) continue;
				p.method_31548().method_61496(i);
				break;
			}
		}

		if (on("AutoSprint") && mc.field_1690.field_1894.method_1434() && !p.method_5715() && !p.field_5976
				&& p.method_7344().method_7586() > 6) p.method_5728(true);

		if (on("AutoTotem") && System.currentTimeMillis() - lastTotemCheck >= get("AutoTotem").get("Check every (ms)")
				&& p.method_6032() <= get("AutoTotem").get("Below health") && !p.method_6079().method_31574(class_1802.field_8288)) {
			lastTotemCheck = System.currentTimeMillis();
			for (int i = 0; i < 36; i++) {
				if (!p.method_31548().method_5438(i).method_31574(class_1802.field_8288)) continue;
				// hotbar slots are 36-44 in the inventory screen, button 40 = off hand
				mc.field_1761.method_2906(p.field_7498.field_7763, i < 9 ? i + 36 : i, 40, class_1713.field_7791, p);
				break;
			}
		}

		if (on("FastPlace") && mc.field_1690.field_1904.method_1434()) {
			long gap = 1000L / get("FastPlace").get("Blocks per second");
			if (System.currentTimeMillis() - lastPlace >= gap) {
				((ClientAccessor) mc).cowclient$setItemUseCooldown(0);
				lastPlace = System.currentTimeMillis();
			}
		}

		if (on("AutoTool") && mc.field_1690.field_1886.method_1434() && mc.field_1765 instanceof class_3965 hit
				&& hit.method_17783() == class_239.class_240.field_1332) {
			class_2680 state = mc.field_1687.method_8320(hit.method_17777());
			int best = p.method_31548().method_67532();
			float speed = p.method_31548().method_5438(best).method_7924(state);
			for (int i = 0; i < 9; i++) {
				float s = p.method_31548().method_5438(i).method_7924(state);
				if (s > speed) { speed = s; best = i; }
			}
			p.method_31548().method_61496(best);
		}

		if (on("Triggerbot") && !p.method_6115() && mc.field_1765 instanceof class_3966 hit
				&& hit.method_17782() instanceof class_1309 target && target.method_5805()
				&& !(target instanceof class_1657 && isFriend(target.method_5477().getString()))
				&& (get("Triggerbot").get("Players only") == 0 || target instanceof class_1657)
				&& p.method_7261(0.5f) >= get("Triggerbot").get("Charge needed %") / 100f
				&& System.currentTimeMillis() - lastAttack >= get("Triggerbot").get("Extra delay (ms)")) {
			lastAttack = System.currentTimeMillis();
			mc.field_1761.method_2918(p, target);
			p.method_6104(class_1268.field_5808);
		}

		wheelDelta = 0;
	}

	private static void performAction(class_310 mc, net.minecraft.class_746 p, int action) {
		switch (action) {
			case 0 -> {
				if (mc.field_1765 instanceof class_3966 hit && hit.method_17782() instanceof class_1309 living) {
					mc.field_1761.method_2918(p, living);
					p.method_6104(class_1268.field_5808);
				} else if (mc.field_1765 instanceof class_3965 hit && mc.field_1761 != null) {
					mc.field_1761.method_2910(hit.method_17777(), hit.method_17780());
				}
			}
			case 1 -> p.method_6043();
			case 2 -> p.method_5660(!p.method_5715());
			case 3 -> p.method_5728(!p.method_5624());
			case 4 -> {
				if (mc.field_1765 instanceof class_3965 hit) mc.field_1761.method_2896(p, class_1268.field_5808, hit);
				else mc.field_1761.method_2919(p, class_1268.field_5808);
			}
		}
	}

	private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("cowclient.properties"); }

	public static void save() {
		Properties out = new Properties();
		for (Module m : MODULES) {
			out.setProperty(m.name, String.valueOf(m.on));
			out.setProperty(m.name + ".key", String.valueOf(m.key));
			out.setProperty(m.name + ".key2", String.valueOf(m.key2));
			out.setProperty(m.name + ".key3", String.valueOf(m.key3));
			if (m.actionBind && !m.binds.isEmpty()) {
				StringJoiner keys = new StringJoiner(",");
				for (int code : m.binds) keys.add(String.valueOf(code));
				out.setProperty(m.name + ".binds", keys.toString());
			}
			for (var s : m.settings) out.setProperty(m.name + "." + s.name, String.valueOf(s.value));
			if (!m.mobs.isEmpty()) out.setProperty("mobs." + m.name, String.join(",", m.mobs));
			if (!m.actions.isEmpty()) {
				StringBuilder sb = new StringBuilder();
				for (int a : m.actions) sb.append(a).append(',');
				out.setProperty(m.name + ".actions", sb.toString());
			}
			if (m.posX != Integer.MIN_VALUE) { out.setProperty(m.name + ".posX", String.valueOf(m.posX)); out.setProperty(m.name + ".posY", String.valueOf(m.posY)); }
		}
		BLOCK_COLORS.forEach((id, c) -> out.setProperty("color." + id, String.valueOf(c)));
		out.setProperty("fakeName", fakeName);
		out.setProperty("friends", String.join(",", FRIENDS));
		out.setProperty("blocks", String.join(",", BLOCKS));
		try (Writer w = Files.newBufferedWriter(file())) { out.store(w, "CowClient"); }
		catch (IOException ignored) { }
	}

	private static int number(Properties in, String key, int fallback) {
		try { return Integer.parseInt(in.getProperty(key, String.valueOf(fallback))); }
		catch (NumberFormatException e) { return fallback; }
	}

	private static void load() {
		if (!Files.exists(file())) return;
		Properties in = new Properties();
		try (Reader r = Files.newBufferedReader(file())) { in.load(r); }
		catch (IOException e) { return; }
		for (Module m : MODULES) {
			if (!m.name.equals("Freecam")) m.on = Boolean.parseBoolean(in.getProperty(m.name, String.valueOf(m.on)));
			m.key = number(in, m.name + ".key", m.key);
			m.key2 = number(in, m.name + ".key2", m.key2);
			m.key3 = number(in, m.name + ".key3", m.key3);
			for (var s : m.settings) s.value = number(in, m.name + "." + s.name, s.value);
		}
		for (String k : in.stringPropertyNames()) {
			if (k.startsWith("color.")) BLOCK_COLORS.put(k.substring(6), number(in, k, -1));
			if (k.startsWith("mobs.")) {
				get(k.substring(5)).mobs.clear();
				for (String s : in.getProperty(k).split(",")) if (!s.isEmpty()) get(k.substring(5)).mobs.add(s);
			}
			if (k.endsWith(".actions")) {
				Module am = get(k.substring(0, k.length() - 8));
				am.actions.clear();
				for (String s : in.getProperty(k).split(",")) if (!s.isEmpty()) am.actions.add(Integer.parseInt(s));
			}
			if (k.endsWith(".binds")) {
				Module bm = get(k.substring(0, k.length() - 6));
				if (bm.actionBind) {
					bm.binds.clear();
					for (String s : in.getProperty(k).split(",")) if (!s.isEmpty()) {
						int code = Integer.parseInt(s);
						if (!bm.binds.contains(code)) bm.binds.add(code);
					}
				}
			}
			if (k.endsWith(".posX")) get(k.substring(0, k.length() - 5)).posX = number(in, k, Integer.MIN_VALUE);
			if (k.endsWith(".posY")) get(k.substring(0, k.length() - 5)).posY = number(in, k, 0);
		}
		fakeName = in.getProperty("fakeName", fakeName);
		for (String f : in.getProperty("friends", "").split(",")) if (!f.isEmpty()) FRIENDS.add(f);
		if (in.containsKey("blocks")) {
			BLOCKS.clear();
			for (String s : in.getProperty("blocks").split(",")) if (!s.isEmpty()) BLOCKS.add(s);
		}
		if (migrateLegacyBinds()) save();
	}

	private static boolean migrateLegacyBinds() {
		boolean changed = false;
		Set<Integer> configuredActions = new HashSet<>();
		for (Module m : MODULES) if (m.actionBind && !m.binds.isEmpty()) configuredActions.add(m.action);
		for (int i = 1; i <= 5; i++) {
			Module legacy = get("Double Bind " + i);
			for (int action : legacy.actions) {
				Module target = null;
				for (Module m : MODULES) if (m.actionBind && m.action == action) { target = m; break; }
				if (target == null || configuredActions.contains(action)) continue;
				for (int code : new int[] { legacy.key, legacy.key2, legacy.key3 }) {
					if (code >= 0 && !target.binds.contains(code)) {
						target.binds.add(code);
						changed = true;
					}
				}
			}
			if (!legacy.actions.isEmpty()) {
				legacy.actions.clear();
				changed = true;
			}
		}
		return changed;
	}

	public static void setWheelDelta(double delta) { wheelDelta = delta; }

	public static boolean bindingPressed(Module m, int slot, class_310 mc) {
		int code = slot == 1 ? m.key : slot == 2 ? m.key2 : m.key3;
		return isBindingPressed(code, mc);
	}

	private static boolean isBindingPressed(int code, class_310 mc) {
		if (code >= 2000) return wheelDelta != 0 && (code == 2000 ? wheelDelta > 0 : wheelDelta < 0);
		if (code >= 1000) return GLFW.glfwGetMouseButton(mc.method_22683().method_4490(), code - 1000) == GLFW.GLFW_PRESS;
		return code >= 0 && class_3675.method_15987(mc.method_22683(), code);
	}

	public static String bindingName(int code) {
		if (code < 0) return "none";
		if (code == 2000) return "Mouse wheel up";
		if (code == 2001) return "Mouse wheel down";
		if (code >= 1000) return "Mouse " + (code - 1000 + 1);
		return class_3675.class_307.field_1668.method_1447(code).method_27445().getString();
	}
}
