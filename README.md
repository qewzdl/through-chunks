# Through Chunks

**One chunk at a time.**

Through Chunks is a cooperative survival challenge for Minecraft Java Edition by qewzdl. Explore a normally generated world from one shared 16 × 16 chunk. When the team needs a new resource, take a chance on a random destination or aim an ender pearl at the terrain you want to reach.

## Requirements

| Component | Target |
| --- | --- |
| Minecraft Java Edition | 26.4.1 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.170.0+26.4.1 |
| Java | 25 |
| Mod | 1.0.0 |

## Installation

1. Back up the world. Install [Fabric Loader](https://fabricmc.net/use/) for Minecraft 26.4.1.
2. Place [Fabric API](https://modrinth.com/mod/fabric-api) and `through-chunks-1.0.0.jar` in the instance's `mods` directory. On a default Windows installation this is `%APPDATA%\.minecraft\mods`.
3. Launch the Fabric profile. Use the same dependencies and mod version for every LAN guest or multiplayer client.

For a dedicated server, download the [Fabric server launcher](https://fabricmc.net/use/server/) for the same Minecraft and Loader versions. Put both mod JARs in the server's `mods/` folder. From the server directory run `java -Xmx4G -jar fabric-server-launch.jar nogui`, substituting the downloaded launcher filename. On first launch, read the Minecraft EULA. Only the server owner should accept it if they agree. Run the same command again to start the server.

## Playing together

- Walk, dig and build throughout the full height of the active chunk. The wall applies to players and occupied vehicles. Normal world generation, mobs, dropped items, fluids and projectiles continue outside.
- Press **R** for a random team move in the current dimension. Rebind **Random Chunk** under **Through Chunks** in Controls. The HUD uses the assigned key. F1 hides the HUD.
- Throw an ender pearl to target a chunk. A local hit moves only its owner. A distant hit moves the team, with vanilla pearl damage for the owner. A failed landing still consumes the pearl.
- Portals use the vanilla exit as a search target. Spectators are exempt. Survival, Adventure and Creative players participate by default. Dead players rejoin the current chunk after respawning.
- Everyone shares one cooldown and one in-flight search. Pearls ignore the random cooldown. A conflicting request or a stale projectile cannot replace a newer team move. A failed random search has a one-second retry delay.
- The server loads one candidate at a time, checks collision shapes, support, hazards, world bounds and group capacity, then moves players on the server thread. Failed moves attempt to roll back positions. No global world border is changed.
- The active dimension, chunk and cooldown deadline are saved in the world's `data/throughchunks/team.dat`. Time spent offline counts toward cooldown.

## Commands

Both `/throughchunks` and `/tc` accept the same arguments.

| Command | Access | Effect |
| --- | --- | --- |
| `/tc`, `/tc info` | Everyone | Dimension, chunk, live team size, cooldown and search status |
| `/tc random` | Participants | Same server request as the key binding |
| `/tc reload` | Admin | Reload server settings and cancel a pending search |
| `/tc set <chunkX> <chunkZ>` | Admin | Find a safe team landing in the specified chunk of the active dimension |

Coordinates are chunk indices. For example, `/tc set -1 0` selects blocks from X −16 through −1 and Z 0 through 15. Admin commands require the Minecraft admin permission level. A spectator cannot initiate travel.

## Configuration

The mod creates missing files on first use. Missing keys inherit defaults. Invalid files are preserved and defaults are used, with a warning in the log. Restart the client after editing visual settings.

Server rules in `config/throughchunks.json`

```json
{
  "minimumTeleportDistanceChunks": 8,
  "maximumTeleportDistanceChunks": 512,
  "teleportCooldownSeconds": 10,
  "maximumSearchAttempts": 32,
  "allowRandomTeleport": true,
  "allowEnderPearlTeleport": true,
  "restrictBlockInteractions": true,
  "restrictEntityInteractions": true,
  "restrictCreativePlayers": true
}
```

Distances are inclusive Euclidean distances in chunks, from 1 to 1,875,000. The minimum cannot exceed the maximum. Cooldown accepts 0–86,400 seconds and attempts accept 1–1,024. Disabling creative restrictions removes creative players from the participating team.

Visual settings in `config/throughchunks-client.json`

```json
{
  "showChunkBorder": true,
  "showHud": true,
  "borderColor": "#55D9FF",
  "borderOpacity": 0.22,
  "animateBorder": true
}
```

Use a six-digit RGB hex color and an opacity between 0 and 1. Client settings have no authority over gameplay.

## Development

Install a JDK 25, Git and the VS Code extensions recommended by this workspace. Open the repository root. The Gradle wrapper uses Gradle 9.9.4, Fabric Loom 1.20.2 and unobfuscated Minecraft names. Gradle daemon criteria select JDK 25. If detection fails, point JAVA_HOME at that JDK.

```powershell
.\gradlew.bat --version
.\gradlew.bat vscode
.\gradlew.bat genSources
.\gradlew.bat clean test build
.\gradlew.bat runClient
.\gradlew.bat runServer
```

On Linux or macOS use `./gradlew` in place of `.\gradlew.bat`. If needed, run `chmod +x gradlew`. In VS Code use **Terminal → Run Task → Through Chunks — runClient**, or generate launch configurations with the vscode task and select **Minecraft Client** in Run and Debug. Development runs use `run/`. Generated launch files contain machine-specific paths and are ignored.

The installable artifact is `build/libs/through-chunks-1.0.0.jar`. The sources JAR is for code inspection. Pushes and pull requests run the JVM suite and build on Java 25. The optional graphics test runs with `.\gradlew.bat -PclientTests runClientGameTest`. See [gameplay verification](docs/TESTING.md) for test scope and manual scenarios.

## Limitations

- Use vanilla dimensions and matching clients. Other mods can add custom interaction or movement paths outside the vanilla hooks.
- A completely destroyed active chunk can have no valid place for a returning player. Restore safe ground or use the server console to select a safe chunk. The mod never fabricates a rescue platform.
- Random travel generates new terrain. Larger distances and more attempts can increase save size and server load.
- Group rollback is best effort if another mod interferes or a connection fails during a transfer. Multi-client play, vehicle edge cases and the full dragon fight require manual release checks.
