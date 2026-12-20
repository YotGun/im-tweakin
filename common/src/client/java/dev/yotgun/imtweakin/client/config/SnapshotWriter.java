package dev.yotgun.imtweakin.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.yotgun.imtweakin.AtomicFiles;
import dev.yotgun.imtweakin.ImTweakin;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** One in-flight write and one replaceable snapshot per file. Never hand live settings to the worker. */
final class SnapshotWriter {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private final java.util.concurrent.ExecutorService io = Executors.newSingleThreadExecutor(r -> {
		Thread thread = new Thread(r, "imtweakin-save");
		thread.setDaemon(true);
		return thread;
	});
	private final Path file;
	private JsonObject latest;
	private boolean running;
	private volatile boolean failed;

	SnapshotWriter(Path file) {
		this.file = file;
	}

	synchronized void submit(JsonObject snapshot) {
		latest = snapshot;
		start();
	}

	private synchronized void start() {
		if (!running && latest != null && !io.isShutdown()) {
			running = true;
			io.execute(this::drain);
		}
	}

	private void drain() {
		while (true) {
			JsonObject snapshot;
			synchronized (this) {
				snapshot = latest;
				if (snapshot == null) {
					running = false;
					return;
				}
			}
			try {
				AtomicFiles.write(file, GSON.toJson(snapshot));
			} catch (IOException | RuntimeException e) {
				synchronized (this) {
					running = false;
					failed = true;
				}
				ImTweakin.LOGGER.error("Could not save {}. Retaining latest changes for retry.", file, e);
				return;
			}
			synchronized (this) {
				failed = false;
				if (snapshot == latest) {
					latest = null;
				}
			}
		}
	}

	boolean failed() {
		return failed;
	}

	void retry() {
		if (failed) {
			start();
		}
	}

	void shutdown() {
		start();
		io.shutdown();
		try {
			if (!io.awaitTermination(5, TimeUnit.SECONDS) || failed) {
				ImTweakin.LOGGER.error("Unsaved changes remain in {}", file);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			ImTweakin.LOGGER.error("Interrupted while saving {}", file);
		}
	}
}
