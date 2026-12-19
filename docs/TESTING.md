# Gameplay verification

Run `./gradlew test` for the JVM suite. For the real Fabric client and an isolated integrated server, run `./gradlew -PclientTests runClientGameTest` with a working graphics driver. The automated client scenario checks spawning, wall collision, hazardous landings, conflicting requests, local and external pearls, R, cooldown, spectator recovery, save reload and vanilla portal destinations in both directions. It calls portal destination logic directly, without waiting inside a portal or completing the dragon fight.

The test mod lives under `src/gametest`. Its temporary worlds and screenshots live under `build/run/clientGameTest` and are disposable. The test runner can clear this directory on each run.

## Manual release checklist

Use fresh survival saves. Repeat the team cases over LAN and on a dedicated server with two clients (A and B), then add C in spectator mode. Compare /tc info, F3 coordinates and HUD on both clients after each step.

| Scenario | Expected result |
| --- | --- |
| New normal world, including an ocean seed | Safe ground in or near the initial chunk. No new platform. |
| Join during search, disconnect and reconnect | The current team lands together. Late joins realign without moving the team. |
| A and B press R simultaneously | One destination and one shared timer. Rebinding R updates the hint. |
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
| Toggle F1, GUI scale, language and client options | HUD hides under F1. Border, text and remapped key update correctly. |
| Load malformed JSON and restart | Original files remain intact. Defaults apply and a warning is logged. |
