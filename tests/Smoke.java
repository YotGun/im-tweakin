package audit;

import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.*;
import dev.yotgun.imtweakin.client.feature.inventory.*;
import dev.yotgun.imtweakin.client.feature.survival.SignCopy;
import dev.yotgun.imtweakin.client.hud.HudManager;
import dev.yotgun.imtweakin.server.CheatPermissions;
import java.util.List;
import dev.yotgun.imtweakin.client.platform.ClientPlatform;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** Loader-neutral smoke test; tests/audit_client.py starts it from a small per-loader entrypoint. */
public final class Smoke {
	private int stage, ticks, elapsed;
	private volatile Throwable failure;
	private volatile boolean verified;

	public static void start() {
		new Smoke().listen();
	}

	private void listen() {
		ClientPlatform.INSTANCE.onTickEnd(client -> {
			try {
				if (failure != null) {
					throw new AssertionError(failure);
				}
				if (++elapsed > 3600) {
					throw new AssertionError("Timed out during stage " + stage);
				}
				step(client);
			} catch (Throwable e) {
				ImTweakin.LOGGER.error("IMT_SMOKE_FAIL stage {}", stage, e);
				client.stop();
			}
		});
	}

	private static void check(boolean pass, String label) {
		if (!pass) {
			throw new AssertionError(label);
		}
	}

	private void step(Minecraft mc) {
		if (stage == 0 && mc.gui.screen() instanceof TitleScreen && mc.gui.overlay() == null && ticks == 0) {
			ticks = 1;
			mc.gui.setScreen(new dev.yotgun.imtweakin.client.gui.menu.TweakinScreen(mc.gui.screen()));
			return;
		}
		if (stage == 0 && mc.gui.screen() instanceof dev.yotgun.imtweakin.client.gui.menu.TweakinScreen screen) {
			if (++ticks == 24) {
				screen.onClose();
			}
			return;
		}
		if (stage == 0 && mc.gui.screen() instanceof TitleScreen title && mc.gui.overlay() == null) {
			check(!Modules.POTION_HUD_HIDE_VANILLA.get() && Modules.PUMPKIN_BLUR_OPACITY.get() == 0.4
				&& Modules.POWDER_SNOW_OPACITY.get() == 1 && Modules.END_CRYSTALS_SCALE.get() == 1, "migration");
			var ids = new java.util.HashSet<String>();
			var cheats = new java.util.HashSet<String>();
			var bindings = new java.util.HashSet<String>();
			for (var module : Modules.all()) {
				var key = net.minecraft.client.KeyMapping.get(module.shortcut());
				check(key != null && bindings.add(module.shortcut()) && module.keyNames().contains(module.shortcut())
					&& net.minecraft.locale.Language.getInstance().has(module.shortcut()), "shortcut " + module.id());
				check(ids.add(module.id()), "duplicate " + module.id());
				check(net.minecraft.locale.Language.getInstance().has(module.translationKey())
					&& net.minecraft.locale.Language.getInstance().has(module.translationKey() + ".desc"), module.id());
				if (module.isCheat()) {
					check(!module.enabled() && !module.switchedOn(), "cheat defaults " + module.id());
					cheats.add(module.id());
				}
			}
			check(ids.size() == 109 && cheats.equals(java.util.Set.copyOf(dev.yotgun.imtweakin.CheatModules.IDS)), "registry");
			for (var mapping : mc.options.keyMappings) {
				check(!mapping.getName().startsWith("key.imtweakin.") || mapping.getDefaultKey().equals(mapping.getName().equals("key.imtweakin.open_menu")
					? InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_RSHIFT) : InputConstants.UNKNOWN), "default key " + mapping.getName());
			}
			int defaultsOn = 0;
			for (var module : Modules.all()) {
				if (module.hasToggle() && module != Modules.NO_RENDER && module != Modules.POTION_HUD) {
					check(module.switchedOn() == module.enabledByDefault(), "fresh default " + module.id());
				}
				defaultsOn += module.enabledByDefault() ? 1 : 0;
			}
			check(defaultsOn == 13 && Modules.BETTER_TOTEM.enabledByDefault() && !Modules.ENTITY_OUTLINES.enabledByDefault(), "default-on set");
			layouts();
			stage++;
			mc.createWorldOpenFlows().createFreshLevel("Audit", new LevelSettings("Audit", GameType.SURVIVAL,
				LevelSettings.DifficultySettings.DEFAULT, false, WorldDataConfiguration.DEFAULT),
				new WorldOptions(42L, false, false), WorldPresets::createNormalWorldDimensions, title);
			return;
		}
		if (mc.player == null || mc.level == null || mc.gui.screen() != null || ++ticks < 25) {
			return;
		}
		var menu = mc.player.inventoryMenu;
		var server = mc.getSingleplayerServer();
		switch (stage) {
			case 1 -> {
				layouts();
				check(DataStore.sign().isEmpty() && Modules.SEED_MAP_SEED.get().isEmpty(), "unscoped data imported");
				var choices = Modules.SOUND_BLOCKER_SOUNDS;
				String full = "a".repeat(choices.maxLength() - 5);
				choices.set(full);
				choices.toggle("minecraft:entity.cow.ambient");
				check(choices.get().equals(full), "partial ID");
				choices.reset();
				Modules.AUTO_TOTEM.set(true);
				Modules.BETTER_TOTEM.setEnabled(false);
				HudManager.elements().stream().filter(e -> e.module() == Modules.BETTER_TOTEM).findFirst().orElseThrow().setShown(true);
				check(!Modules.BETTER_TOTEM.enabled(), "counter activated parent");
				Presets.applyVanilla();
				SignCopy.remember(new String[] {"off_fixture", "", "", ""});
				check(DataStore.sign().isEmpty(), "sign capture");
				Modules.CONTAINER_SEARCH.setEnabled(true);
				Modules.RECIPE_LOOKUP.setEnabled(true);
				var inv = mc.player.getInventory();
				var chest = new ContainerScreen(ChestMenu.sixRows(99, inv), inv, Component.literal("Ender Chest Supplies"));
				mc.gui.setScreen(chest);
				chest.resize(320, 240);
				check(!EnderChestCache.isEnderChest(chest), "false chest");
				check(ContainerSearch.focus(chest) && chest.isInputCaptured() && chest.charTyped(new CharacterEvent('a')), "search focus");
				check(chest.children().stream().anyMatch(w -> w instanceof net.minecraft.client.gui.components.Button button
					&& button.isVisible() && button.getMessage().getString().equals("Recipes") && button.getRight() <= 320), "compact recipe button");
				mc.gui.setScreen(null);
				menu.getSlot(9).set(new ItemStack(Items.STONE, 10));
				menu.getSlot(10).set(new ItemStack(Items.BUNDLE));
				Modules.INVENTORY_SORT.setEnabled(true);
				Modules.INVENTORY_SORT_ORDER.set(Choices.SortOrder.NAME);
				InventorySort.sort(mc, menu, false);
				check(menu.getSlot(9).getItem().getCount() == 10 && menu.getSlot(10).getItem().is(Items.BUNDLE)
					&& menu.getCarried().isEmpty(), "bundle moved");
				menu.getSlot(10).set(new ItemStack(Items.APPLE));
				Modules.INTERFACE_SERVER_COMPAT.set(true);
				InventorySort.sort(mc, menu, false);
				check(ClickPacer.isBusy(), "sort missing");
				Presets.applyVanilla();
				check(!ClickPacer.isBusy(), "sort survived preset");
				var fps = KeyMapping.get(Modules.FPS.shortcut());
				var noFall = KeyMapping.get(Modules.NO_FALL.shortcut());
				check(fps.isUnbound() && noFall.isUnbound(), "new shortcuts should start unbound");
				fps.setKey(InputConstants.Type.MOUSE.getOrCreate(7));
				noFall.setKey(InputConstants.Type.MOUSE.getOrCreate(8));
				KeyMapping.resetMapping();
				KeyMapping.click(InputConstants.Type.MOUSE.getOrCreate(7));
				KeyMapping.click(InputConstants.Type.MOUSE.getOrCreate(8));
				Modules.FLIGHT.setEnabled(true);
				check(!Modules.FLIGHT.enabled(), "unauthorized flight");
				server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "imtweakin enable flight"));
			}
			case 2 -> {
				check(Modules.FPS.enabled() && !Modules.NO_FALL.switchedOn(), "module shortcut or cheat gate");
				KeyMapping.click(InputConstants.Type.MOUSE.getOrCreate(7));
				check(menu.getSlot(9).getItem().is(Items.STONE), "queued click after disable");
				check(Modules.FLIGHT.enabled() && mc.player.getAbilities().mayfly && !CheatAccess.allowed(Modules.XRAY), "flight grant");
				server.execute(() -> {
					var player = server.getPlayerList().getPlayers().getFirst();
					float before = player.getHealth();
					player.causeFallDamage(7, 1, player.damageSources().fall());
					verified = player.getHealth() < before;
					server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "tweakin disable all");
				});
			}
			case 3 -> {
				check(!Modules.FPS.enabled(), "shortcut disable");
				check(verified, "flight alone prevented fall damage");
				verified = false;
				check(!Modules.FLIGHT.enabled() && !mc.player.getAbilities().mayfly && Modules.FLIGHT.switchedOn(), "flight revocation");
				server.execute(() -> {
					try {
						var file = CheatPermissions.class.getDeclaredField("file");
						file.setAccessible(true);
						var original = (java.nio.file.Path) file.get(null);
						var ids = List.of("xray");
						check(CheatPermissions.set(server, ids, true).status() == CheatPermissions.Status.COMMITTED, "grant");
						try {
							file.set(null, original.getParent());
							check(CheatPermissions.set(server, ids, false).status() == CheatPermissions.Status.FAILED
								&& !CheatPermissions.isAllowed("xray") && CheatPermissions.pending(), "failed revocation");
							check(CheatPermissions.set(server, ids, true).status() == CheatPermissions.Status.FAILED
								&& !CheatPermissions.isAllowed("xray"), "failed grant");
						} finally {
							file.set(null, original);
						}
						CheatPermissions.flush();
						check(!CheatPermissions.pending() && !java.nio.file.Files.readString(original).contains("xray"), "retry");
					} catch (Throwable e) {
						failure = e;
					}
				});
			}
			case 4 -> {
				server.execute(() -> {
					var player = server.getPlayerList().getPlayers().getFirst();
					player.inventoryMenu.getSlot(9).set(new ItemStack(Items.STONE, 10));
					player.inventoryMenu.getSlot(10).set(new ItemStack(Items.APPLE));
					player.inventoryMenu.getSlot(11).set(new ItemStack(Items.BUNDLE));
					player.inventoryMenu.broadcastChanges();
					player.getAbilities().mayfly = true;
					player.getAbilities().setFlyingSpeed(0.09F);
					player.onUpdateAbilities();
					CheatPermissions.set(server, List.of("flight"), true);
				});
			}
			case 5 -> {
				check(mc.player.getAbilities().mayfly && Modules.FLIGHT.enabled(), "external ability");
				Modules.FLIGHT.setEnabled(false);
				Modules.INVENTORY_SORT.setEnabled(true);
				Modules.INTERFACE_CLICK_DELAY.set(2);
				InventorySort.sort(mc, menu, false);
				ClickPacer.tick(mc);
				check(menu.getCarried().is(Items.APPLE), "sort did not start");
				Modules.INVENTORY_SORT.setEnabled(false);
				check(menu.getCarried().isEmpty() && menu.getSlot(10).getItem().is(Items.APPLE), "cancel after pickup");
			}
			case 6 -> {
				check(mc.player.getAbilities().mayfly && mc.player.getAbilities().getFlyingSpeed() == 0.09F, "external ability lost");
				check(menu.getSlot(9).getItem().getCount() == 10 && menu.getSlot(10).getItem().is(Items.APPLE), "rollback desync");
				Modules.INVENTORY_SORT.setEnabled(true);
				InventorySort.sort(mc, menu, false);
				InventorySort.sort(mc, menu, false);
			}
			case 7 -> {
				check(menu.getSlot(9).getItem().is(Items.APPLE) && menu.getSlot(10).getItem().getCount() == 10
					&& menu.getSlot(11).getItem().is(Items.BUNDLE) && menu.getCarried().isEmpty(), "paced sort");
				server.execute(() -> {
					var remote = server.getPlayerList().getPlayers().getFirst().inventoryMenu;
					verified = remote.getSlot(9).getItem().is(Items.APPLE) && remote.getSlot(10).getItem().getCount() == 10
						&& remote.getSlot(11).getItem().is(Items.BUNDLE) && remote.getCarried().isEmpty();
				});
			}
			case 8 -> {
				check(verified, "server mismatch");
				var index = dev.yotgun.imtweakin.client.feature.inventory.recipes.RecipeIndex.get();
				if (index == null) {
					return;
				}
				check(!index.vanillaOnly() && !index.recipesFor(Items.CRAFTING_TABLE).isEmpty(), "recipe snapshot");
				Modules.NO_FALL.setEnabled(true);
				check(!Modules.NO_FALL.enabled(), "no fall ran before approval");
				server.execute(() -> CheatPermissions.set(server, List.of("no_fall"), true));
			}
			case 9 -> {
				check(Modules.NO_FALL.enabled(), "no fall approval");
				verified = false;
				server.execute(() -> {
					var player = server.getPlayerList().getPlayers().getFirst();
					player.getAbilities().mayfly = false;
					player.onUpdateAbilities();
					float before = player.getHealth();
					player.hurtServer(player.level(), player.damageSources().fall(), 2);
					if (player.getHealth() == before) {
						CheatPermissions.set(server, List.of("no_fall"), false);
						player.hurtServer(player.level(), player.damageSources().fall(), 2);
						verified = player.getHealth() < before;
					}
				});
			}
			case 10 -> {
				check(verified && !Modules.NO_FALL.enabled(), "server fall damage before/after revocation");
				server.execute(() -> server.getPlayerList().getPlayers().getFirst().setGameMode(GameType.CREATIVE));
			}
			case 11 -> {
				check(mc.player.hasInfiniteMaterials(), "creative mode");
				var creative = new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(
					mc.player, mc.player.connection.enabledFeatures(), false);
				mc.gui.setScreen(creative);
				try {
					var tabClass = net.minecraft.world.item.CreativeModeTab.class;
					var tab = net.minecraft.world.item.CreativeModeTabs.tabs().stream()
						.filter(t -> t.getType() == net.minecraft.world.item.CreativeModeTab.Type.INVENTORY).findFirst().orElseThrow();
					var select = creative.getClass().getDeclaredMethod("selectTab", tabClass);
					select.setAccessible(true);
					select.invoke(creative, tab);
				} catch (ReflectiveOperationException e) {
					throw new AssertionError(e);
				}
				check(creative.isInventoryOpen(), "creative inventory tab");
				var picker = creative.getMenu();
				verified = false;
				for (int i = 0; i < picker.slots.size(); i++) {
					check(Slots.menuIndex(picker, picker.getSlot(i)) == i, "creative index " + i);
				}
				Modules.INTERFACE_SERVER_COMPAT.set(false);
				Modules.INVENTORY_SORT_ORDER.set(Choices.SortOrder.COUNT);
				InventorySort.sort(mc, picker, false);
				check(menu.getSlot(9).getItem().getCount() == 10 && menu.getSlot(10).getItem().is(Items.APPLE)
					&& menu.getSlot(11).getItem().is(Items.BUNDLE) && picker.getCarried().isEmpty(), "creative sort " + menu.getSlot(9).getItem() + " / " + menu.getSlot(10).getItem() + " / " + picker.getCarried());
				// Close like Escape does, so the player's open menu goes back to the inventory.
				creative.onClose();
			}
			case 12 -> {
				check(menu.getSlot(9).getItem().getCount() == 10 && menu.getSlot(10).getItem().is(Items.APPLE)
					&& menu.getSlot(11).getItem().is(Items.BUNDLE) && menu.getCarried().isEmpty(), "creative client after sync");
				server.execute(() -> {
					var remote = server.getPlayerList().getPlayers().getFirst().inventoryMenu;
					verified = remote.getSlot(9).getItem().getCount() == 10 && remote.getSlot(10).getItem().is(Items.APPLE)
						&& remote.getSlot(11).getItem().is(Items.BUNDLE) && remote.getCarried().isEmpty();
				});
			}
			case 13 -> {
				check(verified, "creative server mismatch");
				// Exercise GPU Motion Blur, Dynamic Lighting, Radius Overlays, Mouse Tuning and new HUDs live
				Modules.MOTION_BLUR.setEnabled(true);
				Modules.DYNAMIC_LIGHTING.setEnabled(true);
				Modules.RADIUS_OVERLAYS.setEnabled(true);
				Modules.MOUSE_TUNING.setEnabled(true);
				Modules.MUSIC_HUD.setEnabled(true);
				Modules.HORSE_STATS.setEnabled(true);
				Modules.CHUNK_ENTITY_HUD.setEnabled(true);
				mc.player.getInventory().setItem(mc.player.getInventory().getSelectedSlot(), new ItemStack(Items.TORCH));
				var chain = mc.getShaderManager().getPostChain(
					net.minecraft.resources.Identifier.fromNamespaceAndPath(ImTweakin.MOD_ID, "motion_blur"),
					net.minecraft.client.renderer.LevelTargetBundle.MAIN_TARGETS
				);
				check(chain != null, "motion_blur post_effect failed to load");
			}
			case 14 -> {
				check(!dev.yotgun.imtweakin.client.feature.render.MotionBlur.failed(), "motion_blur GPU pass failed");
				check(dev.yotgun.imtweakin.client.feature.world.DynamicLighting.active(), "dynamic_lighting did not activate for held torch");
				Presets.applyVanilla();
				server.execute(() -> server.getPlayerList().getPlayers().getFirst().setGameMode(GameType.SURVIVAL));
			}
			case 15 -> {
				check(!mc.player.hasInfiniteMaterials(), "survival mode");
				// Synced stone, apple, bundle in 9-11: with containers on, the bundle moves via hotbar swaps.
				Modules.INVENTORY_SORT.setEnabled(true);
				Modules.INVENTORY_SORT_ORDER.set(Choices.SortOrder.NAME);
				Modules.INVENTORY_SORT_CONTAINERS.set(true);
				var hotbar = new java.util.ArrayList<ItemStack>();
				for (int i = 0; i < 9; i++) {
					hotbar.add(mc.player.getInventory().getItem(i).copy());
				}
				InventorySort.sort(mc, menu, false);
				check(menu.getSlot(9).getItem().is(Items.APPLE) && menu.getSlot(10).getItem().is(Items.BUNDLE)
					&& menu.getSlot(11).getItem().is(Items.STONE) && menu.getCarried().isEmpty(), "bundle sort " + menu.getSlot(9).getItem() + " / " + menu.getSlot(10).getItem() + " / " + menu.getSlot(11).getItem());
				for (int i = 0; i < 9; i++) {
					check(ItemStack.matches(hotbar.get(i), mc.player.getInventory().getItem(i)), "bundle sort hotbar " + i);
				}
				Modules.INVENTORY_SORT_CONTAINERS.set(false);
			}
			case 16 -> {
				// A stage later, so the server has handled the swap clicks.
				verified = false;
				server.execute(() -> {
					var remote = server.getPlayerList().getPlayers().getFirst().inventoryMenu;
					verified = remote.getSlot(9).getItem().is(Items.APPLE) && remote.getSlot(10).getItem().is(Items.BUNDLE)
						&& remote.getSlot(11).getItem().is(Items.STONE) && remote.getCarried().isEmpty();
					if (!verified) {
						ImTweakin.LOGGER.error("IMT_REMOTE {} / {} / {} / {}", remote.getSlot(9).getItem(), remote.getSlot(10).getItem(),
							remote.getSlot(11).getItem(), remote.getCarried());
					}
				});
			}
			case 17 -> {
				check(verified, "bundle sort server mismatch");
				// One key per module: switching Freecam on is what enters freecam.
				check(KeyMapping.get("key.imtweakin.module.freecam") == null && KeyMapping.get("key.imtweakin.module.zoom") == null
					&& KeyMapping.get("key.imtweakin.module.waypoints") != null, "merged keys");
				Modules.FREECAM.setEnabled(true);
			}
			case 18 -> {
				check(dev.yotgun.imtweakin.client.feature.CameraControl.freecam(), "freecam from switch");
				Modules.FREECAM.setEnabled(false);
				Modules.AUTOCLICKER.setEnabled(true);
			}
			case 19 -> {
				check(!dev.yotgun.imtweakin.client.feature.CameraControl.freecam()
					&& dev.yotgun.imtweakin.client.feature.Autoclicker.active(), "session switches");
				Presets.applyVanilla();
				ImTweakin.LOGGER.info("IMT_SMOKE_PASS");
				mc.stop();
			}
		}
		stage++;
		ticks = 0;
	}

	private static void screens() {
		for (int width : new int[]{320, 385, 399, 400, 401, 531, 532, 533, 854}) {
			for (int height : new int[]{180, 240, 480}) {
				var map = new dev.yotgun.imtweakin.client.gui.SeedMapScreen(null);
				map.init(width, height);
				int last = 0;
				for (var widget : map.children()) {
					if (widget instanceof dev.yotgun.imtweakin.client.gui.ui.TextField field) {
						check(field.fieldX() >= last && field.fieldX() + field.fieldWidth() <= width, "map header " + width);
						last = field.fieldX() + field.fieldWidth();
					}
				}
				var editor = new dev.yotgun.imtweakin.client.gui.HudEditorScreen(null, null);
				editor.init(width, height);
				var menu = new dev.yotgun.imtweakin.client.gui.menu.TweakinScreen(null);
				menu.init(width, height);
				var shots = new dev.yotgun.imtweakin.client.gui.ScreenshotManagerScreen(null, null);
				shots.init(width, height);
				for (var screen : List.of(editor, menu, shots)) {
					for (var child : screen.children()) {
						if (child instanceof net.minecraft.client.gui.components.AbstractWidget widget && widget.isVisible()) {
							check(widget.getX() >= 0 && widget.getRight() <= width, "off screen " + child.getClass() + " at " + width);
						}
					}
				}
				shots.removed();
			}
		}
	}

	private static void layouts() {
		screens();
		for (var element : HudManager.elements()) {
			element.module().setEnabled(true);
		}
		// The totem counter starts off; the layout pass needs every card.
		Modules.TOTEM_COUNTER.set(true);
		int[][] sizes = {{320,180},{320,240},{360,640},{385,240},{400,300},{426,240},{480,270},{640,360},{854,480},{1280,540},{1920,1080}};
		int count = 0, omitted = 0;
		for (var style : Choices.HudStyle.values()) {
			Modules.INTERFACE_HUD_STYLE.set(style);
			for (double scale : new double[] {0.5, 0.9, 1, 1.5}) {
				Modules.INTERFACE_HUD_SCALE.set(scale);
				for (int[] size : sizes) {
					var placed = HudManager.layoutAll(size[0], size[1], true);
					int missing = (style == Choices.HudStyle.UNIFIED ? 17 : 21) - placed.size();
					if (missing != 0 && omitted == 0) {
						var ids = new java.util.ArrayList<String>();
						for (var element : HudManager.elements()) {
							if (placed.stream().noneMatch(p -> p.element() == element)) {
								ids.add(element.module().id() + " shown=" + element.shown());
							}
						}
						ImTweakin.LOGGER.info("IMT_MISSING {} {} {}x{}: {}", style, scale, size[0], size[1], ids);
					}
					omitted += missing;
					for (int i = 0; i < placed.size(); i++) {
						var a = placed.get(i).bounds();
						check(a.x() >= 0 && a.y() >= 0 && a.x() + a.w() <= size[0] && a.y() + a.h() <= size[1], "bounds");
						for (int j = 0; j < i; j++) {
							var b = placed.get(j).bounds();
							check(a.x() + a.w() <= b.x() || b.x() + b.w() <= a.x() || a.y() + a.h() <= b.y() || b.y() + b.h() <= a.y(), "overlap");
						}
					}
					count++;
				}
			}
		}
		ImTweakin.LOGGER.info("IMT_LAYOUTS {} cases, {} missing cards", count, omitted);
		check(omitted == 0, "missing preview cards");
		Modules.TOTEM_COUNTER.set(false);
		Presets.applyVanilla();
	}
}
