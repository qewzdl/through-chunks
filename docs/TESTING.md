# Gameplay verification

Run `./gradlew test` for the JVM suite. For the real Fabric client and an isolated integrated server, run `./gradlew -PclientTests runClientGameTest` with a working graphics driver. The automated client scenario checks spawning, wall collision, hazardous landings, conflicting requests, local and external pearls, R, cooldown, spectator recovery, save reload and vanilla portal destinations in both directions. It calls portal destination logic directly, without waiting inside a portal or completing the dragon fight.

The test mod lives under `src/gametest`. Its temporary worlds and screenshots live under `build/run/clientGameTest` and are disposable. The test runner can clear this directory on each run.

## Automated coverage

JUnit exercises majority thresholds, duplicate requests, withdrawal, timeouts, changing membership, cooldown locking, monotonic active time, committed statistics, v1 migration, v2 chunk persistence, all five packet codecs, JSON compatibility and atomic replacement failure. The client game test captures English and Russian HUD screenshots, opens H, validates console configuration and preload invalidation, checks the wall at a Nether portal spanning two chunks and reopens the saved destination. A second server player with an embedded network channel tests the vote gate and group counting. This setup uses one rendered client.

The game test prints elapsed milliseconds for the first safe target, warm-up and R to commit, along with explicit search tickets, loaded chunks, average server tick duration and a heap snapshot. It uses a disposable flat world. Run multiple trials with comparable terrain and cold caches before drawing performance conclusions. Loaded chunk counts include vanilla dependencies, spawn and player tickets. A single heap sample cannot establish a leak.

## Manual release checklist

Use fresh survival saves. Repeat the team cases over LAN and on a dedicated server with two clients (A and B), then add C in spectator mode. Compare /tc info, F3 coordinates and HUD on both clients after each step.

| Scenario | Expected result |
| --- | --- |
| New normal world, including an ocean seed | Safe ground in or near the initial chunk. No new platform. |
| Join during search, disconnect and reconnect | The current team lands together. Late joins realign without moving the team. |
| A and B press R simultaneously | One destination, one count and one shared timer. Rebinding R updates the hint. |
| Constrain the world border and repeat R | No destination, no movement, short retry delay only. |
| Throw a pearl locally and across the wall during cooldown | Local throw moves only its owner. External throw moves everyone. Only the owner takes damage. |
| Launch two pearls, change chunks, kill or disconnect a thrower | No stale group transfer or duplicate damage. |
| Die during search and respawn with a local bed or anchor | Loot, experience and hardcore rules remain vanilla. Respawn uses the current destination. A remote anchor keeps its charge. |
| Restart server or reopen save | Same dimension, coordinates and unexpired cooldown. |
| Nether portal in both directions | Everyone arrives near the exit below the Nether roof. No bounce loop. |
| End portal, gateway, dragon exit and credits | All active players follow safely. Check both first and subsequent exits. |
| Sprint, swim, fly with Elytra, use Riptide, ride a boat, horse or minecart, trigger a piston and explosion | Player and occupied vehicle stay inside. Vertical movement and unoccupied mobs remain free. |
| Mine, place blocks against an edge, place a bed, use buckets or boats, attack mobs and open containers across the wall | Outside actions fail. Inside actions, redstone and flowing water work. |
| Spectate, return to survival, then change creative participation and reload | Spectators stay independent and cannot initiate travel. Rejoining players return safely. |
| Toggle F1, GUI scale, language and H options | Check preview, defaults, Done, Esc, Cancel, sound toggles, F1 and both remapped keys. Check all corners on small screens with effects and chat active. Verify that a vote leaves the statistics anchored and hiding a group removes the divider. |
| A votes, B disconnects, then rejoins | No automatic transfer. An explicit vote is needed. A reconnecting player receives the active count. |
| Four players vote, withdraw and time out | Two votes never pass. Three pass immediately. Last withdrawal, timeout and admin cancellation leave cooldown untouched. |
| Turn off HUD and start a vote | Action bar still identifies initiator, counts, percentage and assigned key. |
| Pause offline, open to LAN, spectate, die, run /time set, restart | Only active unpaused play advances time. Statistics and deadline survive. |
| Set a high distance, enable radius 2 and shrink the world border | At most 25 explicit tickets. No stale landing or abandoned tickets after cancellation or empty team. |
| Re-enter a portal at a negative seam with multiple players | Only the exit chunk is accessible. The wall still blocks movement and interactions across the seam. Disconnect during transition and verify team recovery. |
| Connect with a mismatched version | Clear protocol requirement, no misdecoded status. |
| Load a copy of a 1.0.0 world | Same dimension, coordinates and remaining cooldown. Both counters start at zero.  |
| Load malformed JSON and restart | Original files remain intact. Defaults apply and a warning is logged. |
