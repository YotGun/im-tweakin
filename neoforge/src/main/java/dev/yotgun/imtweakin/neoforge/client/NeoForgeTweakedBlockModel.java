package dev.yotgun.imtweakin.neoforge.client;

import dev.yotgun.imtweakin.client.feature.world.TweakedQuads;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.quad.MutableQuad;
import org.jspecify.annotations.Nullable;

/**
 * NeoForge's wrapper around the glass, glass pane and ore models: bakes what {@link TweakedQuads} draws into quads.
 * A face is only worked out when the renderer asks for it and it isn't hidden by its neighbour, so culled faces cost
 * nothing, as with Fabric's renderer.
 */
final class NeoForgeTweakedBlockModel extends DelegateBlockStateModel {
	/** The six faces by ordinal, then the unculled quads. */
	private static final int FACE_SLOTS = 7;

	private final TweakedQuads quads;

	private NeoForgeTweakedBlockModel(final BlockStateModel delegate, final TweakedQuads quads) {
		super(delegate);
		this.quads = quads;
	}

	/** Wraps every glass, glass pane and ore model once the models are baked. */
	static void wrap(final Map<BlockState, BlockStateModel> models, final MaterialBaker materials) {
		// One lookup per block, not per block state; blocks this mod doesn't change are remembered as empty.
		Map<Block, Optional<TweakedQuads>> byBlock = new IdentityHashMap<>();
		models.replaceAll((state, model) -> byBlock.computeIfAbsent(state.getBlock(), block -> Optional.ofNullable(TweakedQuads.of(block, materials)))
			.<BlockStateModel>map(quads -> new NeoForgeTweakedBlockModel(model, quads))
			.orElse(model));
	}

	@Override
	public void collectParts(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random,
		final List<BlockStateModelPart> parts) {
		boolean connects = this.quads.connects();
		boolean glows = this.quads.glows();
		if (!connects && !glows) {
			this.delegate.collectParts(level, pos, state, random, parts);
			return;
		}

		boolean outline = this.quads.outline(glows);
		int start = parts.size();
		this.delegate.collectParts(level, pos, state, random, parts);
		for (int i = start; i < parts.size(); i++) {
			parts.set(i, new Part(parts.get(i), this.quads, level, pos, state, connects, glows, outline));
		}
	}

	/** One part of the vanilla model, with each face's quads worked out the first time the renderer asks. */
	private static final class Part implements BlockStateModelPart {
		private final BlockStateModelPart wrapped;
		private final TweakedQuads quads;
		private final BlockAndTintGetter level;
		private final BlockPos pos;
		private final BlockState state;
		private final boolean connects;
		private final boolean glows;
		private final boolean outline;
		@SuppressWarnings("unchecked")
		private final @Nullable List<BakedQuad>[] faces = new List[FACE_SLOTS];

		Part(final BlockStateModelPart wrapped, final TweakedQuads quads, final BlockAndTintGetter level, final BlockPos pos,
			final BlockState state, final boolean connects, final boolean glows, final boolean outline) {
			this.wrapped = wrapped;
			this.quads = quads;
			this.level = level;
			this.pos = pos.immutable();
			this.state = state;
			this.connects = connects;
			this.glows = glows;
			this.outline = outline;
		}

		@Override
		public List<BakedQuad> getQuads(final @Nullable Direction face) {
			int index = face == null ? FACE_SLOTS - 1 : face.ordinal();
			List<BakedQuad> cached = this.faces[index];
			if (cached == null) {
				cached = this.build(face);
				this.faces[index] = cached;
			}
			return cached;
		}

		private List<BakedQuad> build(final @Nullable Direction face) {
			List<BakedQuad> source = this.wrapped.getQuads(face);
			if (source.isEmpty()) {
				return source;
			}
			// The renderer drops a face hidden by its neighbour anyway; skip the work, as Fabric's cull test does.
			if (face != null && !Block.shouldRenderFace(this.level, this.pos, this.state, this.level.getBlockState(this.pos.relative(face)), face)) {
				return List.of();
			}

			Sink sink = new Sink();
			boolean ao = this.wrapped.useAmbientOcclusion();
			for (BakedQuad quad : source) {
				this.quads.quad(sink, quad, face, ao, this.level, this.pos, this.state, this.connects, this.glows, this.outline);
			}
			return sink.out;
		}

		@Override
		@Deprecated
		public boolean useAmbientOcclusion() {
			return this.wrapped.useAmbientOcclusion();
		}

		@Override
		public TriState ambientOcclusion() {
			return this.wrapped.ambientOcclusion();
		}

		@Override
		public Material.Baked particleMaterial() {
			return this.wrapped.particleMaterial();
		}

		@Override
		public int materialFlags() {
			return this.wrapped.materialFlags();
		}
	}

	/** Builds each quad in a reused {@link MutableQuad}, which also reuses unchanged parts of the source quad. */
	private static final class Sink implements TweakedQuads.QuadSink {
		final List<BakedQuad> out = new ArrayList<>();
		private final MutableQuad quad = new MutableQuad();

		@Override
		public void start(final BakedQuad source, final @Nullable Direction cullFace, final boolean ambientOcclusion) {
			this.quad.setFrom(source);
			if (!ambientOcclusion) {
				this.quad.setAmbientOcclusion(false);
			}
		}

		@Override
		public void pos(final int vertex, final float x, final float y, final float z) {
			this.quad.setPosition(vertex, x, y, z);
		}

		@Override
		public void uv(final int vertex, final float u, final float v, final TextureAtlasSprite sprite) {
			if (this.quad.sprite() != sprite) {
				this.quad.setSprite(sprite, this.quad.chunkLayer(), this.quad.itemRenderType(), this.quad.itemGlintRenderType(),
					this.quad.itemGlintSpecialRenderType());
			}
			this.quad.setUv(vertex, u, v);
		}

		@Override
		public void glowing(final Direction normal, final float lift) {
			this.quad.setLightEmission(15);
			this.quad.setSprite(this.quad.sprite(), ChunkSectionLayer.CUTOUT, this.quad.itemRenderType(), this.quad.itemGlintRenderType(),
				this.quad.itemGlintSpecialRenderType());
			this.quad.setAmbientOcclusion(false);
			this.quad.setTintIndex(-1);
			for (int k = 0; k < 4; k++) {
				this.quad.setPosition(k, this.quad.x(k) + normal.getStepX() * lift, this.quad.y(k) + normal.getStepY() * lift,
					this.quad.z(k) + normal.getStepZ() * lift);
			}
		}

		@Override
		public void animated(final boolean animated) {
			// NeoForge (and Sodium on it) take this from the quad's texture, which uv() already set.
		}

		@Override
		public void emit() {
			this.out.add(this.quad.toBakedQuad());
		}
	}
}
