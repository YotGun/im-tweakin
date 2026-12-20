package dev.yotgun.imtweakin.platform;

import java.util.ServiceLoader;

/** Finds the one loader-specific implementation of a platform interface (listed in META-INF/services by each loader). */
public final class Services {
	private Services() {
	}

	public static <T> T load(final Class<T> type) {
		return ServiceLoader.load(type, Services.class.getClassLoader()).findFirst()
			.orElseThrow(() -> new IllegalStateException("No " + type.getName() + " for this mod loader"));
	}
}
