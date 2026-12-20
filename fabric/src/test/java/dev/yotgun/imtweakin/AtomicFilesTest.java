package dev.yotgun.imtweakin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AtomicFilesTest {
	@Test
	void replacesAndCleansUpAfterFailure(@TempDir Path directory) throws IOException {
		Path file = directory.resolve("policy.json");
		AtomicFiles.write(file, "first");
		AtomicFiles.write(file, "second");
		assertEquals("second", Files.readString(file));
		Path blocked = Files.createDirectory(directory.resolve("blocked.json"));
		Files.writeString(blocked.resolve("preserve"), "data");
		assertThrows(IOException.class, () -> AtomicFiles.write(blocked, "must fail"));
		assertEquals("data", Files.readString(blocked.resolve("preserve")));
		try (var entries = Files.list(directory)) {
			assertEquals(2, entries.count());
		}
	}
}
