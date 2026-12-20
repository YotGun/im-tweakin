package dev.yotgun.imtweakin.client.feature.survival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Placement Preview: the block you are about to place, drawn see-through where it would go and turned the way it
 * would face. Chosen while the level is extracted and drawn with the other world features.
 */
public final class PlacementGhost {
	private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
	private static final RandomSource RANDOM = RandomSource.create();

	private static @Nullable BlockState state;
	private static @Nullable BlockPos pos;
	private static int[] tints = new int[0];
	private static float opacity;
	private static final List<BlockStateModelPart> PARTS = new ArrayList<>();

	private PlacementGhost() {
	}

	public static void clear() {
		state = null;
		pos = null;
		PARTS.clear();
		tints = new int[0];
	}

	/**
	 * Remembers the block to draw this frame.
	 *
	 * @return false if the block has no model to draw (chests, signs and the like), so an outline should be used
	 */
	public static boolean set(final ClientLevel level, final BlockState placed, final BlockPos at, final float alpha) {
		if (placed.getRenderShape() != RenderShape.MODEL) {
			clear();
			return false;
		}

		PARTS.clear();
		RANDOM.setSeed(placed.getSeed(at));
		Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(placed).collectParts(RANDOM, PARTS);
		if (!hasQuads()) {
			// Chests and the like have an empty block model and are drawn by their block entity.
			clear();
			return false;
		}

		List<BlockTintSource> sources = Minecraft.getInstance().getBlockColors().getTintSources(placed);
		tints = new int[sources.size()];
		for (int i = 0; i < tints.length; i++) {
			BlockTintSource source = sources.get(i);
			tints[i] = source == null ? -1 : source.colorInWorld(placed, level, at);
		}

		state = placed;
		pos = at;
		opacity = alpha;
		return true;
	}

	private static boolean hasQuads() {
		for (BlockStateModelPart part : PARTS) {
			for (Direction side : SIDES) {
				if (!part.getQuads(side).isEmpty()) {
					return true;
				}
			}
		}
		return false;
	}

	public static void submit(final SubmitNodeCollector collector, final Vec3 camera) {
		BlockState placed = state;
		BlockPos at = pos;
		if (placed == null || at == null) {
			return;
		}

		List<BlockStateModelPart> parts = List.copyOf(PARTS);
		int[] layerTints = tints.clone();
		int alpha = Math.round(opacity * 255.0F);
		PoseStack poseStack = new PoseStack();
		poseStack.translate(at.getX() - camera.x, at.getY() - camera.y, at.getZ() - camera.z);
		// Grow it a hair so it doesn't flicker against blocks it touches.
		poseStack.translate(0.5F, 0.5F, 0.5F);
		poseStack.scale(1.002F, 1.002F, 1.002F);
		poseStack.translate(-0.5F, -0.5F, -0.5F);
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS), (pose, builder) -> {
			QuadInstance instance = new QuadInstance();
			instance.setLightCoords(0xF000F0);
			for (BlockStateModelPart part : parts) {
				for (Direction side : SIDES) {
					for (BakedQuad quad : part.getQuads(side)) {
						int tintIndex = quad.materialInfo().tintIndex();
						int tint = tintIndex >= 0 && tintIndex < layerTints.length ? layerTints[tintIndex] : -1;
						instance.setColor(ARGB.color(alpha, tint));
						instance.setBrightness(shade(quad.direction()));
						builder.putBakedQuad(pose, quad, instance);
					}
				}
			}
		});
	}

	/** The same face shading blocks get in the world, so the shape reads clearly. */
	private static short shade(final Direction direction) {
		return switch (direction) {
			case UP -> 255;
			case DOWN -> 128;
			case NORTH, SOUTH -> 204;
			case WEST, EAST -> 153;
		};
	}
}
