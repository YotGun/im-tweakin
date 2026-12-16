package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * #54 Durability bar colours and #58 the hotbar item count. Both change how item decorations are drawn
 * and nothing else, so they never affect the items themselves.
 */
public final class ItemBars {
	private static String parsedList = "";
	private static final Set<Identifier> SPECIAL = new HashSet<>();

	private ItemBars() {
	}

	/** #54: "Always Show" keeps the bar on undamaged tools and armour. */
	public static boolean barVisible(final ItemStack stack, final boolean vanilla) {
		return vanilla || Modules.DURABILITY_COLORS.enabled() && Modules.DURABILITY_COLORS_ALWAYS.get() && stack.isDamageableItem();
	}

	/** #54: the bar fades from the full colour to the empty colour (through the hues in between, like vanilla). */
	public static int barColor(final ItemStack stack, final int vanilla) {
		if (!Modules.DURABILITY_COLORS.enabled() || !stack.isDamageableItem() || stack.getMaxDamage() <= 0) {
			return vanilla;
		}

		float left = 1.0F - stack.getDamageValue() / (float) stack.getMaxDamage();
		int full = isSpecial(stack) ? Modules.DURABILITY_COLORS_SPECIAL_COLOR.get() : Modules.DURABILITY_COLORS_FULL.get();
		return hsvLerp(Math.clamp(left, 0.0F, 1.0F), Modules.DURABILITY_COLORS_EMPTY.get(), full);
	}

	private static boolean isSpecial(final ItemStack stack) {
		if (!Modules.DURABILITY_COLORS_SPECIAL.get()) {
			return false;
		}

		String list = Modules.DURABILITY_COLORS_SPECIAL_LIST.get();
		if (!list.equals(parsedList)) {
			parsedList = list;
			SPECIAL.clear();
			for (String part : list.split("[,\\s]+")) {
				Identifier id = Identifier.tryParse(part.trim().toLowerCase(Locale.ROOT));
				if (id != null && !part.isBlank()) {
					SPECIAL.add(id);
				}
			}
		}

		return SPECIAL.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()));
	}

	private static int hsvLerp(final float delta, final int from, final int to) {
		float[] a = hsv(from);
		float[] b = hsv(to);
		// Go round the colour wheel the short way, so red to purple passes through magenta, not green.
		float hueTo = b[0];
		if (hueTo - a[0] > 0.5F) {
			hueTo -= 1.0F;
		} else if (a[0] - hueTo > 0.5F) {
			hueTo += 1.0F;
		}

		float hue = Mth.lerp(delta, a[0], hueTo);
		return Mth.hsvToRgb(hue - (float) Math.floor(hue), Mth.lerp(delta, a[1], b[1]), Mth.lerp(delta, a[2], b[2]));
	}

	private static float[] hsv(final int rgb) {
		float r = (rgb >> 16 & 0xFF) / 255.0F;
		float g = (rgb >> 8 & 0xFF) / 255.0F;
		float b = (rgb & 0xFF) / 255.0F;
		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float delta = max - min;
		float hue;
		if (delta == 0.0F) {
			hue = 0.0F;
		} else if (max == r) {
			hue = ((g - b) / delta % 6.0F + 6.0F) % 6.0F / 6.0F;
		} else if (max == g) {
			hue = ((b - r) / delta + 2.0F) / 6.0F;
		} else {
			hue = ((r - g) / delta + 4.0F) / 6.0F;
		}

		return new float[] {hue, max == 0.0F ? 0.0F : delta / max, max};
	}

	/** #58: the total of this item in the whole inventory, if it is more than the stack shows. */
	public static @Nullable String hotbarCount(final Player player, final ItemStack stack) {
		if (!Modules.HOTBAR_COUNT.enabled() || stack.isEmpty() || !stack.isStackable()) {
			return null;
		}

		Inventory inventory = player.getInventory();
		int total = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack other = inventory.getItem(i);
			if (ItemStack.isSameItemSameComponents(other, stack)) {
				total += other.getCount();
			}
		}

		return total > stack.getCount() ? String.valueOf(total) : null;
	}
}
