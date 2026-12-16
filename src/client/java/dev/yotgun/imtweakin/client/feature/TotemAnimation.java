package dev.yotgun.imtweakin.client.feature;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yotgun.imtweakin.client.config.Choices.TotemModel;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.player.ItemActivation;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;
import org.jspecify.annotations.Nullable;

/**
 * Totem Animation (2, 3): size, position, duration, hiding, and replacing the totem with a 3D player.
 *
 * <p>The mixins in {@code ScreenEffectRendererMixin} and {@code ItemActivationMixin} call into this class.
 */
public final class TotemAnimation {
	/** Length of the current animation in ticks. Vanilla is 40. Remembered per animation so changing the setting mid-animation is safe. */
	private static int length = ItemActivation.ANIMATION_LENGTH;

	private static @Nullable EntityModelSet bakedFrom;
	private static Model.@Nullable Simple wideModel;
	private static Model.@Nullable Simple slimModel;

	private static String lookupName = "";
	private static @Nullable Supplier<PlayerSkin> lookup;

	private TotemAnimation() {
	}

	private static boolean active() {
		return Modules.TOTEM_ANIMATION.enabled();
	}

	/** Called when an animation starts. Returns its length in ticks. */
	public static int start() {
		length = active() ? Math.max(5, Mth.floor(ItemActivation.ANIMATION_LENGTH * Modules.TOTEM_DURATION.get())) : ItemActivation.ANIMATION_LENGTH;
		return length;
	}

	public static int length() {
		return length;
	}

	public static boolean hidden() {
		return active() && Modules.TOTEM_HIDE.get();
	}

	public static float scale() {
		return active() ? Modules.TOTEM_SCALE.getFloat() : 1.0F;
	}

	/** Horizontal offset as a fraction of half the screen width (positive is right). */
	public static float offsetX() {
		return active() ? Modules.TOTEM_OFFSET_X.getFloat() : 0.0F;
	}

	/** Vertical offset as a fraction of half the screen height (positive is up). */
	public static float offsetY() {
		return active() ? Modules.TOTEM_OFFSET_Y.getFloat() : 0.0F;
	}

	public static boolean usesPlayerModel() {
		return active() && !Modules.TOTEM_MODEL.is(TotemModel.TOTEM);
	}

	/** Draws a small 3D player with the chosen skin where the totem would be. */
	public static void submitPlayerModel(final PoseStack poseStack, final SubmitNodeCollector collector, final int lightCoords) {
		Minecraft minecraft = Minecraft.getInstance();
		PlayerSkin skin = skin(minecraft);
		if (skin == null) {
			return;
		}

		Model.Simple model = model(minecraft, skin.model());
		poseStack.pushPose();
		// Entity models are drawn upside down and facing away; flipping Y and Z turns the player towards the camera.
		// The player is 2 blocks tall, so half scale matches the size of the totem item.
		poseStack.scale(0.5F, -0.5F, -0.5F);
		// Model space runs from y = -0.5 (top of the head) to 1.5 (feet); centre it on the animation.
		poseStack.translate(0.0F, -0.5F, 0.0F);
		collector.submitModel(model, Unit.INSTANCE, poseStack, model.renderType(skin.body().texturePath()), lightCoords, OverlayTexture.NO_OVERLAY, 0);
		poseStack.popPose();
	}

	private static @Nullable PlayerSkin skin(final Minecraft minecraft) {
		String name = Modules.TOTEM_PLAYER_NAME.get().trim();
		if (Modules.TOTEM_MODEL.is(TotemModel.PLAYER_SKIN) && !name.isEmpty()) {
			if (lookup == null || !name.equalsIgnoreCase(lookupName)) {
				// Resolves the name in the background (same cache player heads use) and shows a default skin until it is ready.
				lookup = minecraft.playerSkinRenderCache().createSkinLookup(ResolvableProfile.createUnresolved(name));
				lookupName = name;
			}

			return lookup.get();
		}

		return minecraft.player != null ? minecraft.player.getSkin() : null;
	}

	private static Model.Simple model(final Minecraft minecraft, final PlayerModelType type) {
		EntityModelSet models = minecraft.getEntityModels();
		if (models != bakedFrom || wideModel == null || slimModel == null) {
			// Rebake after a resource reload so resource packs that change the player model are picked up.
			wideModel = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
			slimModel = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
			bakedFrom = models;
		}

		return type == PlayerModelType.SLIM ? slimModel : wideModel;
	}
}
