package dev.yotgun.imtweakin.neoforge.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yotgun.imtweakin.client.platform.ClientPlatform;
import dev.yotgun.imtweakin.neoforge.mixin.ScreenAccessor;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.jspecify.annotations.Nullable;

/**
 * The client hooks on NeoForge's events. Global hooks become one listener each on NeoForge's game bus, the same
 * shape as Fabric's event arrays. Per-screen hooks live on the screen (see {@link ScreenHooks}), found with one field
 * read per event, and are cleared each time the screen is set up, matching Fabric API.
 */
public final class NeoForgeClientPlatform implements ClientPlatform {
	private static final IEventBus BUS = NeoForge.EVENT_BUS;

	/** Keys and their category, handed to NeoForge in {@code RegisterKeyMappingsEvent}. */
	static final List<KeyMapping> KEYS = new ArrayList<>();
	static final List<KeyMapping.Category> CATEGORIES = new ArrayList<>();

	public NeoForgeClientPlatform() {
		BUS.addListener(EventPriority.HIGHEST, ScreenEvent.Init.Pre.class, event -> ScreenHooks.reset(event.getScreen()));
		BUS.addListener(ScreenEvent.KeyPressed.Pre.class, event -> {
			ScreenHooks hooks = ScreenHooks.get(event.getScreen());
			if (hooks != null) {
				for (BiPredicate<Screen, KeyEvent> listener : hooks.keyPress) {
					if (!listener.test(event.getScreen(), event.getKeyEvent())) {
						event.setCanceled(true);
						return;
					}
				}
			}
		});
		BUS.addListener(ScreenEvent.MouseScrolled.Pre.class, event -> {
			ScreenHooks hooks = ScreenHooks.get(event.getScreen());
			if (hooks != null) {
				for (ScrollListener listener : hooks.scroll) {
					if (!listener.allow(event.getScreen(), event.getMouseX(), event.getMouseY(), event.getScrollDeltaX(), event.getScrollDeltaY())) {
						event.setCanceled(true);
						return;
					}
				}
			}
		});
		BUS.addListener(ScreenEvent.Render.Pre.class, event -> {
			ScreenHooks hooks = ScreenHooks.get(event.getScreen());
			if (hooks != null) {
				for (BiConsumer<Screen, GuiGraphicsExtractor> listener : hooks.beforeExtract) {
					listener.accept(event.getScreen(), event.getGuiGraphics());
				}
			}
		});
		BUS.addListener(ScreenEvent.Render.Post.class, event -> {
			ScreenHooks hooks = ScreenHooks.get(event.getScreen());
			if (hooks != null) {
				for (BiConsumer<Screen, GuiGraphicsExtractor> listener : hooks.afterExtract) {
					listener.accept(event.getScreen(), event.getGuiGraphics());
				}
			}
		});
		BUS.addListener(ScreenEvent.Closing.class, event -> {
			ScreenHooks hooks = ScreenHooks.get(event.getScreen());
			if (hooks != null) {
				for (Consumer<Screen> listener : hooks.remove) {
					listener.accept(event.getScreen());
				}
			}
		});
	}

	/** Called by {@code GuiMixin} right after the open screen ticks. */
	public static void afterTick(final Screen screen) {
		ScreenHooks hooks = ScreenHooks.get(screen);
		if (hooks != null) {
			for (Consumer<Screen> listener : hooks.afterTick) {
				listener.accept(screen);
			}
		}
	}

	@Override
	public KeyMapping.Category keyCategory(final Identifier id) {
		KeyMapping.Category category = new KeyMapping.Category(id);
		CATEGORIES.add(category);
		return category;
	}

	@Override
	public KeyMapping registerKey(final KeyMapping key) {
		KEYS.add(key);
		return key;
	}

	@Override
	public InputConstants.Key boundKey(final KeyMapping key) {
		return key.getKey();
	}

	@Override
	public boolean canSend(final CustomPacketPayload.Type<?> type) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		return connection != null && connection.hasChannel(type);
	}

	@Override
	public void send(final CustomPacketPayload payload) {
		ClientPacketDistributor.sendToServer(payload);
	}

	@Override
	public void onTickEnd(final Consumer<Minecraft> listener) {
		BUS.addListener(ClientTickEvent.Post.class, event -> listener.accept(Minecraft.getInstance()));
	}

	@Override
	public void onStopping(final Consumer<Minecraft> listener) {
		BUS.addListener(GameShuttingDownEvent.class, event -> listener.accept(Minecraft.getInstance()));
	}

	/** Runs before {@link #onJoin} listeners, when the world's first packet arrives (no mod packet comes earlier). */
	@Override
	public void onConnectionInit(final BiConsumer<ClientPacketListener, Minecraft> listener) {
		BUS.addListener(EventPriority.HIGHEST, ClientPlayerNetworkEvent.LoggingIn.class,
			event -> listener.accept(event.getPlayer().connection, Minecraft.getInstance()));
	}

	@Override
	public void onJoin(final BiConsumer<ClientPacketListener, Minecraft> listener) {
		BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, event -> listener.accept(event.getPlayer().connection, Minecraft.getInstance()));
	}

	@Override
	public void onDisconnect(final BiConsumer<ClientPacketListener, Minecraft> listener) {
		BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> {
			LocalPlayer player = event.getPlayer();
			Minecraft minecraft = Minecraft.getInstance();
			listener.accept(player != null ? player.connection : minecraft.getConnection(), minecraft);
		});
	}

	@Override
	public void onChunkLoad(final BiConsumer<ClientLevel, LevelChunk> listener) {
		BUS.addListener(ChunkEvent.Load.class, event -> {
			if (event.getLevel() instanceof ClientLevel level) {
				listener.accept(level, event.getChunk());
			}
		});
	}

	@Override
	public void onChunkUnload(final BiConsumer<ClientLevel, LevelChunk> listener) {
		BUS.addListener(ChunkEvent.Unload.class, event -> {
			if (event.getLevel() instanceof ClientLevel level) {
				listener.accept(level, event.getChunk());
			}
		});
	}

	@Override
	public void onTooltip(final TooltipListener listener) {
		BUS.addListener(ItemTooltipEvent.class, event -> listener.append(event.getItemStack(), event.getContext(), event.getFlags(), event.getToolTip()));
	}

	@Override
	public void onScreenInit(final ScreenInitListener listener) {
		BUS.addListener(ScreenEvent.Init.Post.class, event -> {
			Screen screen = event.getScreen();
			listener.afterInit(Minecraft.getInstance(), screen, screen.width, screen.height);
		});
	}

	@Override
	public List<AbstractWidget> widgets(final Screen screen) {
		return new Widgets(screen);
	}

	@Override
	public void allowKeyPress(final Screen screen, final BiPredicate<Screen, KeyEvent> listener) {
		ScreenHooks.getOrCreate(screen).keyPress.add(listener);
	}

	@Override
	public void allowMouseScroll(final Screen screen, final ScrollListener listener) {
		ScreenHooks.getOrCreate(screen).scroll.add(listener);
	}

	@Override
	public void beforeExtract(final Screen screen, final BiConsumer<Screen, GuiGraphicsExtractor> listener) {
		ScreenHooks.getOrCreate(screen).beforeExtract.add(listener);
	}

	@Override
	public void afterExtract(final Screen screen, final BiConsumer<Screen, GuiGraphicsExtractor> listener) {
		ScreenHooks.getOrCreate(screen).afterExtract.add(listener);
	}

	@Override
	public void onRemove(final Screen screen, final Consumer<Screen> listener) {
		ScreenHooks.getOrCreate(screen).remove.add(listener);
	}

	@Override
	public void afterTick(final Screen screen, final Consumer<Screen> listener) {
		ScreenHooks.getOrCreate(screen).afterTick.add(listener);
	}

	/**
	 * The screen's widgets, in drawing order, as Fabric's {@code Screens.getWidgets} lists them. Adding one adds it to
	 * the screen (drawn, clickable and narrated).
	 */
	private static final class Widgets extends AbstractList<AbstractWidget> {
		private final Screen screen;
		private final List<AbstractWidget> widgets = new ArrayList<>();

		Widgets(final Screen screen) {
			this.screen = screen;
			for (Renderable renderable : screen.renderables) {
				if (renderable instanceof AbstractWidget widget) {
					this.widgets.add(widget);
				}
			}
		}

		@Override
		public AbstractWidget get(final int index) {
			return this.widgets.get(index);
		}

		@Override
		public int size() {
			return this.widgets.size();
		}

		@Override
		public boolean add(final AbstractWidget widget) {
			((ScreenAccessor) this.screen).imtweakin$addRenderableWidget(widget);
			this.widgets.add(widget);
			return true;
		}

		@Override
		public @Nullable AbstractWidget set(final int index, final AbstractWidget widget) {
			throw new UnsupportedOperationException();
		}
	}
}
