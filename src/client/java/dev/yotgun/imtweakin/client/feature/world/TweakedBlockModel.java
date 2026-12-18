package dev.yotgun.imtweakin.client.feature.world;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.ShadeMode;
import net.fabricmc.fabric.api.client.renderer.v1.model.ModelHelper;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Wraps the models of glass, glass pane and ore blocks. With Connected Textures and Glowing Ores off it draws exactly what the
 * vanilla model draws; otherwise it splits glass faces into connected quarters, adds the bright ore-spot layer and,
 * when both are on, the glowing vein outline. Toggling either module only rebuilds chunks (see
 * {@link ResourceWatcher}), so the textures it needs are always loaded.
 */
public final class TweakedBlockModel extends WrapperBlockStateModel {
	/** The original texture plus its four connected tiles. */
	record Tiles(TextureAtlasSprite full, TextureAtlasSprite noU, TextureAtlasSprite noV, TextureAtlasSprite none, TextureAtlasSprite corner) {
		TextureAtlasSprite get(final ConnectedTextures.@Nullable Tile tile) {
			if (tile == null) {
				return this.full;
			}

			return switch (tile) {
				case NO_U -> this.noU;
				case NO_V -> this.noV;
				case NONE -> this.none;
				case CORNER -> this.corner;
			};
		}
	}

	/** How far (in blocks) each overlay layer sits off the face it covers. */
	private static final float OVERLAY_LIFT = 1.0F / 1024.0F;

	private final Block block;
	private final ConnectedTextures.@Nullable Connected connected;
	private final @Nullable Tiles glass;
	private final GlowingOres.@Nullable Ore ore;
	private final @Nullable TextureAtlasSprite glow;
	private final @Nullable TextureAtlasSprite sheen;
	private final @Nullable Tiles edge;

	private TweakedBlockModel(final BlockStateModel wrapped, final Block block, final ConnectedTextures.@Nullable Connected connected,
		final @Nullable Tiles glass, final GlowingOres.@Nullable Ore ore, final @Nullable TextureAtlasSprite glow,
		final @Nullable TextureAtlasSprite sheen, final @Nullable Tiles edge) {
		super(wrapped);
		this.block = block;
		this.connected = connected;
		this.glass = glass;
		this.ore = ore;
		this.glow = glow;
		this.sheen = sheen;
		this.edge = edge;
	}

	public static void register() {
		ModelLoadingPlugin.register(context -> context.modifyBlockModelAfterBake().register(TweakedBlockModel::wrap));
	}

	private static BlockStateModel wrap(final BlockStateModel model, final ModelModifier.AfterBakeBlock.Context context) {
		Block block = context.state().getBlock();
		// With Continuity installed it draws the glass, so only ores are wrapped.
		ConnectedTextures.Connected connected = Continuity.loaded() ? null : ConnectedTextures.connected(block);
		GlowingOres.Ore ore = GlowingOres.ore(block);
		if (connected == null && ore == null) {
			return model;
		}

		MaterialBaker materials = context.baker().materials();
		Tiles glass = connected == null ? null : tiles(materials, connected.texture(), connected.tiles());
		TextureAtlasSprite glow = ore == null ? null : sprite(materials, ore.glow());
		TextureAtlasSprite sheen = ore == null ? null : sprite(materials, ore.sheen());
		Tiles edge = ore == null ? null : tiles(materials, ore.edge(), ore.edge());
		if (glass == null && glow == null) {
			return model;
		}

		return new TweakedBlockModel(model, block, connected, glass, ore, glow, sheen, edge);
	}

	private static @Nullable Tiles tiles(final MaterialBaker materials, final Identifier full, final Identifier tiles) {
		TextureAtlasSprite base = sprite(materials, full);
		TextureAtlasSprite noU = sprite(materials, tiles.withSuffix(ConnectedTextures.Tile.NO_U.suffix));
		TextureAtlasSprite noV = sprite(materials, tiles.withSuffix(ConnectedTextures.Tile.NO_V.suffix));
		TextureAtlasSprite none = sprite(materials, tiles.withSuffix(ConnectedTextures.Tile.NONE.suffix));
		TextureAtlasSprite corner = sprite(materials, tiles.withSuffix(ConnectedTextures.Tile.CORNER.suffix));
		if (base == null || noU == null || noV == null || none == null || corner == null) {
			return null;
		}

		return new Tiles(base, noU, noV, none, corner);
	}

	private static @Nullable TextureAtlasSprite sprite(final MaterialBaker materials, final Identifier id) {
		TextureAtlasSprite sprite = materials.get(new Material(id), () -> "imtweakin runtime texture").sprite();
		return sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation()) ? null : sprite;
	}

	private boolean connects() {
		return this.glass != null && ConnectedTextures.connects(this.connected);
	}

	private boolean glows() {
		return this.glow != null && GlowingOres.glows(this.ore);
	}

	@Override
	public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state,
		final RandomSource random, final Predicate<@Nullable Direction> cullTest) {
		boolean connects = this.connects();
		boolean glows = this.glows();
		if (!connects && !glows) {
			super.emitQuads(emitter, level, pos, state, random, cullTest);
			return;
		}

		boolean outline = glows && this.edge != null && GlowingOres.outlines();
		List<BlockStateModelPart> parts = new ArrayList<>();
		this.wrapped.collectParts(random, parts);
		for (BlockStateModelPart part : parts) {
			TriState ao = part.useAmbientOcclusion() ? TriState.DEFAULT : TriState.FALSE;
			for (int i = 0; i <= ModelHelper.NULL_FACE_ID; i++) {
				Direction face = ModelHelper.faceFromIndex(i);
				if (cullTest.test(face)) {
					continue;
				}

				for (BakedQuad quad : part.getQuads(face)) {
					Identifier sprite = quad.materialInfo().sprite().contents().name();
					if (connects && this.connected.pane() && quad.direction().getAxis().isVertical()
						&& level.getBlockState(pos.relative(quad.direction())) == state) {
						// The pane's top/bottom edge strip against an identical pane: vanilla draws it, and it shows
						// through the glass as a line across a joined sheet.
						continue;
					}

					if (connects && sprite.equals(this.connected.texture()) && (!this.connected.pane() || quad.direction().getAxis().isHorizontal())) {
						this.emitConnected(emitter, quad, face, ao, this.glass, level, pos, 0);
					} else {
						start(emitter, quad, face, ao);
						emitter.emit();
					}

					if (glows && sprite.equals(this.ore.texture())) {
						start(emitter, quad, face, ao);
						boolean shine = this.sheen != null && GlowingOres.sheen();
						remap(emitter, quad, 0.0F, 0.0F, 1.0F, 1.0F, shine ? this.sheen : this.glow);
						glowing(emitter, quad.direction(), 1);
						emitter.animated(shine);
						emitter.emit();
						if (outline && face != null) {
							this.emitConnected(emitter, quad, face, ao, this.edge, level, pos, 2);
						}
					}
				}
			}
		}
	}

	@Override
	public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
		// Connected faces depend on the neighbours, so there is nothing to cache by.
		return this.connects() || this.glows() ? null : super.createGeometryKey(level, pos, state, random);
	}

	private static void start(final QuadEmitter emitter, final BakedQuad quad, final @Nullable Direction face, final TriState ao) {
		emitter.cullFace(face);
		emitter.fromBakedQuad(quad);
		emitter.ambientOcclusion(ao);
		emitter.shadeMode(ShadeMode.VANILLA);
	}

	/**
	 * Makes the quad a full-bright overlay, lifted {@code layer} steps off the face. The overlay is drawn in the cutout
	 * layer and the ore in the solid one; their shaders don't round depth quite the same way, so an overlay lying
	 * exactly on the face flickers in and out (z-fighting). The lift is far too small to see.
	 */
	private static void glowing(final QuadEmitter emitter, final Direction normal, final int layer) {
		emitter.emissive(true);
		emitter.chunkLayer(ChunkSectionLayer.CUTOUT);
		emitter.ambientOcclusion(TriState.FALSE);
		emitter.tintIndex(-1);
		emitter.animated(false);
		float lift = OVERLAY_LIFT * layer;
		emitter.translate(normal.getStepX() * lift, normal.getStepY() * lift, normal.getStepZ() * lift);
	}

	/**
	 * Draws one face in pieces, cut where the texture's middle lines cross it: a full face becomes four quarters, a
	 * pane's narrow faces are only cut where they reach the middle. Each piece shows the matching part of the tile
	 * picked from the neighbours on its side of the block, which is what Continuity draws on a part of a face. Piece
	 * corners are found by blending the quad's own corners, so this works for any face orientation and texture
	 * rotation. {@code overlay} is 0 for the block's own texture, otherwise the glow layer the pieces belong to.
	 */
	private void emitConnected(final QuadEmitter emitter, final BakedQuad quad, final @Nullable Direction cullFace, final TriState ao,
		final Tiles tiles, final BlockAndTintGetter level, final BlockPos pos, final int overlay) {
		Direction face = quad.direction();
		boolean vein = overlay > 0;
		Vector3fc p0 = quad.position0();
		Direction alongA = Direction.getApproximateNearest(quad.position3().x() - p0.x(), quad.position3().y() - p0.y(), quad.position3().z() - p0.z());
		Direction alongB = Direction.getApproximateNearest(quad.position1().x() - p0.x(), quad.position1().y() - p0.y(), quad.position1().z() - p0.z());

		TextureAtlasSprite source = quad.materialInfo().sprite();
		float[] u = new float[4];
		float[] v = new float[4];
		for (int k = 0; k < 4; k++) {
			u[k] = (UVPair.unpackU(quad.packedUV(k)) - source.getU0()) / (source.getU1() - source.getU0());
			v[k] = (UVPair.unpackV(quad.packedUV(k)) - source.getV0()) / (source.getV1() - source.getV0());
		}

		boolean aIsU = Math.abs(u[3] - u[0]) >= Math.abs(v[3] - v[0]);
		float[] cutsA = aIsU ? cuts(u[0], u[3]) : cuts(v[0], v[3]);
		float[] cutsB = aIsU ? cuts(v[0], v[1]) : cuts(u[0], u[1]);

		for (int i = 0; i + 1 < cutsA.length; i++) {
			for (int j = 0; j + 1 < cutsB.length; j++) {
				float a0 = cutsA[i];
				float a1 = cutsA[i + 1];
				float b0 = cutsB[j];
				float b1 = cutsB[j + 1];
				Direction sideA = side(alongA.getAxis(), quad, (a0 + a1) * 0.5F, (b0 + b1) * 0.5F);
				Direction sideB = side(alongB.getAxis(), quad, (a0 + a1) * 0.5F, (b0 + b1) * 0.5F);
				boolean connectedA = this.joins(level, pos.relative(sideA), face, vein);
				boolean connectedB = this.joins(level, pos.relative(sideB), face, vein);
				boolean removeU = aIsU ? connectedA : connectedB;
				boolean removeV = aIsU ? connectedB : connectedA;
				ConnectedTextures.Tile tile;
				if (removeU && removeV) {
					tile = this.joins(level, pos.relative(sideA).relative(sideB), face, vein) ? ConnectedTextures.Tile.NONE : ConnectedTextures.Tile.CORNER;
				} else if (removeU) {
					tile = ConnectedTextures.Tile.NO_U;
				} else if (removeV) {
					tile = ConnectedTextures.Tile.NO_V;
				} else {
					tile = null;
				}

				if (vein && tile == ConnectedTextures.Tile.NONE) {
					continue;
				}

				start(emitter, quad, cullFace, ao);
				corners(emitter, quad, a0, b0, a1, b1);
				remap(emitter, quad, a0, b0, a1, b1, tiles.get(tile));
				if (vein) {
					glowing(emitter, face, overlay);
				}

				emitter.emit();
			}
		}
	}

	/** Where (0 to 1 along the quad) a texture coordinate running from {@code t0} to {@code t1} crosses the middle. */
	private static float[] cuts(final float t0, final float t1) {
		if (Math.abs(t1 - t0) > 1.0E-4F) {
			float at = (0.5F - t0) / (t1 - t0);
			if (at > 1.0E-3F && at < 1.0F - 1.0E-3F) {
				return new float[] {0.0F, at, 1.0F};
			}
		}

		return new float[] {0.0F, 1.0F};
	}

	/** The side of the block, along {@code axis}, that the point {@code (a, b)} of the quad is on. */
	private static Direction side(final Direction.Axis axis, final BakedQuad quad, final float a, final float b) {
		float w0 = (1 - a) * (1 - b);
		float w1 = (1 - a) * b;
		float w2 = a * b;
		float w3 = a * (1 - b);
		int i = axis.ordinal();
		float at = w0 * quad.position0().get(i) + w1 * quad.position1().get(i) + w2 * quad.position2().get(i) + w3 * quad.position3().get(i);
		return Direction.fromAxisAndDirection(axis, at > 0.5F ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
	}

	/**
	 * Whether the block at {@code other} joins this one on {@code face}. Glass joins any neighbour of the same block,
	 * even one whose own face is covered: that is what makes two walls meeting at a corner seamless (no inner seams,
	 * like Continuity and OptiFine by default). A vein joins a neighbouring ore whose face is not hidden by a solid block.
	 */
	private boolean joins(final BlockAndTintGetter level, final BlockPos other, final Direction face, final boolean vein) {
		BlockState state = level.getBlockState(other);
		if (vein) {
			GlowingOres.Ore neighbour = GlowingOres.ore(state.getBlock());
			return neighbour != null && neighbour.group().equals(this.ore.group()) && GlowingOres.glows(neighbour)
				&& !level.getBlockState(other.relative(face)).canOcclude();
		}

		return state.getBlock() == this.block;
	}

	/** The quarter's positions; corner order matches the quad's own (0,0), (0,1), (1,1), (1,0). */
	private static void corners(final QuadEmitter emitter, final BakedQuad quad, final float a0, final float b0, final float a1, final float b1) {
		float[][] at = {{a0, b0}, {a0, b1}, {a1, b1}, {a1, b0}};
		for (int k = 0; k < 4; k++) {
			float a = at[k][0];
			float b = at[k][1];
			float w0 = (1 - a) * (1 - b);
			float w1 = (1 - a) * b;
			float w2 = a * b;
			float w3 = a * (1 - b);
			emitter.pos(k,
				w0 * quad.position0().x() + w1 * quad.position1().x() + w2 * quad.position2().x() + w3 * quad.position3().x(),
				w0 * quad.position0().y() + w1 * quad.position1().y() + w2 * quad.position2().y() + w3 * quad.position3().y(),
				w0 * quad.position0().z() + w1 * quad.position1().z() + w2 * quad.position2().z() + w3 * quad.position3().z());
		}
	}

	/** Moves the quad's texture coordinates (for the given quarter) from its own sprite onto {@code target}. */
	private static void remap(final QuadEmitter emitter, final BakedQuad quad, final float a0, final float b0, final float a1, final float b1,
		final TextureAtlasSprite target) {
		TextureAtlasSprite source = quad.materialInfo().sprite();
		float su = source.getU1() - source.getU0();
		float sv = source.getV1() - source.getV0();
		float[] u = new float[4];
		float[] v = new float[4];
		for (int k = 0; k < 4; k++) {
			u[k] = (UVPair.unpackU(quad.packedUV(k)) - source.getU0()) / su;
			v[k] = (UVPair.unpackV(quad.packedUV(k)) - source.getV0()) / sv;
		}

		float[][] at = {{a0, b0}, {a0, b1}, {a1, b1}, {a1, b0}};
		for (int k = 0; k < 4; k++) {
			float a = at[k][0];
			float b = at[k][1];
			float w0 = (1 - a) * (1 - b);
			float w1 = (1 - a) * b;
			float w2 = a * b;
			float w3 = a * (1 - b);
			float fu = w0 * u[0] + w1 * u[1] + w2 * u[2] + w3 * u[3];
			float fv = w0 * v[0] + w1 * v[1] + w2 * v[2] + w3 * v[3];
			emitter.uv(k, target.getU0() + fu * (target.getU1() - target.getU0()), target.getV0() + fv * (target.getV1() - target.getV0()));
		}
	}
}
