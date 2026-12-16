package dev.yotgun.imtweakin.client.gui;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.survival.Waypoints;
import dev.yotgun.imtweakin.client.feature.survival.Waypoints.Waypoint;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

/** #64: the current world's waypoints, to rename, recolour, hide or delete. */
public final class WaypointScreen extends TweakScreen {
	private static final List<Integer> COLOR_INDICES = IntStream.range(0, Waypoints.COLORS.length).boxed().toList();
	private static final int MAX_NAME_LENGTH = 32;

	public WaypointScreen(final @Nullable Screen lastScreen) {
		super(lastScreen, Component.translatable("imtweakin.waypoints.title"));
	}

	@Override
	protected void addOptions() {
		List<Waypoint> waypoints = Waypoints.list(this.minecraft);
		Button add = Button.builder(Component.translatable("imtweakin.waypoints.add"), button -> {
			Waypoints.addHere(this.minecraft);
			this.rebuildWidgets();
		}).width(310).build();
		add.active = this.minecraft.player != null && Modules.WAYPOINTS.enabled();
		this.addRows(List.of(add));

		if (waypoints.isEmpty()) {
			this.list.addHeader(Component.translatable("imtweakin.waypoints.none").withStyle(ChatFormatting.GRAY));
			return;
		}

		for (Waypoint waypoint : waypoints) {
			this.list.addHeader(this.describe(waypoint));

			EditBox name = new EditBox(this.font, 150, 20, Component.translatable("imtweakin.waypoints.name"));
			name.setMaxLength(MAX_NAME_LENGTH);
			name.setValue(waypoint.name);
			name.setResponder(value -> waypoint.name = value);
			CycleButton<Boolean> shown = CycleButton.onOffBuilder(waypoint.visible)
				.create(0, 0, 150, 20, Component.translatable("imtweakin.waypoints.shown"), (button, value) -> waypoint.visible = value);
			this.list.addSmall(this.track(name), this.track(shown));

			int colorIndex = Math.max(0, indexOf(waypoint.color));
			CycleButton<Integer> color = CycleButton.builder(WaypointScreen::colorName, colorIndex)
				.withValues(COLOR_INDICES)
				.create(0, 0, 150, 20, Component.translatable("imtweakin.waypoints.color"), (button, value) -> waypoint.color = Waypoints.COLORS[value]);
			Button delete = Button.builder(Component.translatable("imtweakin.waypoints.delete"), button -> {
				waypoints.remove(waypoint);
				this.rebuildWidgets();
			}).width(150).build();
			this.list.addSmall(this.track(color), this.track(delete));
		}
	}

	/** "Base · 120, 64, -30 · Overworld · 42 m" */
	private Component describe(final Waypoint waypoint) {
		Component separator = Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY);
		var line = Component.literal(waypoint.name).withColor(waypoint.color)
			.append(separator)
			.append(Waypoints.coordinates(waypoint.pos()).copy().withStyle(ChatFormatting.GRAY))
			.append(separator)
			.append(Waypoints.dimensionName(waypoint.dimension).copy().withStyle(ChatFormatting.GRAY));
		LocalPlayer player = this.minecraft.player;
		if (player != null && player.level().dimension().identifier().toString().equals(waypoint.dimension)) {
			int distance = (int) Math.round(Math.sqrt(player.blockPosition().distSqr(waypoint.pos())));
			line.append(separator).append(Component.translatable("imtweakin.waypoints.meters", distance).withStyle(ChatFormatting.GRAY));
		}

		return line;
	}

	private static int indexOf(final int color) {
		for (int i = 0; i < Waypoints.COLORS.length; i++) {
			if (Waypoints.COLORS[i] == color) {
				return i;
			}
		}

		return -1;
	}

	private static Component colorName(final int index) {
		return Component.literal("■ ").withColor(Waypoints.COLORS[index])
			.append(Component.translatable("color.minecraft." + DyeColor.byId(index).getName()).withStyle(ChatFormatting.WHITE));
	}

	@Override
	public void removed() {
		super.removed();
		Waypoints.save(this.minecraft);
	}
}
