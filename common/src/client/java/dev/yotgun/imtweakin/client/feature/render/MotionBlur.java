package dev.yotgun.imtweakin.client.feature.render;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.Choices.MotionBlurMode;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.mixin.PostChainAccessor;
import dev.yotgun.imtweakin.client.mixin.PostPassAccessor;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * GPU Motion Blur post-effect applied after 3D world rendering and before HUD/GUI rendering, so the
 * crosshair, hotbar, and menus stay crisp. Supports directional camera-velocity blur, frame-rate-independent
 * temporal frame accumulation, or a hybrid of both.
 */
public final class MotionBlur {
	private static final Identifier POST_CHAIN_ID = Identifier.fromNamespaceAndPath(ImTweakin.MOD_ID, "motion_blur");
	private static final String UNIFORM_NAME = "MotionBlurConfig";
	private static final int UBO_SIZE = 32;

	private static @Nullable MappableRingBuffer uniformRing;
	private static boolean hasPrevFrame;
	private static float lastYaw;
	private static float lastPitch;
	private static float smoothVelX;
	private static float smoothVelY;
	private static long lastFrameNanos;
	private static int lastWidth;
	private static int lastHeight;
	private static @Nullable Object lastLevel;
	private static boolean failed;

	private MotionBlur() {
	}

	public static boolean failed() {
		return failed;
	}

	public static void reset() {
		hasPrevFrame = false;
		smoothVelX = 0.0F;
		smoothVelY = 0.0F;
		lastFrameNanos = 0L;
	}

	public static void onReload() {
		reset();
		failed = false;
		closeRing();
	}

	public static void close() {
		reset();
		closeRing();
	}

	private static void closeRing() {
		if (uniformRing != null) {
			try {
				uniformRing.close();
			} catch (Exception ignored) {
			}
			uniformRing = null;
		}
	}

	/** Called right after {@code GameRenderer.applyPostEffects()} when the 3D level was rendered. */
	public static void apply(final Minecraft minecraft, final RenderTarget mainTarget, final CrossFrameResourcePool resourcePool) {
		if (!Modules.MOTION_BLUR.enabled() || failed || minecraft.level == null) {
			reset();
			return;
		}

		float strength = Modules.MOTION_BLUR_STRENGTH.getFloat();
		if (strength <= 0.005F) {
			reset();
			return;
		}

		if (minecraft.level != lastLevel || mainTarget.width != lastWidth || mainTarget.height != lastHeight) {
			reset();
			lastLevel = minecraft.level;
			lastWidth = mainTarget.width;
			lastHeight = mainTarget.height;
		}

		PostChain chain = minecraft.getShaderManager().getPostChain(POST_CHAIN_ID, LevelTargetBundle.MAIN_TARGETS);
		if (chain == null) {
			return;
		}

		List<PostPass> passes = ((PostChainAccessor) chain).imtweakin$passes();
		if (passes.isEmpty()) {
			return;
		}
		Map<String, GpuBuffer> uniforms = ((PostPassAccessor) passes.getFirst()).imtweakin$customUniforms();
		if (!uniforms.containsKey(UNIFORM_NAME)) {
			return;
		}

		long now = System.nanoTime();
		float dt = lastFrameNanos == 0L ? (1.0F / 60.0F) : Math.clamp((now - lastFrameNanos) / 1_000_000_000.0F, 0.001F, 0.1F);
		lastFrameNanos = now;

		Camera camera = minecraft.gameRenderer.mainCamera();
		float yaw = camera.yRot();
		float pitch = camera.xRot();

		float velX = 0.0F;
		float velY = 0.0F;
		float blend = 0.0F;
		boolean pausedOrGui = minecraft.isPaused() || minecraft.gui.screen() != null;

		if (!hasPrevFrame || pausedOrGui) {
			smoothVelX = 0.0F;
			smoothVelY = 0.0F;
		} else {
			float dYaw = Mth.wrapDegrees(yaw - lastYaw);
			float dPitch = pitch - lastPitch;
			// Ignore huge camera jumps (teleports / perspective swaps)
			if (Math.abs(dYaw) > 65.0F || Math.abs(dPitch) > 65.0F) {
				smoothVelX = 0.0F;
				smoothVelY = 0.0F;
			} else {
				float smoothing = 1.0F - (float) Math.exp(-dt * 28.0F);
				smoothVelX += (dYaw - smoothVelX) * smoothing;
				smoothVelY += (dPitch - smoothVelY) * smoothing;

				MotionBlurMode mode = Modules.MOTION_BLUR_MODE.get();
				if (mode != MotionBlurMode.ACCUMULATION) {
					float dirScale = strength * 0.0028F;
					velX = Math.clamp(smoothVelX * dirScale, -0.045F, 0.045F);
					velY = Math.clamp(-smoothVelY * dirScale, -0.045F, 0.045F);
				}

				if (mode != MotionBlurMode.CAMERA) {
					// Frame-rate independent temporal blend: target retention normalized to 60 FPS
					float baseBlend = mode == MotionBlurMode.ACCUMULATION
						? strength * 0.72F
						: strength * 0.36F;
					blend = Math.clamp((float) Math.pow(baseBlend, dt * 60.0F), 0.0F, 0.82F);
				}
			}
		}

		lastYaw = yaw;
		lastPitch = pitch;
		hasPrevFrame = true;

		float samples = Modules.MOTION_BLUR_MODE.is(MotionBlurMode.ACCUMULATION)
			? 1.0F
			: Modules.MOTION_BLUR_SAMPLES.getFloat();

		try {
			if (uniformRing == null) {
				uniformRing = new MappableRingBuffer(
					() -> "imtweakin:motion_blur_ubo",
					GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE,
					UBO_SIZE
				);
			}

			GpuBuffer current = uniformRing.currentBuffer();
			try (GpuBufferSlice.MappedView view = current.map(false, true)) {
				Std140Builder.intoBuffer(view.data())
					.putVec2(velX, velY)
					.putFloat(strength)
					.putFloat(blend)
					.putFloat(samples);
			}

			GpuBuffer original = uniforms.put(UNIFORM_NAME, current);
			try {
				chain.process(mainTarget, resourcePool);
			} finally {
				if (original != null) {
					uniforms.put(UNIFORM_NAME, original);
				}
				uniformRing.rotate();
			}
		} catch (Exception e) {
			ImTweakin.LOGGER.error("Motion blur post-effect failed; disabling until reload", e);
			failed = true;
			closeRing();
		}
	}
}
