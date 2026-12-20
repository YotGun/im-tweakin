package dev.yotgun.imtweakin.client.feature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.yotgun.imtweakin.client.config.Choices.TotemModel;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.ItemActivation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Totem Animation (2, 3): size, position, duration, hiding, and replacing the totem with a 3D player, both in the
 * pop animation and, optionally, the totem item itself (in hand, in the inventory, dropped or in item frames).
 *
 * <p>The mixins in {@code ScreenEffectRendererMixin}, {@code ItemActivationMixin} and {@code ItemModelResolverMixin}
 * call into this class.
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
		return Modules.BETTER_TOTEM.enabled() && Modules.TOTEM_ANIMATION.get();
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

	/** Whether {@code stack} should be drawn as the player model instead of the totem item. */
	public static boolean replacesItem(final ItemStack stack) {
		return usesPlayerModel() && Modules.TOTEM_ITEM.get() && stack.is(Items.TOTEM_OF_UNDYING) && skin(Minecraft.getInstance()) != null;
	}

	/** Draws a small 3D player with the chosen skin where the totem would be. */
	public static void submitPlayerModel(final PoseStack poseStack, final SubmitNodeCollector collector, final int lightCoords) {
		poseStack.pushPose();
		// Vanilla spins the totem 900 degrees on its way to the screen and back, so at its biggest it shows its back.
		// A flat totem looks the same from behind; a player doesn't, so turn it around to face you at that moment.
		poseStack.rotateDegrees(Axis.YP, 180.0F);
		submitFigure(poseStack, collector, lightCoords, OverlayTexture.NO_OVERLAY, 0);
		poseStack.popPose();
	}

	/**
	 * The player figure, centred on the origin and as tall as the totem item (one block), facing towards +Z.
	 * Entity models are drawn upside down and facing away; flipping Y and Z turns the player around and upright.
	 */
	private static void submitFigure(final PoseStack poseStack, final SubmitNodeCollector collector, final int lightCoords, final int overlayCoords, final int outlineColor) {
		Minecraft minecraft = Minecraft.getInstance();
		PlayerSkin skin = skin(minecraft);
		if (skin == null) {
			return;
		}

		Model.Simple model = model(minecraft, skin.model());
		poseStack.pushPose();
		// The player is 2 blocks tall, so half scale matches the size of the totem item.
		poseStack.scale(0.5F, -0.5F, -0.5F);
		// Model space runs from y = -0.5 (top of the head) to 1.5 (feet); centre it.
		poseStack.translate(0.0F, -0.5F, 0.0F);
		collector.submitModel(model, Unit.INSTANCE, poseStack, model.renderType(skin.body().texturePath()), lightCoords, overlayCoords, outlineColor);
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

	/**
	 * The totem item drawn as the player figure. It uses the totem's own model transforms (so it sits in the hand,
	 * the inventory slot or an item frame where the totem would), turned so the face is the side you look at.
	 */
	public static final class Doll implements SpecialModelRenderer<ItemDisplayContext> {
		public static final Doll INSTANCE = new Doll();
		private static final Vector3fc[] EXTENTS = {
			new Vector3f(0.25F, 0.0F, 0.4375F), new Vector3f(0.75F, 0.0F, 0.4375F), new Vector3f(0.25F, 1.0F, 0.4375F), new Vector3f(0.75F, 1.0F, 0.4375F),
			new Vector3f(0.25F, 0.0F, 0.5625F), new Vector3f(0.75F, 0.0F, 0.5625F), new Vector3f(0.25F, 1.0F, 0.5625F), new Vector3f(0.75F, 1.0F, 0.5625F)
		};

		/** Held in first person: upright, turned slightly toward the middle of the screen, rising out of the hand. */
		public static final ItemTransform FIRST_PERSON = new ItemTransform(
			new Vector3f(0.0F, -15.0F, 0.0F), new Vector3f(0.0F, 0.17F, -0.05F), new Vector3f(0.42F, 0.42F, 0.42F));

		private Doll() {
		}

		public static Vector3fc[] extents() {
			return EXTENTS;
		}

		@Override
		public void submit(
			final @Nullable ItemDisplayContext context, final PoseStack poseStack, final SubmitNodeCollector collector,
			final int lightCoords, final int overlayCoords, final boolean hasFoil, final int outlineColor
		) {
			poseStack.pushPose();
			// Item models span 0..1; the figure is drawn around its middle.
			poseStack.translate(0.5F, 0.5F, 0.5F);
			// First person has its own transform (FIRST_PERSON) that already faces the figure at you. Item frames
			// show the front, so the figure faces out of the frame.
			if (context == ItemDisplayContext.HEAD) {
				poseStack.rotateDegrees(Axis.YP, 180.0F);
			}

			submitFigure(poseStack, collector, lightCoords, overlayCoords, outlineColor);
			poseStack.popPose();
		}

		@Override
		public void getExtents(final Consumer<Vector3fc> output) {
			for (Vector3fc corner : EXTENTS) {
				output.accept(corner);
			}
		}

		@Override
		public @Nullable ItemDisplayContext extractArgument(final ItemStack stack) {
			return null;
		}
	}
}
