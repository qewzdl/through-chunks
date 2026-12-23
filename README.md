# Through Chunks

**1.1.0 · Together We Travel**

Through Chunks is a cooperative survival challenge for Minecraft Java Edition by qewzdl. Explore a normally generated world from one shared 16 × 16 chunk. When the team needs a new resource, take a chance on a random destination or aim an ender pearl at the terrain you want to reach.

## Requirements

| Component | Target |
| --- | --- |
| Minecraft Java Edition | 26.4.1 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.170.0+26.4.1 |
| Java | 25 |
| Mod | 1.1.0 |

## Installation

1. Back up the world. Install [Fabric Loader](https://fabricmc.net/use/) for Minecraft 26.4.1.
2. Place [Fabric API](https://modrinth.com/mod/fabric-api) and `through-chunks-1.1.0.jar` in the instance's `mods` directory. On a default Windows installation this is `%APPDATA%\.minecraft\mods`.
3. Launch the Fabric profile. Use the same dependencies and mod version for every LAN guest or multiplayer client.

For a dedicated server, download the [Fabric server launcher](https://fabricmc.net/use/server/) for the same Minecraft and Loader versions. Put both mod JARs in the server's `mods/` folder. From the server directory run `java -Xmx4G -jar fabric-server-launch.jar nogui`, substituting the downloaded launcher filename. On first launch, read the Minecraft EULA. Only the server owner should accept it if they agree. Run the same command again to start the server.

## Playing together

- Walk, dig and build throughout the full height of the active chunk. The wall applies to players and occupied vehicles. Normal world generation, mobs, dropped items, fluids and projectiles continue outside.
- Press **R**, use `/tc random` or `/tc vote`. One eligible player starts a search immediately. Otherwise the first request opens a 30-second ballot and counts as one vote. A strict majority is required, e.g. 2 of 2, 2 of 3 or 3 of 4. Press again to withdraw. Inputs within 350 ms are ignored. Leaving, dying or spectating removes a vote. A lower threshold alone never triggers travel. The last withdrawal, timeout or admin cancellation ends the ballot without cooldown.
- Throw an ender pearl to move locally or take the team to another chunk. Only the owner takes vanilla pearl damage. Failed landings still consume the pearl. Pearls and portals skip voting and random cooldown.
- Portals use the vanilla exit to select a single 16×16 chunk. The wall stays on the chunk boundary even when a portal crosses it.
- Spectators are exempt. Survival, Adventure and Creative players participate by default. Dead players rejoin after respawning. A single server-side operation protects the team from conflicting requests and stale pearls.
- The world timer counts active real time, excluding actual singleplayer pause, empty teams and time offline. Days and `/time set` do not affect it. Every successful territory change adds one total teleport for the whole team. Random moves also add one random teleport. Spawning, recovery, local pearls and failed moves add nothing.
- World data in `data/throughchunks/team.dat` includes the active chunk, dimension, active time, both counters and the random cooldown deadline. Offline time still counts toward cooldown. Version 1.0.0 worlds keep their chunk and deadline. New counters and time start at zero. Back up before upgrading and update both ends together. The 1.1.0 network protocol is incompatible with 1.0.0.

## HUD and effects

Chunk coordinates and active time appear above a divider. A separate Y indicator beside the panel shows your height at foot level. Toggle it independently in the H menu. The teleport counters sit below it with their values aligned on the right. The separate action area shows the current key hint, cooldown or vote. When anchored at a bottom corner, votes open above the counters.

Press **H** to open Through Chunks Settings. Rebind both keys under **Through Chunks** in Controls. Choose HUD rows, voting progress, background, corner, scale (50–200%), opacity and offsets. Set border color, opacity, waves and transition effects independently. Toggle mod travel and vote sounds locally. Vanilla portal and pearl effects remain vanilla. **Preview** shows the draft, **Done** saves, **Cancel** or Esc discards and **Defaults** resets the draft. F1 hides the HUD. A vote still appears in the action bar with HUD disabled.

## Destination preparation

After 10 seconds of active play the server starts one bounded search. It requests one FULL chunk at a time, checks up to 16 columns per step and gradually warms a square around the first safe target. Radius 0, 1 or 2 allows 1, 9 or 25 explicit tickets. Vanilla terrain generation can load additional dependencies. Background work slows to one step every three ticks and suspends new work above 45 ms average tick time. An exhausted search does not loop.

A vote can promote an in-progress search without waiting for the rest of the square. The server checks safety and group capacity again before moving. Search tickets are released on completion, invalidation, timeout, empty team or shutdown. Short fades never disable the physical wall. Server preparation cannot guarantee that clients have rendered terrain.

## Commands

Both `/throughchunks` and `/tc` accept the same arguments.

| Command | Access | Effect |
| --- | --- | --- |
| `/tc`, `/tc info` | Everyone | Dimension, chunk, live team size, cooldown and search status |
| `/tc random`, `/tc vote` | Participants | Same request as R |
| `/tc stats` | Everyone | Shared timer, counters and team info |
| `/tc help` | Everyone | Available commands |
| `/tc vote cancel` | Admin | Cancel the current vote |
| `/tc config`, `/tc config get <option>` | Everyone | List or read runtime options |
| `/tc config set <option> <value>` | Admin | Validate, save and apply a setting |
| `/tc config reset <option>`, `/tc config reset all` | Admin | Restore one option or the full server defaults |
| `/tc reload` | Admin | Reload server settings and cancel a pending search |
| `/tc set <chunkX> <chunkZ>` | Admin | Find a safe team landing in the specified chunk of the active dimension |

Coordinates are chunk indices. For example, `/tc set -1 0` selects blocks from X −16 through −1 and Z 0 through 15. Admin commands require the Minecraft admin permission level. A spectator cannot initiate travel.

## Configuration

The mod creates missing files on first use. Missing keys inherit defaults. Invalid files are preserved and defaults are used, with a warning in the log. The H screen applies local settings without a restart. Restart the client only for external JSON edits.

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
  "restrictCreativePlayers": true,
  "enableTeleportVoting": true,
  "teleportVoteDurationSeconds": 30,
  "enableTeleportPreloading": true,
  "teleportPreloadRadius": 1,
  "teleportPreloadDelaySeconds": 10
}
```

Distances are inclusive Euclidean distances in chunks, from 1 to 1,875,000. The minimum cannot exceed the maximum. Cooldown accepts 0–86,400 seconds and attempts accept 1–1,024. Disabling creative restrictions removes creative players from the participating team.

Runtime arguments work from chat and the server console. For example, use `/tc config set minDistance 64` or `tc config set voting false`. A successful configuration apply clears transient searches, prepared destinations and votes. Active cooldown, progress and world state remain intact. A failed atomic save leaves the running configuration unchanged.

| Option | Values |
| --- | --- |
| `cooldown`, `preloadDelay` | 0–86400 seconds |
| `minDistance`, `maxDistance` | 1–1875000 chunks, min ≤ max |
| `searchAttempts` | 1–1024 |
| `voteDuration` | 1–3600 seconds |
| `preloadRadius` | 0–2 chunks |
| `voting`, `randomTeleport`, `pearlTeleport`, `preload` | true or false |

Local settings live in `config/throughchunks-client.json`. Older files inherit missing defaults. The screen provides a color palette. The file also accepts custom six-digit RGB values such as `#55D9FF`. Client settings have no authority over gameplay.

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

The installable artifact is `build/libs/through-chunks-1.1.0.jar`. The sources JAR is for code inspection. Pushes and pull requests run the JVM suite and build on Java 25. The optional graphics test runs with `.\gradlew.bat -PclientTests runClientGameTest`. See [gameplay verification](docs/TESTING.md) for test scope and manual scenarios.

## Limitations

- Use vanilla dimensions and matching clients. Other mods can add custom interaction or movement paths outside the vanilla hooks.
- A completely destroyed active chunk can have no valid place for a returning player. Restore safe ground or use the server console to select a safe chunk. The mod never fabricates a rescue platform.
- Random travel generates new terrain. Larger distances and more attempts can increase save size and server load.
- Group rollback is best effort if another mod interferes or a connection fails during a transfer. Multi-client play, vehicle edge cases and the full dragon fight require manual release checks.
