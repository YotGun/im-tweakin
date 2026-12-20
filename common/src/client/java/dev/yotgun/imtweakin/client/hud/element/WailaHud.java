package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.hud.HudModule;
import dev.yotgun.imtweakin.client.mixin.MultiPlayerGameModeAccessor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import dev.yotgun.imtweakin.platform.Platform;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/**
 * WAILA ("What Am I Looking At"): the block, fluid or entity under the crosshair with its icon, then what's useful
 * about it: whether your held item can harvest it, crop growth, mining progress, health, and which mod adds it.
 */
public final class WailaHud extends HudModule {
	private static final int ICON = 16;
	private static final int GAP = 4;
	private static final int MOD_COLOR = 0x5555FF;
	private static final Map<String, String> MOD_NAMES = new HashMap<>();

	private ItemStack icon = ItemStack.EMPTY;
	private Component name = Component.empty();
	private final List<Component> lines = new ArrayList<>();
	private float progress = -1.0F;

	public WailaHud() {
		super(Modules.WAILA);
	}

	@Override
	protected boolean usesItems() {
		return true;
	}

	@Override
	protected boolean prepare(final boolean preview) {
		this.icon = ItemStack.EMPTY;
		this.lines.clear();
		this.progress = -1.0F;
		LocalPlayer player = this.minecraft.player;
		ClientLevel level = this.minecraft.level;
		boolean found = false;
		if (player != null && level != null && this.minecraft.gui.screen() == null) {
			found = this.look(player, level);
		}

		if (!found) {
			if (!preview) {
				return false;
			}

			this.icon = new ItemStack(Items.GRASS_BLOCK);
			this.name = Blocks.GRASS_BLOCK.getName();
			if (Modules.WAILA_HARVEST.get()) {
				this.lines.add(harvest(true));
			}
			if (Modules.WAILA_MOD_NAME.get()) {
				this.lines.add(modName(Identifier.DEFAULT_NAMESPACE));
			}
			this.progress = Modules.WAILA_PROGRESS.get() ? 0.4F : -1.0F;
		}

		int textWidth = this.font().width(this.name);
		for (Component line : this.lines) {
			textWidth = Math.max(textWidth, this.font().width(line));
		}

		int iconWidth = this.icon.isEmpty() ? 0 : ICON + GAP;
		this.width = Math.max(iconWidth + textWidth, 60);
		this.height = Math.max(this.icon.isEmpty() ? 0 : ICON, textHeight(1 + this.lines.size())) + (this.progress >= 0.0F ? 5 : 0);
		return true;
	}

	/** Fills in what the player looks at; {@code false} if nothing. */
	private boolean look(final LocalPlayer player, final ClientLevel level) {
		HitResult hit = this.minecraft.hitResult;
		if (Modules.WAILA_FLUIDS.get() && (hit == null || hit.getType() != HitResult.Type.ENTITY)) {
			Entity camera = this.minecraft.getCameraEntity();
			if (camera != null && camera.pick(player.blockInteractionRange(), this.partialTick(), true) instanceof BlockHitResult fluidHit
				&& fluidHit.getType() == HitResult.Type.BLOCK) {
				BlockState fluidBlock = level.getBlockState(fluidHit.getBlockPos());
				FluidState fluid = level.getFluidState(fluidHit.getBlockPos());
				if (fluidBlock.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock && !fluid.isEmpty()) {
					var bucket = fluid.getType().getBucket();
					this.icon = bucket == null ? ItemStack.EMPTY
						: BuiltInRegistries.ITEM.getOptional(bucket).map(ItemStack::new).orElse(ItemStack.EMPTY);
					this.name = fluid.createLegacyBlock().getBlock().getName();
					this.addModName(BuiltInRegistries.FLUID.getKey(fluid.getType()));
					return true;
				}
			}
		}

		if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
			BlockPos pos = blockHit.getBlockPos();
			BlockState state = level.getBlockState(pos);
			if (state.isAir()) {
				return false;
			}

			this.icon = state.getCloneItemStack(level, pos, false);
			this.name = state.getBlock().getName();
			if (Modules.WAILA_HARVEST.get() && state.requiresCorrectToolForDrops()) {
				this.lines.add(harvest(player.hasCorrectToolForDrops(state)));
			}

			Component growth = growth(state);
			if (growth != null) {
				this.lines.add(growth);
			}

			this.addModName(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
			MultiPlayerGameMode gameMode = this.minecraft.gameMode;
			if (Modules.WAILA_PROGRESS.get() && gameMode != null && gameMode.isDestroying()
				&& pos.equals(((MultiPlayerGameModeAccessor) gameMode).imtweakin$destroyBlockPos())) {
				this.progress = ((MultiPlayerGameModeAccessor) gameMode).imtweakin$destroyProgress();
			}
			return true;
		}

		if (Modules.WAILA_ENTITIES.get() && hit instanceof EntityHitResult entityHit) {
			Entity entity = entityHit.getEntity();
			if (entity instanceof ItemEntity item) {
				this.icon = item.getItem();
				this.name = item.getItem().getHoverName();
				if (item.getItem().getCount() > 1) {
					this.lines.add(Component.literal("x" + item.getItem().getCount()).withColor(LABEL & 0xFFFFFF));
				}
			} else {
				this.name = entity.getDisplayName();
				if (entity instanceof LivingEntity living) {
					this.lines.add(health(living));
				}
			}

			this.addModName(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
			return true;
		}

		return false;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		int textX = 0;
		if (!this.icon.isEmpty()) {
			int textHeight = textHeight(1 + this.lines.size());
			graphics.item(this.icon, 0, Math.max(0, (textHeight - ICON) / 2));
			textX = ICON + GAP;
		}

		this.text(graphics, this.name, textX, 0, VALUE);
		int y = LINE;
		for (Component line : this.lines) {
			this.text(graphics, line, textX, y, LABEL);
			y += LINE;
		}

		if (this.progress >= 0.0F) {
			bar(graphics, 0, this.height - 3, this.width, 3, this.progress, Theme.accent());
		}
	}

	private void addModName(final Identifier id) {
		if (Modules.WAILA_MOD_NAME.get()) {
			this.lines.add(modName(id.getNamespace()));
		}
	}

	private static Component harvest(final boolean canHarvest) {
		return canHarvest
			? Component.translatable("imtweakin.hud.waila.harvestable").withColor(GOOD & 0xFFFFFF)
			: Component.translatable("imtweakin.hud.waila.wrong_tool").withColor(DANGER & 0xFFFFFF);
	}

	/** "Growth: 57%" for crops and plants with an age, or "Mature". Excludes non-plant blocks like fire and frosted ice. */
	private static @Nullable Component growth(final BlockState state) {
		var block = state.getBlock();
		if (block instanceof net.minecraft.world.level.block.BaseFireBlock
			|| block instanceof net.minecraft.world.level.block.FrostedIceBlock) {
			return null;
		}
		for (Property<?> property : state.getProperties()) {
			if (property instanceof IntegerProperty age && property.getName().equals("age")) {
				List<Integer> values = age.getPossibleValues();
				int max = values.getLast();
				int min = values.getFirst();
				int now = state.getValue(age);
				if (now >= max) {
					return Component.translatable("imtweakin.hud.waila.mature").withColor(GOOD & 0xFFFFFF);
				}

				int percent = Math.round(100.0F * (now - min) / Math.max(1, max - min));
				return Component.translatable("imtweakin.hud.waila.growth", value(percent + "%"));
			}
		}

		return null;
	}

	private static Component health(final LivingEntity entity) {
		String health = format(entity.getHealth());
		String max = format(entity.getMaxHealth());
		return Component.literal("❤ ").withColor(DANGER & 0xFFFFFF).append(value(health)).append(Component.literal(" / " + max).withColor(LABEL & 0xFFFFFF));
	}

	private static String format(final float value) {
		return value == Math.rint(value) ? Integer.toString((int) value) : String.format(Locale.ROOT, "%.1f", value);
	}

	/** The name of the mod adding something with this namespace, in WAILA's blue italics. */
	private static Component modName(final String namespace) {
		String name = MOD_NAMES.computeIfAbsent(namespace, ns -> Platform.INSTANCE.modName(ns)
			.orElseGet(() -> ns.equals(Identifier.DEFAULT_NAMESPACE) ? "Minecraft" : ns));
		return Component.literal(name).withColor(MOD_COLOR).withStyle(ChatFormatting.ITALIC);
	}
}
