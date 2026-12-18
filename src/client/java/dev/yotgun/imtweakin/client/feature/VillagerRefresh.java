package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.inventory.ClickPacer;
import dev.yotgun.imtweakin.client.feature.survival.ToolProtection;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.util.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * #77b: rerolls a librarian's trades until it sells the wanted enchanted book. Started and stopped with a key
 * while looking at the villager or its lectern. Each round it breaks the lectern, waits for the villager to lose
 * its job, places the lectern back, waits for the villager to take the job again and opens the trades to check.
 *
 * <p>Only uses normal client actions (break, place, interact), so it also works in multiplayer. Rerolling only
 * works for villagers nobody has traded with yet, as in vanilla.
 */
public final class VillagerRefresh {
	private static final double SEARCH_RADIUS = 4.5;
	private static final double MAX_DISTANCE_SQ = 4.5 * 4.5;
	private static final int JOB_TIMEOUT_TICKS = 30 * 20;
	private static final int TRADES_TIMEOUT_TICKS = 5 * 20;
	private static final int BREAK_TIMEOUT_TICKS = 30 * 20;
	/** Pause after closing the trade screen, so the server is not flooded with packets. */
	private static final int COOLDOWN_TICKS = 4;
	private static final int SERVER_COMPAT_COOLDOWN_TICKS = 10;

	private enum Stage { BREAK, WAIT_JOBLESS, PLACE, WAIT_JOB, OPEN, CHECK, COOLDOWN }

	private static @Nullable Villager villager;
	private static @Nullable BlockPos lectern;
	private static Stage stage = Stage.BREAK;
	private static int stageTicks;
	private static int rounds;

	private VillagerRefresh() {
	}

	public static boolean running() {
		return villager != null;
	}

	/** While breaking the lectern, vanilla must not cancel the mining just because the attack key is not held. */
	public static boolean breaking() {
		return running() && stage == Stage.BREAK;
	}

	/** Key pressed: start with the villager or lectern under the crosshair, or stop. */
	public static void toggle(final Minecraft minecraft) {
		if (running()) {
			stop(minecraft, Component.translatable("imtweakin.villager_refresh.stopped", rounds), false);
			return;
		}

		if (!Modules.VILLAGER_REFRESH.enabled() || minecraft.player == null || minecraft.level == null) {
			return;
		}

		if (target(minecraft) == null) {
			message(minecraft, Component.translatable("imtweakin.villager_refresh.no_enchantment").withStyle(ChatFormatting.RED));
			return;
		}

		Villager foundVillager = null;
		BlockPos foundLectern = null;
		HitResult hit = minecraft.hitResult;
		if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof Villager v) {
			foundVillager = v;
			foundLectern = nearestLectern(minecraft.level, v.blockPosition());
		} else if (hit instanceof BlockHitResult blockHit && minecraft.level.getBlockState(blockHit.getBlockPos()).is(Blocks.LECTERN)) {
			foundLectern = blockHit.getBlockPos();
			foundVillager = nearestVillager(minecraft.level, foundLectern);
		}

		if (foundVillager == null || foundLectern == null) {
			message(minecraft, Component.translatable("imtweakin.villager_refresh.look").withStyle(ChatFormatting.RED));
			return;
		}

		// Detect already-traded villagers immediately instead of wasting 30s waiting for them to lose their job.
		if (foundVillager.getVillagerXp() > 0 || foundVillager.getVillagerData().level() > 1) {
			message(minecraft, Component.translatable("imtweakin.villager_refresh.locked").withStyle(ChatFormatting.RED));
			return;
		}

		villager = foundVillager;
		lectern = foundLectern.immutable();
		rounds = 0;
		// A librarian that is already standing at the lectern can be checked straight away.
		setStage(isLibrarian(foundVillager) ? Stage.OPEN : Stage.BREAK);
		message(minecraft, Component.translatable("imtweakin.villager_refresh.started"));
	}

	public static void tick(final Minecraft minecraft) {
		if (!running()) {
			return;
		}

		LocalPlayer player = minecraft.player;
		ClientLevel level = minecraft.level;
		Villager v = villager;
		BlockPos pos = lectern;
		if (player == null || level == null || !Modules.VILLAGER_REFRESH.enabled()) {
			reset(minecraft);
			return;
		}

		if (v.isRemoved() || v.level() != level) {
			stop(minecraft, Component.translatable("imtweakin.villager_refresh.lost").withStyle(ChatFormatting.RED), true);
			return;
		}

		if (player.distanceToSqr(Vec3.atCenterOf(pos)) > MAX_DISTANCE_SQ) {
			stop(minecraft, Component.translatable("imtweakin.villager_refresh.too_far").withStyle(ChatFormatting.RED), true);
			return;
		}

		// Any screen other than the trade screen we opened means the player wants control back.
		if (minecraft.gui.screen() != null && !(minecraft.gui.screen() instanceof MerchantScreen)) {
			stop(minecraft, Component.translatable("imtweakin.villager_refresh.stopped", rounds), false);
			return;
		}

		stageTicks++;
		switch (stage) {
			case BREAK -> breakLectern(minecraft, player, level, pos);
			case WAIT_JOBLESS -> {
				if (isJobless(v)) {
					setStage(Stage.PLACE);
				} else if (stageTicks > JOB_TIMEOUT_TICKS) {
					stop(minecraft, Component.translatable("imtweakin.villager_refresh.locked").withStyle(ChatFormatting.RED), true);
				}
			}
			case PLACE -> placeLectern(minecraft, level, pos);
			case WAIT_JOB -> {
				if (isLibrarian(v)) {
					setStage(Stage.OPEN);
				} else if (stageTicks > JOB_TIMEOUT_TICKS) {
					stop(minecraft, Component.translatable("imtweakin.villager_refresh.no_job").withStyle(ChatFormatting.RED), true);
				}
			}
			case OPEN -> {
				if (minecraft.gui.screen() == null) {
					EntityHitResult hit = new EntityHitResult(v, v.getBoundingBox().getCenter());
					minecraft.gameMode.interact(player, v, hit, InteractionHand.MAIN_HAND);
					setStage(Stage.CHECK);
				}
			}
			case CHECK -> check(minecraft, player);
			case COOLDOWN -> {
				int wait = ClickPacer.isServerCompat() ? SERVER_COMPAT_COOLDOWN_TICKS : COOLDOWN_TICKS;
				if (stageTicks >= wait) {
					setStage(Stage.BREAK);
				}
			}
		}
	}

	private static void breakLectern(final Minecraft minecraft, final LocalPlayer player, final ClientLevel level, final BlockPos pos) {
		if (!level.getBlockState(pos).is(Blocks.LECTERN)) {
			minecraft.gameMode.stopDestroyBlock();
			setStage(Stage.WAIT_JOBLESS);
			return;
		}

		if (stageTicks > BREAK_TIMEOUT_TICKS) {
			stop(minecraft, Component.translatable("imtweakin.villager_refresh.cant_break").withStyle(ChatFormatting.RED), true);
			return;
		}

		// Pick an unprotected axe; if every axe is protected by Tool Protection, switch to a non-protected slot so we don't deadlock.
		if (!InventoryUse.select(player, stack -> stack.is(ItemTags.AXES) && !ToolProtection.isProtectedStack(stack))
			&& ToolProtection.isProtectedStack(player.getMainHandItem())) {
			InventoryUse.select(player, stack -> !ToolProtection.isProtectedStack(stack));
		}
		Vec3 toEye = player.getEyePosition().subtract(Vec3.atCenterOf(pos));
		Direction face = Direction.getApproximateNearest(toEye.x, toEye.y, toEye.z);
		boolean hit = minecraft.gameMode.isDestroying()
			? minecraft.gameMode.continueDestroyBlock(pos, face)
			: minecraft.gameMode.startDestroyBlock(pos, face);
		if (hit) {
			player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getAttackAnimation(), false);
		}
	}

	private static void placeLectern(final Minecraft minecraft, final ClientLevel level, final BlockPos pos) {
		if (level.getBlockState(pos).is(Blocks.LECTERN)) {
			setStage(Stage.WAIT_JOB);
			return;
		}

		if (!level.getBlockState(pos).canBeReplaced()) {
			stop(minecraft, Component.translatable("imtweakin.villager_refresh.blocked").withStyle(ChatFormatting.RED), true);
			return;
		}

		BlockPos below = pos.below();
		BlockHitResult target = new BlockHitResult(Vec3.atCenterOf(below).relative(Direction.UP, 0.5), Direction.UP, below, false);
		boolean needsSneak = level.getBlockState(below).getMenuProvider(level, below) != null;
		boolean placed = InventoryUse.with(minecraft, stack -> stack.is(Items.LECTERN), hand -> {
			boolean wasSneaking = minecraft.player.isShiftKeyDown();
			if (needsSneak && !wasSneaking) {
				minecraft.player.setShiftKeyDown(true);
			}
			try {
				boolean success = minecraft.gameMode.useItemOn(minecraft.player, hand, target).consumesAction();
				if (success) {
					minecraft.player.swing(hand, minecraft.player.getItemInHand(hand).getInteractAnimation(), false);
				}
				return success;
			} finally {
				if (needsSneak && !wasSneaking) {
					minecraft.player.setShiftKeyDown(false);
				}
			}
		});

		if (placed) {
			setStage(Stage.WAIT_JOB);
		} else if (stageTicks > TRADES_TIMEOUT_TICKS) {
			// The broken lectern may still be flying towards the player; only give up after a few seconds.
			stop(minecraft, Component.translatable("imtweakin.villager_refresh.no_lectern").withStyle(ChatFormatting.RED), true);
		}
	}

	private static void check(final Minecraft minecraft, final LocalPlayer player) {
		if (!(minecraft.gui.screen() instanceof MerchantScreen screen) || screen.getMenu().getOffers().isEmpty()) {
			if (stageTicks > TRADES_TIMEOUT_TICKS) {
				// The trade screen never opened (the villager may have been busy); try again.
				setStage(Stage.OPEN);
			}

			return;
		}

		rounds++;
		MerchantOffers offers = screen.getMenu().getOffers();
		Component match = match(offers);
		if (match != null) {
			villager = null;
			lectern = null;
			// In chat too: the action bar is hidden behind the trade screen that stays open.
			Component found = Component.translatable("imtweakin.villager_refresh.found", match, rounds).withStyle(ChatFormatting.GREEN);
			message(minecraft, found);
			minecraft.gui.hud.getChat().addClientSystemMessage(found);
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(SoundEvents.PLAYER_LEVELUP), 1.0F, 1.0F));
			return;
		}

		message(minecraft, Component.translatable("imtweakin.villager_refresh.round", rounds, describe(offers)));
		player.closeContainer();
		setStage(Stage.COOLDOWN);
	}

	/** The matching book offer as "Mending I (12 emeralds)", or {@code null}. */
	private static @Nullable Component match(final MerchantOffers offers) {
		Identifier wanted = target(Minecraft.getInstance());
		for (MerchantOffer offer : offers) {
			ItemEnchantments enchantments = offer.getResult().getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
			for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
				Holder<Enchantment> enchantment = entry.getKey();
				int enchantmentLevel = entry.getIntValue();
				boolean sameId = enchantment.unwrapKey().map(key -> key.identifier().equals(wanted)).orElse(false);
				boolean levelOk = !Modules.VILLAGER_REFRESH_MAX_LEVEL.get() || enchantmentLevel >= enchantment.value().getMaxLevel();
				int price = offer.getCostA().getCount();
				if (sameId && levelOk && price <= Modules.VILLAGER_REFRESH_MAX_PRICE.get()) {
					return Component.translatable("imtweakin.villager_refresh.offer", Enchantment.getFullname(enchantment, enchantmentLevel), price);
				}
			}
		}

		return null;
	}

	/** The enchanted books on offer, for the progress message. */
	private static Component describe(final MerchantOffers offers) {
		for (MerchantOffer offer : offers) {
			ItemEnchantments enchantments = offer.getResult().getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
			for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
				return Component.translatable("imtweakin.villager_refresh.offer", Enchantment.getFullname(entry.getKey(), entry.getIntValue()), offer.getCostA().getCount());
			}
		}

		return Component.translatable("imtweakin.villager_refresh.no_book");
	}

	/** Enchantments librarians can sell, used when no world is loaded to read them from (the vanilla list). */
	private static final List<String> VANILLA_TRADEABLE = List.of(
		"aqua_affinity", "bane_of_arthropods", "binding_curse", "blast_protection", "channeling", "depth_strider", "efficiency",
		"feather_falling", "fire_aspect", "fire_protection", "flame", "fortune", "frost_walker", "impaling", "infinity", "knockback",
		"looting", "loyalty", "luck_of_the_sea", "lunge", "lure", "mending", "multishot", "piercing", "power", "projectile_protection",
		"protection", "punch", "quick_charge", "respiration", "riptide", "sharpness", "silk_touch", "smite", "sweeping_edge", "thorns",
		"unbreaking", "vanishing_curse"
	);

	/**
	 * The enchantments to pick from in the settings: the ones librarians can sell in the current world (including any
	 * a data pack adds), or vanilla's list from the title screen. Sorted by name.
	 */
	public static List<String> enchantmentChoices() {
		List<String> ids = new ArrayList<>();
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level != null) {
			for (Holder<Enchantment> holder : minecraft.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getTagOrEmpty(EnchantmentTags.TRADEABLE)) {
				holder.unwrapKey().ifPresent(key -> ids.add(key.identifier().toString()));
			}
		}

		if (ids.isEmpty()) {
			VANILLA_TRADEABLE.forEach(id -> ids.add("minecraft:" + id));
		}

		ids.sort(Comparator.comparing(id -> enchantmentName(id).getString()));
		return ids;
	}

	/** "minecraft:fire_aspect" → "Fire Aspect", in the game's language. */
	public static Component enchantmentName(final String id) {
		Identifier parsed = normalize(id);
		if (parsed == null) {
			return Component.translatable("imtweakin.villager_refresh.pick");
		}

		return Component.translatable(Util.makeDescriptionId("enchantment", parsed));
	}

	private static @Nullable Identifier normalize(final String text) {
		String id = text.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
		return id.isEmpty() ? null : Identifier.tryParse(id);
	}

	/** The enchantment from the settings as an id ("Fire Aspect" → minecraft:fire_aspect), or {@code null}. */
	private static @Nullable Identifier target(final Minecraft minecraft) {
		return normalize(Modules.VILLAGER_REFRESH_ENCHANTMENT.get());
	}

	private static boolean isJobless(final Villager v) {
		return v.getVillagerData().profession().is(VillagerProfession.NONE);
	}

	private static boolean isLibrarian(final Villager v) {
		return v.getVillagerData().profession().is(VillagerProfession.LIBRARIAN);
	}

	private static @Nullable BlockPos nearestLectern(final ClientLevel level, final BlockPos center) {
		BlockPos best = null;
		double bestDistance = Double.MAX_VALUE;
		int r = (int) SEARCH_RADIUS;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -2, -r), center.offset(r, 2, r))) {
			if (level.getBlockState(pos).is(Blocks.LECTERN)) {
				double distance = pos.distSqr(center);
				if (distance < bestDistance) {
					bestDistance = distance;
					best = pos.immutable();
				}
			}
		}

		return best;
	}

	private static @Nullable Villager nearestVillager(final ClientLevel level, final BlockPos center) {
		Villager best = null;
		double bestDistance = Double.MAX_VALUE;
		for (Entity entity : level.getEntities((Entity) null, new AABB(center).inflate(SEARCH_RADIUS), e -> e instanceof Villager)) {
			double distance = entity.distanceToSqr(Vec3.atCenterOf(center));
			if (distance < bestDistance && !((Villager) entity).isBaby()) {
				bestDistance = distance;
				best = (Villager) entity;
			}
		}

		return best;
	}

	private static void setStage(final Stage next) {
		stage = next;
		stageTicks = 0;
	}

	private static void stop(final Minecraft minecraft, final Component reason, final boolean failed) {
		reset(minecraft);
		message(minecraft, reason);
		if (failed) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS, 0.5F, 1.0F));
		}
	}

	private static void reset(final Minecraft minecraft) {
		if (stage == Stage.BREAK && minecraft.gameMode != null) {
			minecraft.gameMode.stopDestroyBlock();
		}

		villager = null;
		lectern = null;
	}

	private static void message(final Minecraft minecraft, final Component text) {
		minecraft.gui.hud.setOverlayMessage(text, false);
	}
}
