package dev.yotgun.imtweakin.client.feature.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.Modules;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.regex.Pattern;
import dev.yotgun.imtweakin.platform.Platform;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * Hands Connected Textures over to the Continuity mod when it is installed. Continuity reads OptiFine-style CTM
 * resource packs, so it covers far more than the built-in glass; the module's switch then drives Continuity's own
 * "connected textures" option (which only rebuilds chunks, no resource reload) and the built-in glass steps aside.
 *
 * <p>Without Continuity the menu offers to install it: the newest Fabric build for this game version is fetched from
 * Modrinth, checked against its SHA-512 and put in the mods folder; it loads after a restart.
 */
public final class Continuity {
	public static final String MOD_ID = "continuity";
	public static final URI PAGE = URI.create("https://modrinth.com/mod/continuity");

	private static final String API = "https://api.modrinth.com/v2/project/continuity/version";
	/** Download links must point at Modrinth's file host. */
	private static final String CDN = "cdn.modrinth.com";
	private static final Pattern FILE_NAME = Pattern.compile("[A-Za-z0-9._+-]{1,128}\\.jar");
	private static final long MAX_SIZE = 32L * 1024 * 1024;

	private static final boolean LOADED = Platform.INSTANCE.isModLoaded(MOD_ID);
	private static @Nullable Option option;
	private static boolean optionFailed;
	/** The value both sides agreed on last; a change on either side is copied to the other. */
	private static @Nullable Boolean synced;

	public enum State {
		/** Nothing tried yet. */
		IDLE,
		REVIEW,
		WORKING,
		/** Downloaded; loads after a restart. */
		INSTALLED,
		/** Modrinth has no Fabric build for this game version yet. */
		UNAVAILABLE,
		FAILED
	}

	private static volatile JsonObject candidate;
	private static volatile State state = State.IDLE;
	private static volatile String detail = "";
	/** Bumped on every state change, so open menus know to redraw. */
	private static volatile int changes;

	private Continuity() {
	}

	/**
	 * Whether the menu offers to install Continuity. It is a Fabric mod with no NeoForge build, so on NeoForge the
	 * built-in connected glass is all there is (if Continuity does get loaded somehow, it is still controlled).
	 */
	public static boolean offered() {
		return "Fabric".equals(Platform.INSTANCE.loaderName());
	}

	/** Whether Continuity is running, so the module controls it instead of the built-in glass. */
	public static boolean loaded() {
		return LOADED;
	}

	public static State state() {
		return state;
	}

	/** The installed file name, or the error message, for the last install attempt. */
	public static String detail() {
		return detail;
	}

	public static int changes() {
		return changes;
	}

	/** The game version Modrinth builds are filed under, e.g. {@code 26.4}. */
	public static String gameVersion() {
		return Platform.INSTANCE.modVersion("minecraft").orElse("");
	}

	// ---------------------------------------------------------------------------------------------------------
	// Controlling Continuity
	// ---------------------------------------------------------------------------------------------------------

	/** Continuity's {@code connected_textures} option, reached by reflection so Continuity stays optional. */
	private record Option(Object config, Object option, Method get, Method set, Method save) {
		boolean value() throws ReflectiveOperationException {
			return (Boolean) this.get.invoke(this.option);
		}

		void value(final boolean value) throws ReflectiveOperationException {
			this.set.invoke(this.option, value);
			this.save.invoke(this.config);
		}
	}

	private static @Nullable Option option() {
		if (option != null || optionFailed || !LOADED) {
			return option;
		}

		try {
			Class<?> configClass = Class.forName("me.pepperbell.continuity.client.config.ContinuityConfig");
			Object config = configClass.getField("INSTANCE").get(null);
			Object value = configClass.getField("connectedTextures").get(config);
			Method get = method(value.getClass(), "get");
			Method set = method(value.getClass(), "set", Object.class);
			Method save = method(configClass, "save");
			option = new Option(config, value, get, set, save);
		} catch (ReflectiveOperationException | RuntimeException e) {
			optionFailed = true;
			ImTweakin.LOGGER.warn("Could not reach Continuity's settings; its connected textures can't be switched from here", e);
		}

		return option;
	}

	private static Method method(final Class<?> type, final String name, final Class<?>... parameters) throws NoSuchMethodException {
		for (Class<?> c = type; c != null; c = c.getSuperclass()) {
			try {
				Method method = c.getDeclaredMethod(name, parameters);
				method.setAccessible(true);
				return method;
			} catch (NoSuchMethodException ignored) {
				// keep looking in the superclass
			}
		}

		throw new NoSuchMethodException(type.getName() + "." + name);
	}

	/** Whether the module's switch can reach Continuity (false if Continuity changed in a way we don't know). */
	public static boolean controllable() {
		return option() != null;
	}

	/**
	 * Keeps the module's switch and Continuity's option the same. Continuity wins at start-up, after that, whichever
	 * side changed is copied to the other, and chunks are rebuilt so the change shows.
	 */
	static void tick(final Minecraft minecraft) {
		Option option = option();
		if (option == null) {
			return;
		}

		try {
			boolean ours = Modules.CONNECTED_TEXTURES.enabled();
			boolean theirs = option.value();
			if (synced == null) {
				// Continuity owns its preference until an explicit change in our UI.
				synced = theirs;
				Modules.CONNECTED_TEXTURES.setEnabled(theirs);
				changes++;
			} else if (ours != synced) {
				synced = ours;
				if (theirs != ours) {
					option.value(ours);
					if (minecraft.level != null) {
						minecraft.levelExtractor.allChanged();
					}
				}
			} else if (theirs != synced) {
				// Changed in Continuity's own settings screen, which has already rebuilt the chunks.
				synced = theirs;
				Modules.CONNECTED_TEXTURES.setEnabled(theirs);
				ConfigManager.save();
			}
		} catch (ReflectiveOperationException | RuntimeException e) {
			optionFailed = true;
			Continuity.option = null;
			ImTweakin.LOGGER.warn("Could not switch Continuity's connected textures", e);
		}
	}

	// ---------------------------------------------------------------------------------------------------------
	// Installing
	// ---------------------------------------------------------------------------------------------------------

	/** Starts downloading Continuity in the background; {@link #state()} tells how it went. */
	public static void install(State displayed) {
		if (LOADED || state != displayed || state == State.WORKING || state == State.INSTALLED) {
			return;
		}

		set(State.WORKING, "");
		JsonObject approved = candidate;
		candidate = null;
		Thread thread = new Thread(() -> download(approved), "imtweakin-continuity-install");
		thread.setDaemon(true);
		thread.start();
	}

	public static void cancelReview() {
		if (state == State.REVIEW) {
			candidate = null;
			set(State.IDLE, "");
		}
	}

	private static void download(JsonObject approved) {
		Path part = null;
		try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
				.followRedirects(HttpClient.Redirect.NEVER).build()) {
			String game = gameVersion();
			JsonObject file = approved;
			if (file == null) {
				String query = "?loaders=" + encode("[\"fabric\"]") + "&game_versions=" + encode("[\"" + game + "\"]");
				var response = client.send(request(URI.create(API + query)), HttpResponse.BodyHandlers.ofInputStream());
				try (InputStream stream = bounded(response.body())) {
					if (response.statusCode() != 200) {
						throw new IOException("Modrinth answered " + response.statusCode());
					}
					byte[] body = stream.readNBytes(2_000_001);
					if (body.length > 2_000_000) {
						throw new IOException("Modrinth response too large");
					}
					file = pickFile(JsonParser.parseString(new String(body, StandardCharsets.UTF_8)).getAsJsonArray());
				}
				if (file == null) {
					set(State.UNAVAILABLE, game);
					return;
				}
			}
			String name = file.get("filename").getAsString();
			URI url = URI.create(file.get("url").getAsString());
			String sha512 = file.getAsJsonObject("hashes").get("sha512").getAsString();
			long size = file.get("size").getAsLong();
			if (!FILE_NAME.matcher(name).matches() || !"https".equals(url.getScheme()) || !CDN.equals(url.getHost()) || size <= 0 || size > MAX_SIZE) {
				throw new IOException("Modrinth sent an unexpected file: " + name);
			}

			if (!sha512.matches("[0-9a-fA-F]{128}") || url.getUserInfo() != null || url.getPort() != -1) {
				throw new IOException("Invalid artifact metadata");
			}
			if (approved == null) {
				candidate = file;
				set(State.REVIEW, file.get("review").getAsString() + " | Fabric " + game + " | mods/" + name);
				return;
			}
			Path mods = Platform.INSTANCE.gameDir().resolve("mods");
			Files.createDirectories(mods);
			Path target = mods.resolve(name);
			MessageDigest digest = MessageDigest.getInstance("SHA-512");
			if (Files.exists(target, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
				if (!Files.isRegularFile(target, java.nio.file.LinkOption.NOFOLLOW_LINKS) || Files.size(target) != size) {
					throw new IOException("Different file already present");
				}
				try (InputStream in = new DigestInputStream(Files.newInputStream(target), digest)) {
					in.transferTo(java.io.OutputStream.nullOutputStream());
				}
				if (!HexFormat.of().formatHex(digest.digest()).equalsIgnoreCase(sha512)) {
					throw new IOException("Different file already present");
				}
				set(State.INSTALLED, name);
				return;
			}
			part = Files.createTempFile(mods, "imt-continuity-", ".download");
			var download = client.send(request(url), HttpResponse.BodyHandlers.ofInputStream());
			try (InputStream in = new DigestInputStream(bounded(download.body()), digest);
					var out = Files.newOutputStream(part)) {
				if (download.statusCode() != 200) {
					throw new IOException("Download answered " + download.statusCode());
				}
				byte[] buffer = new byte[16384];
				long remaining = size;
				while (remaining > 0) {
					int n = in.read(buffer, 0, (int) Math.min(buffer.length, remaining));
					if (n < 0) {
						throw new IOException("Incomplete download");
					}
					out.write(buffer, 0, n);
					remaining -= n;
				}
				if (in.read() != -1 || !HexFormat.of().formatHex(digest.digest()).equalsIgnoreCase(sha512)) {
					throw new IOException("Download verification failed");
				}
			}
			// ATOMIC_MOVE can replace an existing target on some providers. A same-directory
			// move without REPLACE_EXISTING preserves a file created during the download.
			Files.move(part, target);
			part = null;
			ImTweakin.LOGGER.info("Installed Continuity to {}; it loads after a restart", target);
			set(State.INSTALLED, name);
		} catch (IOException | NoSuchAlgorithmException | RuntimeException e) {
			ImTweakin.LOGGER.warn("Could not install Continuity", e);
			set(State.FAILED, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			set(State.FAILED, "Interrupted");
		} finally {
			if (part != null) {
				try {
					Files.deleteIfExists(part);
				} catch (IOException ignored) {
					// a leftover .download file is harmless
				}
			}
		}
	}

	/** The primary file of the newest stable release. */
	private static @Nullable JsonObject pickFile(final JsonArray versions) {
		JsonObject best = null;
		for (JsonElement element : versions) {
			JsonObject version = element.getAsJsonObject();
			if ("release".equals(version.get("version_type").getAsString())) {
				best = version;
				break;
			}
		}

		if (best == null) {
			return null;
		}

		var required = new java.util.ArrayList<String>();
		if (best.get("dependencies") instanceof JsonArray dependencies) {
			for (JsonElement dependency : dependencies) {
				if (!(dependency instanceof JsonObject entry)) {
					continue;
				}
				if (entry.get("dependency_type") instanceof com.google.gson.JsonPrimitive type && type.isString()
					&& "required".equals(type.getAsString())) {
					if (entry.get("project_id") instanceof com.google.gson.JsonPrimitive id && id.isString()) {
						required.add(id.getAsString());
					} else if (entry.get("file_name") instanceof com.google.gson.JsonPrimitive name && name.isString()) {
						required.add(name.getAsString());
					} else if (entry.get("version_id") instanceof com.google.gson.JsonPrimitive vid && vid.isString()) {
						required.add(vid.getAsString());
					}
				}
			}
		}
		JsonArray files = best.getAsJsonArray("files");
		for (JsonElement element : files) {
			JsonObject file = element.getAsJsonObject();
			if (file.get("primary").getAsBoolean()) {
				String versionNum = best.get("version_number").getAsString();
				String review = required.isEmpty() ? versionNum : versionNum + " | " + String.join(", ", required);
				file.addProperty("review", review);
				return file;
			}
		}
		return null;
	}

	/** ofInputStream completes when headers arrive. Also bound a stalled body after that point. */
	private static InputStream bounded(InputStream body) {
		Thread timer = Thread.startVirtualThread(() -> {
			try {
				Thread.sleep(Duration.ofSeconds(60));
				body.close();
			} catch (InterruptedException done) {
				Thread.currentThread().interrupt();
			} catch (IOException ex) {
				ImTweakin.LOGGER.warn("Could not close stalled download", ex);
			}
		});
		return new java.io.FilterInputStream(body) {
			@Override
			public void close() throws IOException {
				timer.interrupt();
				super.close();
			}
		};
	}

	private static HttpRequest request(final URI uri) {
		String version = Platform.INSTANCE.modVersion(ImTweakin.MOD_ID).orElse("dev");
		return HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30)).header("User-Agent", "imtweakin/" + version).GET().build();
	}

	private static String encode(final String value) {
		return URLEncoder.encode(value, StandardCharsets.UTF_8);
	}

	private static void set(final State newState, final String newDetail) {
		detail = newDetail;
		state = newState;
		changes++;
	}
}
