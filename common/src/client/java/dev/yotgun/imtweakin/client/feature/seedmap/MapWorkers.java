package dev.yotgun.imtweakin.client.feature.seedmap;

import dev.yotgun.imtweakin.ImTweakin;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Background threads that work out biomes and structures for the seed map. The newest request runs first, so
 * whatever was just scrolled into view fills in before the parts that were scrolled past. A few cores are always
 * left free for the game itself.
 */
final class MapWorkers {
	private static final ThreadPoolExecutor EXECUTOR = create();
	private static final AtomicInteger RUNNING = new AtomicInteger();

	private MapWorkers() {
	}

	private static ThreadPoolExecutor create() {
		int threads = Math.clamp(Runtime.getRuntime().availableProcessors() - 2, 1, 4);
		AtomicInteger counter = new AtomicInteger();
		LinkedBlockingDeque<Runnable> newestFirst = new LinkedBlockingDeque<>(512) {
			@Override
			public boolean offer(final Runnable task) {
				return this.offerFirst(task);
			}
		};
		ThreadPoolExecutor executor = new ThreadPoolExecutor(threads, threads, 30L, TimeUnit.SECONDS, newestFirst, runnable -> {
			Thread thread = new Thread(runnable, "I'm Tweakin seed map " + counter.incrementAndGet());
			thread.setDaemon(true);
			thread.setPriority(Thread.MIN_PRIORITY);
			return thread;
		});
		executor.allowCoreThreadTimeOut(true);
		return executor;
	}

	static boolean submit(final Runnable task) {
		if (EXECUTOR.getQueue().remainingCapacity() == 0) {
			return false;
		}
		EXECUTOR.execute(() -> {
			RUNNING.incrementAndGet();
			try {
				task.run();
			} catch (RuntimeException | LinkageError e) {
				ImTweakin.LOGGER.warn("Seed map task failed", e);
			} finally {
				RUNNING.decrementAndGet();
			}
		});
		return true;
	}

	static boolean busy() {
		return RUNNING.get() > 0 || !EXECUTOR.getQueue().isEmpty();
	}

	/** Drops everything that hasn't started yet, e.g. when the map closes or the seed changes. */
	static void cancelQueued() {
		EXECUTOR.getQueue().clear();
	}
}
