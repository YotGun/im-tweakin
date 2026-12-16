# I'm Tweakin

A Minecraft mod with useful quality-of-life tweaks for players.

- **Minecraft:** 26.4
- **Loader:** Fabric (`fabric-loader` 0.20.1+)
- **Dependencies:** [Fabric API](https://modrinth.com/mod/fabric-api)
- **Java:** 25

## Development

Requires JDK 25.

```sh
./gradlew build          # builds the mod jar into build/libs/
./gradlew runClient      # launches a dev Minecraft client with the mod
./gradlew runServer      # launches a dev dedicated server
./gradlew genSources     # decompiles Minecraft sources for browsing in your IDE
```

Open the folder in IntelliJ IDEA (recommended, with the Minecraft Development plugin) or VS Code and import it as a Gradle project.

### Layout

- `src/main/` — common code (runs on client and server), mixins in `dev.yotgun.imtweakin.mixin`
- `src/client/` — client-only code, mixins in `dev.yotgun.imtweakin.client.mixin`

Use Fabric API events and helpers where they exist; fall back to Mixins for anything Fabric API doesn't cover.

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
