# Architecture overview

## Runtime ownership
- Forge registries are declared through `DeferredRegister` in `registry/`.
- `LifeCityData` is the durable overworld `SavedData` store. All dimensions access the same instance through `level.getServer().overworld()`.
- Commands and gameplay services mutate profile state on the logical server and call `setDirty()` after durable changes.
- `LifeCityEvents` handles player needs ticks, wanted-level dispatch checks, periodic payroll and server startup logging.
- Citizens and vehicles are world entities; their entity-specific state is saved through entity NBT.
- `LCNetwork` reserves a versioned channel for future custom client/server packets. No custom phone/HUD packet protocol is implemented yet.
- Client renderers are registered in a `Dist.CLIENT` mod-bus subscriber to avoid loading renderer classes on a dedicated server.

## Package map
- `command`: Brigadier command registration and validation.
- `data`: persistent player/citizen profiles.
- `entity`: citizen and experimental vehicle entities.
- `event`: Forge event integration.
- `item`: smartphone item behavior.
- `network`: versioned SimpleChannel.
- `registry`: entity and item registrations.
- `simulation`: jobs, businesses, payroll, shop, housing, debt, schedules, names and population services.
- `world`: crime, needs and vehicle helper services.
- `client`: client-only entity renderers.

## Persistence compatibility
`LifeCityData.load` uses default values for absent fields so worlds created by earlier development ZIPs can load. Do not rename `lifecity_world_data`, profile NBT keys, entity registry IDs or the mod ID after release without a migration plan.

## Performance model
- Player needs update once per 1,200 player ticks.
- Citizen needs update once per 1,200 entity ticks; schedule state updates every 100 entity ticks.
- Economy processing runs on a bounded 1,200-server-tick event and only processes a player's daily records when the 24,000-tick interval has elapsed.
- Citizen spawn command is capped at 32 per invocation and requires operator permission.
- Police dispatch checks run every 100 player ticks and enforce a per-player 600-tick cooldown and nearby-officer cap.

This is a prototype architecture. A production crowd manager should use spatial buckets, simulation LOD and explicit per-world tick budgets.
