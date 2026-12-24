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
			check(defaultsOn == 14 && Modules.BETTER_TOTEM.enabledByDefault() && !Modules.ENTITY_OUTLINES.enabledByDefault(), "default-on set");
			layouts();
			stage++;
			mc.createWorldOpenFlows().createFreshLevel("Audit", new LevelSettings("Audit", GameType.SURVIVAL,
				LevelSettings.DifficultySettings.DEFAULT, false, WorldDataConfiguration.DEFAULT),
				new WorldOptions(42L, false, false), WorldPresets::createNormalWorldDimensions, title);
			return;
		}
		if (stage == 20 && mc.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen && !verified) {
			if (++ticks > 5) {
				check(!dev.yotgun.imtweakin.client.feature.CameraControl.freecam(), "freecam survived death");
				verified = true;
				ticks = 0;
				mc.player.respawn();
				mc.gui.setScreen(null);
			}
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
				regressions(mc);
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
				Modules.FREECAM.setEnabled(true);
				verified = false;
				server.execute(() -> {
					var player = server.getPlayerList().getPlayers().getFirst();
					player.kill(player.level());
				});
			}
			case 20 -> {
				if (!verified) {
					return; // Not dead yet; the overall timeout catches a player who never dies.
				}
				check(mc.player.isAlive() && !dev.yotgun.imtweakin.client.feature.CameraControl.freecam(), "freecam after respawn");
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

	private static Object field(Object owner, String name) {
		for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) {
			try {
				var field = type.getDeclaredField(name);
				field.setAccessible(true);
				return field.get(owner);
			} catch (NoSuchFieldException ignored) {
				// In a superclass.
			} catch (IllegalAccessException e) {
				throw new AssertionError(e);
			}
		}
		throw new AssertionError("no field " + name);
	}

	private static net.minecraft.client.input.MouseButtonEvent mouse(double x, double y, int button) {
		return new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(button, 0));
	}

	private static boolean key(net.minecraft.client.gui.screens.Screen screen, int key) {
		return screen.keyPressed(new net.minecraft.client.input.KeyEvent(key, 0, 0, false));
	}

	/** One check for each bug that was fixed, so it stays fixed. */
	private static void regressions(Minecraft mc) {
		// Values can be typed with a decimal comma; whole numbers may group thousands.
		int integers = 0, decimals = 0;
		for (var module : Modules.all()) {
			for (var setting : module.settings()) {
				if (!(setting instanceof SliderSetting slider)) {
					continue;
				}
				double min = (double) field(slider, "min"), max = (double) field(slider, "max"), before = slider.get();
				var format = (ValueFormat) field(slider, "format");
				slider.set(Math.floor((min + max) / 2));
				double expected = slider.get();
				String typed = String.format(java.util.Locale.ROOT, format == ValueFormat.INTEGER ? "%,.0f" : "%.1f",
					format == ValueFormat.PERCENT || format == ValueFormat.PERCENT_OR_OFF ? expected * 100 : expected);
				if (format == ValueFormat.INTEGER) {
					integers++;
				} else {
					typed = typed.replace('.', ',');
					decimals++;
				}
				slider.set(min);
				check(slider.parseAndSet(typed) && Math.abs(slider.get() - expected) < 0.051, "typed " + module.id() + " " + typed + " -> " + slider.get());
				slider.set(before);
			}
		}
		check(integers > 0 && decimals > 0, "slider coverage " + integers + "/" + decimals);

		// Mute When Unfocused lowers every category, sliders included, and gives all of it back.
		var master = mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER);
		double masterBefore = master.get();
		boolean focusedBefore = mc.isWindowActive();
		master.set(0.8);
		Modules.UNFOCUSED.setEnabled(true);
		Modules.UNFOCUSED_VOLUME.set(0.5);
		for (boolean focused : new boolean[]{true, false, true}) {
			set(mc.getWindow(), "focused", focused);
			dev.yotgun.imtweakin.client.feature.survival.UnfocusedSound.tick(mc);
			for (var source : net.minecraft.sounds.SoundSource.values()) {
				float full = mc.options.getFinalSoundSourceVolume(source), heard = volume(mc, source);
				check(full > 0 && (source == net.minecraft.sounds.SoundSource.MUSIC ? heard <= full * (focused ? 1.0F : 0.5F) + 1.0E-4F : Math.abs(heard - full * (focused ? 1.0F : 0.5F)) < 1.0E-4F),
					"unfocused volume " + source + " focused " + focused + ": " + heard + " of " + full);
			}
		}
		Modules.UNFOCUSED_VOLUME.reset();
		Modules.UNFOCUSED.setEnabled(false);

		// Sound Blocker stops a listed sound from starting and leaves others alone.
		Modules.SOUND_BLOCKER.setEnabled(true);
		Modules.SOUND_BLOCKER_SOUNDS.set("minecraft:block.note_block.bell");
		var bell = net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL, 1.0F, 0.01F);
		check(mc.getSoundManager().play(bell) == net.minecraft.client.sounds.SoundEngine.PlayResult.NOT_STARTED, "blocked sound started");
		Modules.SOUND_BLOCKER_SOUNDS.reset();
		bell = net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL, 1.0F, 0.01F);
		check(mc.getSoundManager().play(bell) != net.minecraft.client.sounds.SoundEngine.PlayResult.NOT_STARTED, "unblocked sound did not start");
		Modules.SOUND_BLOCKER.setEnabled(false);
		master.set(masterBefore);
		set(mc.getWindow(), "focused", focusedBefore);

		// The menu: mouse Back, scroll keys, and a menu key bound to a mouse button.
		var menu = dev.yotgun.imtweakin.client.gui.menu.TweakinScreen.forModule(null, Modules.WAILA);
		menu.init(320, 240);
		check(key(menu, InputConstants.KEY_END) && (double) field(menu, "scrollTarget") > 0, "End key");
		check(key(menu, InputConstants.KEY_HOME) && (double) field(menu, "scrollTarget") == 0, "Home key");
		check(key(menu, InputConstants.KEY_PAGEDOWN) && (double) field(menu, "scrollTarget") > 0, "Page Down key");
		check(menu.mouseClicked(mouse(300, 120, InputConstants.MOUSE_BUTTON_4), false) && !(boolean) field(menu, "closing")
			&& field(menu, "page") instanceof dev.yotgun.imtweakin.client.gui.menu.TweakinScreen.CategoryPage, "mouse Back");
		var menuKey = KeyMapping.get("key.imtweakin.open_menu");
		menuKey.setKey(InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_MIDDLE));
		mc.gui.setScreen(menu);
		check(menu.mouseClicked(mouse(300, 120, InputConstants.MOUSE_BUTTON_MIDDLE), false)
			&& ((boolean) field(menu, "closing") || mc.gui.screen() != menu), "menu key on a mouse button");
		menuKey.setKey(menuKey.getDefaultKey());
		mc.gui.setScreen(null);

		// Seed map: the keypad's plus and minus zoom.
		var map = new dev.yotgun.imtweakin.client.gui.SeedMapScreen(null);
		map.init(640, 360);
		double zoom = (double) field(map, "targetBlocksPerPixel");
		check(key(map, 86) && (double) field(map, "targetBlocksPerPixel") > zoom, "keypad minus");
		check(key(map, InputConstants.KEY_ADD) && Math.abs((double) field(map, "targetBlocksPerPixel") - zoom) < 1.0E-6, "keypad plus");
		map.removed();

		// Hiding the horse card keeps the stats in the inventory screen.
		Modules.HORSE_STATS.setEnabled(true);
		var horse = HudManager.elements().stream().filter(e -> e.module() == Modules.HORSE_STATS).findFirst().orElseThrow();
		horse.setShown(false);
		check(Modules.HORSE_STATS.enabled() && !horse.shown(), "horse card hid the module");
		horse.setShown(true);
		check(horse.shown(), "horse card back");
		Modules.HORSE_STATS.setEnabled(false);

		// Unmuting restores the volume, which is saved with the settings.
		var volume = mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC);
		double original = volume.get();
		volume.set(0.35);
		dev.yotgun.imtweakin.client.feature.survival.MusicTracker.toggleMute(mc);
		check(volume.get() == 0 && Modules.MUSIC_HUD_UNMUTED_VOLUME.get() == 0.35, "mute");
		dev.yotgun.imtweakin.client.feature.survival.MusicTracker.toggleMute(mc);
		check(volume.get() == 0.35, "unmute");
		volume.set(original);

		// Recipe Lookup: what the station itself does to the listed time.
		check(dev.yotgun.imtweakin.client.gui.RecipeViewScreen.cookTicks(200, new ItemStack(Items.BLAST_FURNACE)) == 100
			&& dev.yotgun.imtweakin.client.gui.RecipeViewScreen.cookTicks(200, new ItemStack(Items.SMOKER)) == 100
			&& dev.yotgun.imtweakin.client.gui.RecipeViewScreen.cookTicks(200, new ItemStack(Items.FURNACE)) == 200
			&& dev.yotgun.imtweakin.client.gui.RecipeViewScreen.cookTicks(600, new ItemStack(Items.CAMPFIRE)) == 600, "cooking time");

		screenshotEditor(mc);
	}

	private static void screenshotEditor(Minecraft mc) {
		// The star for unsaved edits follows undo, redo and saving.
		try (var canvas = new dev.yotgun.imtweakin.client.feature.survival.ScreenshotCanvas(new com.mojang.blaze3d.platform.NativeImage(64, 32, true))) {
			canvas.drawLine(1, 1, 9, 9, -1, 2);
			check(canvas.modified(), "edited");
			canvas.clearModified();
			canvas.undo();
			check(canvas.modified(), "undo after saving");
			canvas.redo();
			check(!canvas.modified(), "redo back to what was saved");
			canvas.undo();
			canvas.drawLine(1, 9, 9, 1, -1, 2);
			canvas.undo();
			check(canvas.modified(), "saved version is gone");
		}

		var dir = dev.yotgun.imtweakin.client.feature.survival.ScreenshotManager.directory(mc);
		try (var image = new com.mojang.blaze3d.platform.NativeImage(64, 32, true)) {
			java.nio.file.Files.createDirectories(dir);
			for (String name : new String[] {"smoke_a.png", "smoke_b.png"}) {
				dev.yotgun.imtweakin.client.feature.survival.ScreenshotManager.saveAtomic(image, dir.resolve(name));
			}
		} catch (java.io.IOException e) {
			throw new AssertionError(e);
		}

		// Every tool and the whole palette fit at every width, with and without the list.
		for (int width = 320; width <= 1000; width += 7) {
			for (var tool : dev.yotgun.imtweakin.client.feature.survival.ScreenshotCanvas.Tool.values()) {
				for (boolean list : new boolean[] {false, true}) {
					var screen = new dev.yotgun.imtweakin.client.gui.ScreenshotManagerScreen(null, dir.resolve("smoke_a.png"));
					screen.init(width, 240);
					set(screen, "tool", tool);
					set(screen, "showGallery", list);
					call(screen, "computeLayout");
					call(screen, "rebuildButtons");
					String where = tool + " at " + width + (list ? " with list" : "");
					check(((List<?>) field(screen, "toolButtons")).size() == 7, "tools missing: " + where);
					var widgets = screen.children().stream().filter(w -> w instanceof net.minecraft.client.gui.components.AbstractWidget a && a.isVisible())
						.map(w -> (net.minecraft.client.gui.components.AbstractWidget) w).toList();
					int canvasTop = (int) field(screen, "canvasAreaY");
					for (var a : widgets) {
						check(a.getX() >= 0 && a.getRight() <= width, "off screen: " + where + " " + a.getMessage().getString());
						for (var b : widgets) {
							check(a == b || a.getRight() <= b.getX() || b.getRight() <= a.getX() || a.getBottom() <= b.getY() || b.getBottom() <= a.getY(),
								"overlap: " + where + " " + a.getMessage().getString() + " / " + b.getMessage().getString());
						}
					}
					if (tool.ordinal() > 0 && tool != dev.yotgun.imtweakin.client.feature.survival.ScreenshotCanvas.Tool.PIXELATE) {
						int start = (int) call(screen, "swatchStartX"), end = start + 9 * (int) call(screen, "swatchPitch"), y = (int) field(screen, "optionsY") + 10;
						check(start >= (int) field(screen, "canvasAreaX") && y + 10 <= canvasTop, "palette off: " + where);
						for (var a : widgets) {
							check(a.getY() > y || a.getBottom() <= y || a.getRight() <= start || a.getX() >= end, "palette overlap: " + where + " " + a.getMessage().getString());
						}
						if (width == 320) { // Each click plays a sound, so not at every width.
							screen.mouseClicked(mouse(end - 3, y, InputConstants.MOUSE_BUTTON_LEFT), false);
							check((int) field(screen, "brushColor") == 0xFF14161A, "last color: " + where);
						}
					}
					screen.removed();
				}
			}
		}

		// A crop can keep the last row and column, and unsaved edits aren't dropped by one click.
		var screen = new dev.yotgun.imtweakin.client.gui.ScreenshotManagerScreen(null, dir.resolve("smoke_a.png"));
		screen.init(640, 360);
		int x = (int) field(screen, "imgX"), y = (int) field(screen, "imgY"), w = (int) field(screen, "imgW"), h = (int) field(screen, "imgH");
		screen.mouseClicked(mouse(x + w / 2.0, y + h / 2.0, InputConstants.MOUSE_BUTTON_LEFT), false);
		screen.mouseDragged(mouse(x + w + 4, y + h + 4, InputConstants.MOUSE_BUTTON_LEFT), 1, 1);
		screen.mouseReleased(mouse(x + w + 4, y + h + 4, InputConstants.MOUSE_BUTTON_LEFT));
		check((int) field(screen, "cropX1") == 64 && (int) field(screen, "cropY1") == 32, "crop to the edge");
		call(screen, "applyCrop");
		var canvas = (dev.yotgun.imtweakin.client.feature.survival.ScreenshotCanvas) field(screen, "canvas");
		check(canvas.width() == 32 && canvas.height() == 16 && canvas.modified(), "cropped");
		screen.onClose();
		check(!(boolean) field(screen, "closing") && field(screen, "canvas") == canvas, "closing dropped edits");
		screen.onClose();
		check((boolean) field(screen, "closing") || mc.gui.screen() == null, "second close");
		screen.removed();
	}

	private static void set(Object owner, String name, Object value) {
		try {
			var field = owner.getClass().getDeclaredField(name);
			field.setAccessible(true);
			field.set(owner, value);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** What a full-volume sound of this category is really played at. */
	private static float volume(Minecraft mc, net.minecraft.sounds.SoundSource source) {
		try {
			var engine = field(mc.getSoundManager(), "soundEngine");
			var method = engine.getClass().getDeclaredMethod("calculateVolume", float.class, net.minecraft.sounds.SoundSource.class);
			method.setAccessible(true);
			return (float) method.invoke(engine, 1.0F, source);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static Object call(Object owner, String name) {
		try {
			var method = owner.getClass().getDeclaredMethod(name);
			method.setAccessible(true);
			return method.invoke(owner);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(name, e);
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
