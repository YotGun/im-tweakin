package dev.yotgun.imtweakin.fabric.client;

import dev.yotgun.imtweakin.client.feature.world.TweakedQuads;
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
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Fabric's wrapper around the glass, glass pane and ore models: feeds {@link TweakedQuads} into the renderer's emitter. */
final class FabricTweakedBlockModel extends WrapperBlockStateModel {
	private final TweakedQuads quads;

	private FabricTweakedBlockModel(final BlockStateModel wrapped, final TweakedQuads quads) {
		super(wrapped);
		this.quads = quads;
	}

	static void register() {
		ModelLoadingPlugin.register(context -> context.modifyBlockModelAfterBake().register(FabricTweakedBlockModel::wrap));
	}

	private static BlockStateModel wrap(final BlockStateModel model, final ModelModifier.AfterBakeBlock.Context context) {
		TweakedQuads quads = TweakedQuads.of(context.state().getBlock(), context.baker().materials());
		return quads == null ? model : new FabricTweakedBlockModel(model, quads);
	}

	@Override
	public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state,
		final RandomSource random, final Predicate<@Nullable Direction> cullTest) {
		boolean connects = this.quads.connects();
		boolean glows = this.quads.glows();
		if (!connects && !glows) {
			super.emitQuads(emitter, level, pos, state, random, cullTest);
			return;
		}

		boolean outline = this.quads.outline(glows);
		Sink sink = new Sink(emitter);
		List<BlockStateModelPart> parts = new ArrayList<>();
		this.wrapped.collectParts(random, parts);
		for (BlockStateModelPart part : parts) {
			boolean ao = part.useAmbientOcclusion();
			for (int i = 0; i <= ModelHelper.NULL_FACE_ID; i++) {
				Direction face = ModelHelper.faceFromIndex(i);
				if (cullTest.test(face)) {
					continue;
				}

				for (BakedQuad quad : part.getQuads(face)) {
					this.quads.quad(sink, quad, face, ao, level, pos, state, connects, glows, outline);
				}
			}
		}
	}

	@Override
	public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
		// Connected faces depend on the neighbours, so there is nothing to cache by.
		return this.quads.active() ? null : super.createGeometryKey(level, pos, state, random);
	}

	private record Sink(QuadEmitter emitter) implements TweakedQuads.QuadSink {
		@Override
		public void start(final BakedQuad quad, final @Nullable Direction cullFace, final boolean ambientOcclusion) {
			this.emitter.cullFace(cullFace);
			this.emitter.fromBakedQuad(quad);
			this.emitter.ambientOcclusion(ambientOcclusion ? TriState.DEFAULT : TriState.FALSE);
			this.emitter.shadeMode(ShadeMode.VANILLA);
		}

		@Override
		public void pos(final int vertex, final float x, final float y, final float z) {
			this.emitter.pos(vertex, x, y, z);
		}

		@Override
		public void uv(final int vertex, final float u, final float v, final TextureAtlasSprite sprite) {
			this.emitter.uv(vertex, u, v);
		}

		@Override
		public void glowing(final Direction normal, final float lift) {
			this.emitter.emissive(true);
			this.emitter.chunkLayer(ChunkSectionLayer.CUTOUT);
			this.emitter.ambientOcclusion(TriState.FALSE);
			this.emitter.tintIndex(-1);
			this.emitter.translate(normal.getStepX() * lift, normal.getStepY() * lift, normal.getStepZ() * lift);
		}

		@Override
		public void animated(final boolean animated) {
			this.emitter.animated(animated);
		}

		@Override
		public void emit() {
			this.emitter.emit();
		}
	}
}
