package dev.yotgun.imtweakin.client.feature.misc;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.jspecify.annotations.Nullable;

/**
 * Name Protect: swaps your own name, and optionally every other player's name, for something else wherever the game
 * draws text. Uses a compiled single-pass regex + bypass scope for editable text boxes (chat/sign/anvil) so cursor
 * indices never corrupt, and remembers recently disconnected players so chat history stays masked.
 */
public final class NameProtect {
	private static final int MAX_REMEMBERED_PLAYERS = 256;

	private static volatile @Nullable Pattern pattern;
	private static volatile Map<String, String> replacements = Map.of();
	private static volatile int minNameLength = Integer.MAX_VALUE;
	/** Each other player keeps the same number for the whole session, so "Player 3" stays the same person. */
	private static final Map<UUID, Integer> ALIASES = new HashMap<>();
	/** Recently seen players (kept even after they disconnect so old chat messages stay masked). */
	private static final LinkedHashMap<String, UUID> SEEN_NAMES = new LinkedHashMap<>(64, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(final Map.Entry<String, UUID> eldest) {
			return size() > MAX_REMEMBERED_PLAYERS;
		}
	};
	/** Depth counter for editable text fields where mutating string lengths would break cursor/selection math. */
	private static int bypassDepth;

	private NameProtect() {
	}

	public static void enterBypass() {
		bypassDepth++;
	}

	public static void exitBypass() {
		if (bypassDepth > 0) {
			bypassDepth--;
		}
	}

	private static int nextAlias;
	private static boolean dirty = true;
	private static boolean lastOwnEnabled;
	private static @Nullable String lastOwn;
	private static @Nullable String lastOwnName;
	private static boolean lastOthersEnabled;
	private static @Nullable String lastOthersName;

	public static void clear() {
		SEEN_NAMES.clear();
		ALIASES.clear();
		nextAlias = 0;
		pattern = null;
		replacements = Map.of();
		minNameLength = Integer.MAX_VALUE;
		dirty = true;
	}

	public static void tick(final Minecraft minecraft) {
		if (!Modules.NAME_PROTECT.enabled()) {
			if (pattern != null || !replacements.isEmpty()) {
				pattern = null;
				replacements = Map.of();
				minNameLength = Integer.MAX_VALUE;
				dirty = true;
			}
			return;
		}

		boolean ownEnabled = Modules.NAME_PROTECT_OWN.get();
		String own = minecraft.getUser().getName();
		String ownName = Modules.NAME_PROTECT_OWN_NAME.get();
		boolean othersEnabled = Modules.NAME_PROTECT_OTHERS.get();
		String othersName = Modules.NAME_PROTECT_OTHERS_NAME.get();

		if (ownEnabled != lastOwnEnabled || othersEnabled != lastOthersEnabled
			|| !Objects.equals(own, lastOwn) || !Objects.equals(ownName, lastOwnName)
			|| !Objects.equals(othersName, lastOthersName)) {
			dirty = true;
			lastOwnEnabled = ownEnabled;
			lastOwn = own;
			lastOwnName = ownName;
			lastOthersEnabled = othersEnabled;
			lastOthersName = othersName;
		}

		ClientPacketListener connection = minecraft.getConnection();
		if (othersEnabled && connection != null) {
			for (PlayerInfo info : connection.getOnlinePlayers()) {
				String name = info.getProfile().name();
				if (name.length() >= 3 && !name.equals(own)) {
					UUID id = info.getProfile().id();
					if (!id.equals(SEEN_NAMES.get(name))) {
						SEEN_NAMES.put(name, id);
						dirty = true;
					}
				}
			}
		}

		if (!dirty) {
			return;
		}
		dirty = false;

		Map<String, String> map = new HashMap<>();
		if (ownEnabled && !own.isEmpty()) {
			map.put(own, ownName);
		}

		if (othersEnabled) {
			if (ALIASES.size() > MAX_REMEMBERED_PLAYERS) {
				ALIASES.keySet().retainAll(new java.util.HashSet<>(SEEN_NAMES.values()));
			}
			for (Map.Entry<String, UUID> entry : SEEN_NAMES.entrySet()) {
				String name = entry.getKey();
				if (name.equals(own)) {
					continue;
				}
				int number = ALIASES.computeIfAbsent(entry.getValue(), id -> ++nextAlias);
				map.put(name, othersName + number);
			}
		}

		if (!map.equals(replacements)) {
			if (map.isEmpty()) {
				pattern = null;
				replacements = Map.of();
				minNameLength = Integer.MAX_VALUE;
			} else {
				List<String> keys = new ArrayList<>(map.keySet());
				// Longest first so "Steve2" matches before "Steve".
				keys.sort(Comparator.comparingInt(String::length).reversed());
				StringBuilder sb = new StringBuilder();
				int min = Integer.MAX_VALUE;
				for (int i = 0; i < keys.size(); i++) {
					String key = keys.get(i);
					min = Math.min(min, key.length());
					if (i > 0) {
						sb.append('|');
					}
					sb.append(Pattern.quote(key));
				}
				pattern = Pattern.compile("(?<![A-Za-z0-9_])(?:" + sb + ")(?![A-Za-z0-9_])");
				replacements = map;
				minNameLength = min;
			}
		}
	}

	public static String apply(final String text) {
		if (bypassDepth > 0) {
			return text;
		}

		Pattern current = pattern;
		if (current == null || text.length() < minNameLength || !Minecraft.getInstance().isSameThread()) {
			return text;
		}

		Matcher matcher = current.matcher(text);
		if (!matcher.find()) {
			return text;
		}

		Map<String, String> map = replacements;
		StringBuilder sb = new StringBuilder(text.length());
		do {
			String repl = map.get(matcher.group());
			matcher.appendReplacement(sb, Matcher.quoteReplacement(repl != null ? repl : matcher.group()));
		} while (matcher.find());
		matcher.appendTail(sb);
		return sb.toString();
	}
}
