package dev.yotgun.imtweakin.client.feature.world;

import dev.yotgun.imtweakin.client.feature.cheat.Xray;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * What the wrapped models of glass, glass pane and ore blocks draw. With Connected Textures and Glowing Ores off the
 * loader's model wrapper draws exactly what the vanilla model draws; otherwise each vanilla quad goes through
 * {@link #quad}, which splits glass faces into connected quarters, adds the bright ore-spot layer and, when both are
 * on, the glowing vein outline. Toggling either module only rebuilds chunks (see {@link ResourceWatcher}), so the
 * textures it needs are always loaded. Fabric writes the quads into its renderer's emitter, NeoForge bakes them into
 * quads (see {@link QuadSink}); everything else here is shared.
 */
public final class TweakedQuads {
	/** Where the quads go: Fabric's quad emitter or a NeoForge quad builder. */
	public interface QuadSink {
		/** Starts a copy of {@code quad}, culled with {@code cullFace}, with ambient occlusion as the part has it. */
		void start(BakedQuad quad, @Nullable Direction cullFace, boolean ambientOcclusion);

		void pos(int vertex, float x, float y, float z);

		/** Atlas coordinates on {@code sprite}, which the quad now shows. */
		void uv(int vertex, float u, float v, TextureAtlasSprite sprite);

		/** Full-bright overlay in the cutout layer: no ambient occlusion, no tint, moved {@code lift} along {@code normal}. */
		void glowing(Direction normal, float lift);

		/** Whether the quad's texture animates. */
		void animated(boolean animated);

		void emit();
	}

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

	private TweakedQuads(final Block block, final ConnectedTextures.@Nullable Connected connected,
		final @Nullable Tiles glass, final GlowingOres.@Nullable Ore ore, final @Nullable TextureAtlasSprite glow,
		final @Nullable TextureAtlasSprite sheen, final @Nullable Tiles edge) {
		this.block = block;
		this.connected = connected;
		this.glass = glass;
		this.ore = ore;
		this.glow = glow;
		this.sheen = sheen;
		this.edge = edge;
	}

	/** What a model of this block needs to draw, or null when the block isn't one this mod changes. */
	public static @Nullable TweakedQuads of(final Block block, final MaterialBaker materials) {
		// With Continuity installed it draws the glass, so only ores are wrapped.
		ConnectedTextures.Connected connected = Continuity.loaded() ? null : ConnectedTextures.connected(block);
		GlowingOres.Ore ore = GlowingOres.ore(block);
		if (connected == null && ore == null) {
			return null;
		}

		Tiles glass = connected == null ? null : tiles(materials, connected.texture(), connected.tiles());
		TextureAtlasSprite glow = ore == null ? null : sprite(materials, ore.glow());
		TextureAtlasSprite sheen = ore == null ? null : sprite(materials, ore.sheen());
		Tiles edge = ore == null ? null : tiles(materials, ore.edge(), ore.edge());
		if (glass == null && glow == null) {
			return null;
		}

		return new TweakedQuads(block, connected, glass, ore, glow, sheen, edge);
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

	public boolean connects() {
		return this.glass != null && ConnectedTextures.connects(this.connected);
	}

	public boolean glows() {
		return this.glow != null && GlowingOres.glows(this.ore);
	}

	/** Whether anything is drawn differently from the vanilla model right now (checked while chunks are built). */
	public boolean active() {
		return this.connects() || this.glows();
	}

	/** Whether the glowing vein outline is drawn right now; pass it to {@link #quad}. */
	public boolean outline(final boolean glows) {
		return glows && this.edge != null && GlowingOres.outlines();
	}

	/**
	 * Draws one quad of the vanilla model, changed as the modules say. {@code cullFace} is the face it is culled with
	 * (null for none) and the caller has already skipped culled faces; {@code ao} is whether the model part it comes
	 * from uses ambient occlusion.
	 */
	public void quad(final QuadSink sink, final BakedQuad quad, final @Nullable Direction cullFace, final boolean ao,
		final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final boolean connects, final boolean glows,
		final boolean outline) {
		Identifier sprite = quad.materialInfo().sprite().contents().name();
		if (connects && this.connected.pane() && quad.direction().getAxis().isVertical()
			&& level.getBlockState(pos.relative(quad.direction())) == state) {
			// The pane's top/bottom edge strip against an identical pane: vanilla draws it, and it shows
			// through the glass as a line across a joined sheet.
			return;
		}

		if (connects && sprite.equals(this.connected.texture()) && (!this.connected.pane() || quad.direction().getAxis().isHorizontal())) {
			this.emitConnected(sink, quad, cullFace, ao, this.glass, level, pos, 0);
		} else {
			sink.start(quad, cullFace, ao);
			sink.emit();
		}

		if (glows && sprite.equals(this.ore.texture())) {
			sink.start(quad, cullFace, ao);
			boolean shine = this.sheen != null && GlowingOres.sheen();
			remap(sink, quad, 0.0F, 0.0F, 1.0F, 1.0F, shine ? this.sheen : this.glow);
			glowing(sink, quad.direction(), 1);
			sink.animated(shine);
			sink.emit();
			if (outline && cullFace != null) {
				this.emitConnected(sink, quad, cullFace, ao, this.edge, level, pos, 2);
			}
		}
	}

	/**
	 * Makes the quad a full-bright overlay, lifted {@code layer} steps off the face. The overlay is drawn in the cutout
	 * layer and the ore in the solid one; their shaders don't round depth quite the same way, so an overlay lying
	 * exactly on the face flickers in and out (z-fighting). The lift is far too small to see.
	 */
	private static void glowing(final QuadSink sink, final Direction normal, final int layer) {
		sink.glowing(normal, OVERLAY_LIFT * layer);
		sink.animated(false);
	}

	/**
	 * Draws one face in pieces, cut where the texture's middle lines cross it: a full face becomes four quarters, a
	 * pane's narrow faces are only cut where they reach the middle. Each piece shows the matching part of the tile
	 * picked from the neighbours on its side of the block, which is what Continuity draws on a part of a face. Piece
	 * corners are found by blending the quad's own corners, so this works for any face orientation and texture
	 * rotation. {@code overlay} is 0 for the block's own texture, otherwise the glow layer the pieces belong to.
	 */
	private void emitConnected(final QuadSink sink, final BakedQuad quad, final @Nullable Direction cullFace, final boolean ao,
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

				sink.start(quad, cullFace, ao);
				corners(sink, quad, a0, b0, a1, b1);
				remap(sink, quad, a0, b0, a1, b1, tiles.get(tile));
				if (vein) {
					glowing(sink, face, overlay);
				}

				sink.emit();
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
	 * like Continuity and OptiFine by default). A vein joins a neighbouring ore whose face is not hidden by a solid block
	 * (a block Xray leaves out doesn't hide anything).
	 */
	private boolean joins(final BlockAndTintGetter level, final BlockPos other, final Direction face, final boolean vein) {
		BlockState state = level.getBlockState(other);
		if (vein) {
			GlowingOres.Ore neighbour = GlowingOres.ore(state.getBlock());
			BlockState cover = level.getBlockState(other.relative(face));
			return neighbour != null && neighbour.group().equals(this.ore.group()) && GlowingOres.glows(neighbour)
				&& (!cover.canOcclude() || Xray.hides(cover));
		}

		return state.getBlock() == this.block;
	}

	/** The quarter's positions; corner order matches the quad's own (0,0), (0,1), (1,1), (1,0). */
	private static void corners(final QuadSink sink, final BakedQuad quad, final float a0, final float b0, final float a1, final float b1) {
		float[][] at = {{a0, b0}, {a0, b1}, {a1, b1}, {a1, b0}};
		for (int k = 0; k < 4; k++) {
			float a = at[k][0];
			float b = at[k][1];
			float w0 = (1 - a) * (1 - b);
			float w1 = (1 - a) * b;
			float w2 = a * b;
			float w3 = a * (1 - b);
			sink.pos(k,
				w0 * quad.position0().x() + w1 * quad.position1().x() + w2 * quad.position2().x() + w3 * quad.position3().x(),
				w0 * quad.position0().y() + w1 * quad.position1().y() + w2 * quad.position2().y() + w3 * quad.position3().y(),
				w0 * quad.position0().z() + w1 * quad.position1().z() + w2 * quad.position2().z() + w3 * quad.position3().z());
		}
	}

	/** Moves the quad's texture coordinates (for the given quarter) from its own sprite onto {@code target}. */
	private static void remap(final QuadSink sink, final BakedQuad quad, final float a0, final float b0, final float a1, final float b1,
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
			sink.uv(k, target.getU0() + fu * (target.getU1() - target.getU0()), target.getV0() + fv * (target.getV1() - target.getV0()), target);
		}
	}
}
