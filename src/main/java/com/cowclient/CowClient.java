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
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PiercingWeaponComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.util.hit.HitResult;
import net.minecraft.text.Text;
import net.minecraft.block.BlockState;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.registry.Registries;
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
	private static EnderPearlEntity pearlFlying;
	private static boolean shiftWasDown, gaveNightVision;
	private static double wheelDelta;

	// Stun Slam: fall onto an enemy while holding an axe, then swap to a mace for the finishing hit
	private static long stunAt, stunHitAt;
	private static int stunSlot = -1, stunTarget = -1;
	private static boolean stunHit;
	private static ClientPlayerEntity pendingLungePlayer;
	private static int pendingLungeOriginalSlot = -1;
	private static int pendingLungeSpearSlot = -1;
	private static int pendingLungeTicks;
	private static boolean lungeAttackWasDown;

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
		add("Lunge Swap", "Binds", "trident", "Uses a Lunge spear's piercing attack when you attack an entity").number("Swap delay (ms)", 0, 0, 1000);
		get("MiddleClickFriend").on = true;
		get("gui").on = true;
		get("Zoom").key = GLFW.GLFW_KEY_C;
	}

	private static Module add(String n, String t, String i, String d) {
		Module m = new Module(n, t, i, d, t.equals("ESP") && i.equals("zombie_head"));
		MODULES.add(m);
		return m;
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
		int map = Registries.BLOCK.get(Identifier.of(id)).getDefaultMapColor().color;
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
		ResourceManagerHelper.registerBuiltinResourcePack(Identifier.of("cowclient", "cowpvp"),
				FabricLoader.getInstance().getModContainer("cowclient").orElseThrow(),
				Text.literal("CowClient PvP textures"), ResourcePackActivationType.NORMAL);
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			// with weakness the hit may not break it, so leave the crystal alone
			if (world.isClient() && on("CrystalOptimizer") && entity instanceof EndCrystalEntity
					&& !player.hasStatusEffect(StatusEffects.WEAKNESS)) entity.discard();
			if (world.isClient() && player instanceof ClientPlayerEntity clientPlayer) {
				if (on("Lunge Swap") && handleLungeSwap(MinecraftClient.getInstance(), clientPlayer, entity)) {
					lungeAttackWasDown = MinecraftClient.getInstance().options.attackKey.isPressed();
					return ActionResult.FAIL;
				}
				lastHit = System.currentTimeMillis();
				if (on("Stun Slam") && player.fallDistance >= get("Stun Slam").get("Fall distance")
						&& player.getMainHandStack().isIn(ItemTags.AXES) && stunAt == 0) {
					for (int i = 0; i < 9; i++) if (player.getInventory().getStack(i).isOf(Items.MACE)) {
						stunSlot = player.getInventory().getSelectedSlot();
						player.getInventory().setSelectedSlot(i);
						stunTarget = entity.getId();
						stunAt = System.currentTimeMillis();
						break;
					}
				}
			}
			return ActionResult.PASS;
		});
		ClientTickEvents.END_CLIENT_TICK.register(CowClient::tick);
		HudElementRegistry.addLast(Identifier.of("cowclient", "hud"),
				(context, counter) -> Hud.render(context, counter.getTickProgress(false)));
	}

	private static void tick(MinecraftClient mc) {
		boolean shift = InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT);
		if (shift && !shiftWasDown && mc.currentScreen == null) mc.setScreen(new ClickGui());
		shiftWasDown = shift;

		List<Integer> actionTriggers = new ArrayList<>();
		for (Module m : MODULES) {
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
				if (mc.currentScreen == null && mc.player != null && triggered && !handledByGame)
					actionTriggers.add(m.action);
				continue;
			}
			boolean down = bindingPressed(m, 1, mc);
			boolean down2 = bindingPressed(m, 2, mc);
			boolean down3 = bindingPressed(m, 3, mc);
			boolean ready = mc.currentScreen == null && mc.player != null;
			boolean quick = !m.name.equals("Zoom");
			if (ready && quick) {
				if (down && !m.keyDown) toggle(m);
				if (down2 && !m.key2Down) toggle(m);
				if (down3 && !m.key3Down) toggle(m);
			}
			m.keyDown = down; m.key2Down = down2; m.key3Down = down3;
		}

		if (mc.player == null || mc.world == null || mc.interactionManager == null) {
			clearPendingLunge();
			lungeAttackWasDown = false;
			if (on("Freecam")) { get("Freecam").on = false; Freecam.set(false); }
			Hud.clear();
			return;
		}
		var p = mc.player;
		advancePendingLunge(mc, p);
		boolean attackDown = mc.options.attackKey.isPressed();
		if (mc.currentScreen == null && !on("Freecam") && on("Lunge Swap")
				&& attackDown && !lungeAttackWasDown
				&& mc.crosshairTarget instanceof EntityHitResult hit)
			handleLungeSwap(mc, p, hit.getEntity());
		lungeAttackWasDown = attackDown;
		for (int action : actionTriggers) performAction(mc, p, action);
		if (on("AutoRespawn") && p.isDead()) p.requestRespawn();
		Freecam.tick();
		Hud.scan(mc);
		if (on("PearlCatch")) {
			var found = mc.world.getEntitiesByClass(EnderPearlEntity.class, p.getBoundingBox().expand(64), e -> e.getOwner() == p);
			if (!found.isEmpty()) pearlFlying = found.get(0);
			else if (pearlFlying != null) { pearlLanded = System.currentTimeMillis(); pearlFlying = null; }
		}

		if (on("Fullbright")) {
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, false, false, false));
			gaveNightVision = true;
		} else if (gaveNightVision) {
			p.removeStatusEffect(StatusEffects.NIGHT_VISION);
			gaveNightVision = false;
		}

		if (mc.currentScreen != null || on("Freecam")) return;

		boolean middle = mc.options.pickItemKey.isPressed();
		if (middle && !middleWasDown && on("MiddleClickFriend") && mc.crosshairTarget instanceof EntityHitResult look
				&& look.getEntity() instanceof PlayerEntity other) toggleFriend(other.getName().getString());
		middleWasDown = middle;

		if (on("NoMissDelay")) ((ClientAccessor) mc).cowclient$setAttackCooldown(0);
		if (on("NoJumpDelay")) ((LivingAccessor) p).cowclient$setJumpingCooldown(0);
		if (on("FastCrystal") && p.getMainHandStack().isOf(Items.END_CRYSTAL)) ((ClientAccessor) mc).cowclient$setItemUseCooldown(0);

		if (stunTarget >= 0 && !stunHit && System.currentTimeMillis() - stunAt >= get("Stun Slam").get("Hit delay (ms)")) {
			var target = mc.world.getEntityById(stunTarget);
			if (target instanceof LivingEntity living) {
				mc.interactionManager.attackEntity(p, living);
				p.swingHand(Hand.MAIN_HAND);
			}
			stunHit = true;
			stunHitAt = System.currentTimeMillis();
		}
		if (stunHit && System.currentTimeMillis() - stunHitAt >= get("Stun Slam").get("Swap back after (ms)")) {
			if (stunSlot >= 0) p.getInventory().setSelectedSlot(stunSlot);
			stunAt = 0; stunTarget = -1; stunSlot = -1; stunHit = false;
		}

		if (on("PearlCatch") && pearlFlying != null && !mc.player.getActiveItem().isOf(Items.WIND_CHARGE)
				&& System.currentTimeMillis() - pearlLanded >= get("PearlCatch").get("Delay (ms)") && pearlLanded > 0) {
			for (int i = 0; i < 9; i++) if (p.getInventory().getStack(i).isOf(Items.WIND_CHARGE)) {
				p.getInventory().setSelectedSlot(i);
				mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
				p.swingHand(Hand.MAIN_HAND);
				pearlFlying = null; pearlLanded = 0;
				break;
			}
		}

		if (on("ShieldBreaker") && mc.crosshairTarget instanceof EntityHitResult aim
				&& aim.getEntity() instanceof PlayerEntity enemy && enemy.isBlocking() && !isFriend(enemy.getName().getString())) {
			for (int i = 0; i < 9; i++) {
				if (!p.getInventory().getStack(i).isIn(ItemTags.AXES)) continue;
				p.getInventory().setSelectedSlot(i);
				break;
			}
		}

		if (on("AutoSprint") && mc.options.forwardKey.isPressed() && !p.isSneaking() && !p.horizontalCollision
				&& p.getHungerManager().getFoodLevel() > 6) p.setSprinting(true);

		if (on("AutoTotem") && System.currentTimeMillis() - lastTotemCheck >= get("AutoTotem").get("Check every (ms)")
				&& p.getHealth() <= get("AutoTotem").get("Below health") && !p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
			lastTotemCheck = System.currentTimeMillis();
			for (int i = 0; i < 36; i++) {
				if (!p.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) continue;
				// hotbar slots are 36-44 in the inventory screen, button 40 = off hand
				mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, i < 9 ? i + 36 : i, 40, SlotActionType.SWAP, p);
				break;
			}
		}

		if (on("FastPlace") && mc.options.useKey.isPressed()) {
			long gap = 1000L / get("FastPlace").get("Blocks per second");
			if (System.currentTimeMillis() - lastPlace >= gap) {
				((ClientAccessor) mc).cowclient$setItemUseCooldown(0);
				lastPlace = System.currentTimeMillis();
			}
		}

		if (on("AutoTool") && mc.options.attackKey.isPressed() && mc.crosshairTarget instanceof BlockHitResult hit
				&& hit.getType() == HitResult.Type.BLOCK) {
			BlockState state = mc.world.getBlockState(hit.getBlockPos());
			int best = p.getInventory().getSelectedSlot();
			float speed = p.getInventory().getStack(best).getMiningSpeedMultiplier(state);
			for (int i = 0; i < 9; i++) {
				float s = p.getInventory().getStack(i).getMiningSpeedMultiplier(state);
				if (s > speed) { speed = s; best = i; }
			}
			p.getInventory().setSelectedSlot(best);
		}

		if (on("Triggerbot") && !p.isUsingItem() && mc.crosshairTarget instanceof EntityHitResult hit
				&& hit.getEntity() instanceof LivingEntity target && target.isAlive()
				&& !(target instanceof PlayerEntity && isFriend(target.getName().getString()))
				&& (get("Triggerbot").get("Players only") == 0 || target instanceof PlayerEntity)
				&& p.getAttackCooldownProgress(0.5f) >= get("Triggerbot").get("Charge needed %") / 100f
				&& System.currentTimeMillis() - lastAttack >= get("Triggerbot").get("Extra delay (ms)")) {
			lastAttack = System.currentTimeMillis();
			mc.interactionManager.attackEntity(p, target);
			p.swingHand(Hand.MAIN_HAND);
		}

		wheelDelta = 0;
	}

	private static boolean handleLungeSwap(MinecraftClient mc, ClientPlayerEntity player, net.minecraft.entity.Entity target) {
		if (mc.crosshairTarget instanceof BlockHitResult) return false;
		if (target instanceof PlayerEntity other && isFriend(other.getName().getString())) return true;
		if (stunAt != 0) return false;
		if (pendingLungePlayer != null) return true;

		RegistryEntry<Enchantment> lunge = mc.world.getRegistryManager()
				.getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(Enchantments.LUNGE).orElse(null);
		if (lunge == null) return false;

		int slot = findLungeSpear(player, lunge);
		if (slot < 0) return false;

		ItemStack spear = player.getInventory().getStack(slot);
		if (spear.get(DataComponentTypes.PIERCING_WEAPON) == null
				|| player.getItemCooldownManager().isCoolingDown(spear)) return false;

		int original = player.getInventory().getSelectedSlot();
		int delayTicks = (get("Lunge Swap").get("Swap delay (ms)") + 49) / 50;
		if (delayTicks > 0) {
			pendingLungePlayer = player;
			pendingLungeOriginalSlot = original;
			pendingLungeSpearSlot = slot;
			pendingLungeTicks = delayTicks;
			return true;
		}

		return performLungeSwap(mc, player, original, slot, lunge);
	}

	private static int findLungeSpear(ClientPlayerEntity player, RegistryEntry<Enchantment> lunge) {
		for (int slot = 0; slot < 9; slot++) {
			ItemStack stack = player.getInventory().getStack(slot);
			if (stack.get(DataComponentTypes.PIERCING_WEAPON) != null
					&& EnchantmentHelper.getLevel(lunge, stack) > 0) return slot;
		}
		return -1;
	}

	private static void advancePendingLunge(MinecraftClient mc, ClientPlayerEntity player) {
		if (pendingLungePlayer == null) return;
		if (!on("Lunge Swap")
				|| pendingLungePlayer != player
				|| mc.currentScreen != null
				|| mc.interactionManager == null
				|| mc.getNetworkHandler() == null
				|| stunAt != 0) {
			clearPendingLunge();
			return;
		}

		if (pendingLungeTicks > 0 && --pendingLungeTicks > 0) return;
		int original = pendingLungeOriginalSlot;
		int spearSlot = pendingLungeSpearSlot;
		clearPendingLunge();

		RegistryEntry<Enchantment> lunge = mc.world.getRegistryManager()
				.getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(Enchantments.LUNGE).orElse(null);
		if (lunge != null) performLungeSwap(mc, player, original, spearSlot, lunge);
	}

	private static boolean performLungeSwap(
			MinecraftClient mc,
			ClientPlayerEntity player,
			int original,
			int slot,
			RegistryEntry<Enchantment> lunge) {
		if (player.getInventory().getSelectedSlot() != original
				|| slot < 0 || slot > 8
				|| slot == original
				|| !on("Lunge Swap")
				|| stunAt != 0) return false;

		ItemStack spear = player.getInventory().getStack(slot);
		PiercingWeaponComponent piercing = spear.get(DataComponentTypes.PIERCING_WEAPON);
		if (piercing == null
				|| EnchantmentHelper.getLevel(lunge, spear) <= 0
				|| player.getItemCooldownManager().isCoolingDown(spear)) return false;

		player.getInventory().setSelectedSlot(slot);
		try {
			mc.interactionManager.attackWithPiercingWeapon(piercing);
			player.swingHand(Hand.MAIN_HAND);
		} finally {
			player.getInventory().setSelectedSlot(original);
		}
		return true;
	}

	private static void clearPendingLunge() {
		pendingLungePlayer = null;
		pendingLungeOriginalSlot = -1;
		pendingLungeSpearSlot = -1;
		pendingLungeTicks = 0;
	}

	private static void performAction(MinecraftClient mc, net.minecraft.client.network.ClientPlayerEntity p, int action) {
		switch (action) {
			case 0 -> {
				if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity living) {
					mc.interactionManager.attackEntity(p, living);
					p.swingHand(Hand.MAIN_HAND);
				} else if (mc.crosshairTarget instanceof BlockHitResult hit && mc.interactionManager != null) {
					mc.interactionManager.attackBlock(hit.getBlockPos(), hit.getSide());
				}
			}
			case 1 -> p.jump();
			case 2 -> p.setSneaking(!p.isSneaking());
			case 3 -> p.setSprinting(!p.isSprinting());
			case 4 -> {
				if (mc.crosshairTarget instanceof BlockHitResult hit) mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, hit);
				else mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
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
			if (k.endsWith(".binds")) {
				String name = k.substring(0, k.length() - 6);
				Module bm = MODULES.stream().filter(m -> m.name.equals(name)).findFirst().orElse(null);
				if (bm != null && bm.actionBind) {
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
	}

	public static void setWheelDelta(double delta) { wheelDelta = delta; }

	public static boolean bindingPressed(Module m, int slot, MinecraftClient mc) {
		int code = slot == 1 ? m.key : slot == 2 ? m.key2 : m.key3;
		return isBindingPressed(code, mc);
	}

	private static boolean isBindingPressed(int code, MinecraftClient mc) {
		if (code >= 2000) return wheelDelta != 0 && (code == 2000 ? wheelDelta > 0 : wheelDelta < 0);
		if (code >= 1000) return GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), code - 1000) == GLFW.GLFW_PRESS;
		return code >= 0 && InputUtil.isKeyPressed(mc.getWindow(), code);
	}

	public static String bindingName(int code) {
		if (code < 0) return "none";
		if (code == 2000) return "Mouse wheel up";
		if (code == 2001) return "Mouse wheel down";
		if (code >= 1000) return "Mouse " + (code - 1000 + 1);
		return InputUtil.Type.KEYSYM.createFromCode(code).getLocalizedText().getString();
	}
}
