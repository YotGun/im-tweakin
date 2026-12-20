package dev.yotgun.imtweakin;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ArtifactTest {
	private static JsonObject json(ZipFile jar, String file) throws IOException {
		var entry = jar.getEntry(file);
		assertNotNull(entry, file);
		try (var reader = new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		}
	}

	@Test
	void shipsTheDeclaredEnvironmentAndEntrypoints() throws Exception {
		try (var jar = new ZipFile(System.getProperty("imtweakin.jar"))) {
			var mod = json(jar, "fabric.mod.json");
			assertEquals(System.getProperty("imtweakin.version"), mod.get("version").getAsString());
			assertEquals("*", mod.get("environment").getAsString());
			String range = mod.getAsJsonObject("depends").get("minecraft").getAsString();
			assertEquals("~" + System.getProperty("imtweakin.minecraft"), range);
			var predicate = net.fabricmc.loader.api.metadata.version.VersionPredicate.parse(range);
			assertTrue(predicate.test(net.fabricmc.loader.api.Version.parse("26.4")));
			assertTrue(predicate.test(net.fabricmc.loader.api.Version.parse("26.4.1")));
			assertFalse(predicate.test(net.fabricmc.loader.api.Version.parse("26.5")));
			assertFalse(mod.getAsJsonObject("depends").has("modmenu"));
			assertNotNull(jar.getEntry(mod.get("icon").getAsString()));
			mod.getAsJsonObject("entrypoints").entrySet().forEach(group ->
				group.getValue().getAsJsonArray().forEach(name ->
					assertNotNull(jar.getEntry(name.getAsString().replace('.', '/') + ".class"), name.getAsString())));
			assertTrue(jar.stream().noneMatch(entry -> entry.getName().startsWith("audit/")
				|| entry.getName().startsWith("org/junit/") || entry.getName().endsWith("Test.class")));
		}
	}

	@Test
	void packagesEachMixinOnceAndKeepsClientMixinsClientSide() throws IOException {
		try (var jar = new ZipFile(System.getProperty("imtweakin.jar"))) {
			var configs = json(jar, "fabric.mod.json").getAsJsonArray("mixins");
			var classes = new HashSet<String>();
			assertEquals(2, configs.size());
			for (var spec : configs) {
				boolean client = spec.isJsonObject();
				if (client) {
					assertEquals("client", spec.getAsJsonObject().get("environment").getAsString());
				}
				var file = client ? spec.getAsJsonObject().get("config") : spec;
				var config = json(jar, file.getAsString());
				var prefix = config.get("package").getAsString().replace('.', '/') + "/";
				assertEquals(client, prefix.contains("/client/"));
				var mixins = config.getAsJsonArray(client ? "client" : "mixins");
				assertFalse(mixins.isEmpty());
				for (var name : mixins) {
					var path = prefix + name.getAsString().replace('.', '/') + ".class";
					assertTrue(classes.add(path), path);
					assertNotNull(jar.getEntry(path), path);
				}
			}
			var language = json(jar, "assets/imtweakin/lang/en_us.json");
			assertEquals(9, new HashSet<>(CheatModules.IDS).size());
			for (var id : CheatModules.IDS) {
				assertTrue(language.has("imtweakin.module." + id + ".desc"), id);
			}
		}
	}
}
