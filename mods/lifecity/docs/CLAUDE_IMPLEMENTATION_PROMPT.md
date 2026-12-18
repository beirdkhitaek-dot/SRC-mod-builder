# Claude implementation prompt — LIFE CITY

You are the senior Minecraft Forge mod engineer continuing this exact repository. The project is **LIFE CITY**, a GTA-inspired real-life city simulator for Minecraft Java **1.20.1**, Forge **47.2.0**, Java **17**, official Mojang mappings. It must support integrated singleplayer and dedicated multiplayer.

## Non-negotiable workflow
1. Inspect the entire repository before editing. Treat existing source as the source of truth; do not invent APIs.
2. First run `gradle --no-daemon build` (or `./gradlew build` if a wrapper is added). Fix every compilation error before adding features.
3. Do not replace working systems with stubs, fake features, placeholder methods or comments claiming functionality.
4. Make small, coherent commits/changes. After each subsystem, compile again.
5. Preserve old NBT fields and stable registry IDs. Add versioned migrations when changing persistent data.
6. All authoritative money, jobs, inventory transactions, wanted levels, ownership and AI decisions must be validated on the logical server. Never trust client values.
7. Dedicated server must never load client-only classes. Use Forge Dist.CLIENT event subscribers for renderers and screens.
8. Prevent exploits: server-side price lookup, permission checks for admin commands, cooldowns, bounds checks, overflow-safe arithmetic, and rate-limited entity spawning.
9. Do not claim tests passed unless they were actually run. Record exact commands and results.

## Current source systems
- `LifeCity.java`: mod entry point.
- `data/LifeCityData.java`: overworld SavedData for player and citizen profiles.
- `command/LifeCityCommands.java`: `/life` command tree.
- `simulation/JobRegistry.java`, `BusinessRegistry.java`, `EconomyService.java`, `BusinessService.java`, `HousingService.java`, `CitySimulation.java`.
- `entity/CitizenEntity.java`: named citizen with basic goals and simple needs.
- `entity/LifeVehicleEntity.java`: experimental vehicle entity; current visual is only a wireframe placeholder.
- `registry/LCEntities.java`, `LCItems.java`.
- `event/LifeCityEvents.java`, `network/LCNetwork.java`, `client/LifeCityRenderers.java`.
- `docs/FEATURE_STATUS.md` is the authoritative truth table; update it with every implementation.

## Target final gameplay
Build these as real integrated features, not disconnected command-only demos:

### 1. City and world
- Configurable city districts and city-generation structures: residential, commercial, industrial, civic and downtown.
- Roads, sidewalks, streetlights, traffic signals, crosswalks, parking and navigable pedestrian areas.
- Data-driven building/business definitions and configurable spawn/population limits.
- A bounded population manager that simulates off-screen citizens cheaply and activates detailed AI only near players.

### 2. Human citizens
- Custom citizen entity with stable UUID, generated name, age category, personality traits, occupation, home, workplace, schedule, needs, money, relationships and persistent NBT.
- Schedule states: sleep, commute, work, eat, shop, socialize, recreation and return home.
- Citizens should navigate safely, avoid water/lava/hostile mobs, use doors where practical, and recover if a path fails.
- Relationship graph keyed by citizen UUID and player UUID; friendship, family, coworker, reputation and dialogue choices.
- Citizen interactions: talk, trade, hire, offer jobs, report crimes and provide services.
- No excessive per-tick scans. Use spatial indexing, tick staggering and configurable simulation distance.

### 3. Jobs and progression
- Data-driven careers, shift start/end, job locations, duties, wages, experience, promotions, skills, reputation and termination.
- Real job actions/minigames (cashier checkout, delivery package route, farming harvest, mechanic repair, medical treatment, police patrol, construction task).
- Employer payroll and worker records. Prevent repeated command payout exploits.

### 4. Economy
- Wallet, bank, ATM, account transfers, transaction ledger, loans, interest, debt, taxes, rent, utilities, insurance, credit history and price configuration.
- Use long/BigDecimal safely; never overflow. All prices and transaction outcomes validated server-side.
- Business ownership with inventory, stock, suppliers, employees, opening hours, customer demand, revenue, expenses and profit reports.
- Shops with actual buy/sell menus, stock limits and item delivery. No arbitrary client price arguments.

### 5. Housing
- Buy/rent properties with fixed server-side listings, deposits, rent cycles, utilities, furniture, storage, keys, roommates and eviction/default rules.
- Home interiors and safe teleport/waypoint handling. Validate dimension, loaded chunks and safe destination.

### 6. Vehicles and transport
- Proper rendered vehicle models, sounds, animations, server-authoritative input packets, steering, acceleration, braking, reverse, collision, damage, fuel, engine state and repair.
- Vehicle ownership, keys, registration, licenses, dealership, garage, parking and insurance.
- NPC traffic with traffic lights, road lanes, pathfinding and collision avoidance. Keep entity counts bounded.
- Public transport: buses, taxis, trains and airport/aircraft as later milestone.

### 7. Law and emergency services
- Crimes, witness reporting, evidence, wanted levels, police dispatch, patrols, pursuits, arrests, handcuffs, jail, fines, court and criminal record.
- Police must distinguish innocent players and must not attack everyone. AI must work on dedicated servers.
- Firefighters, fires, ambulance, injuries, hospitals and treatment.

### 8. Player life and UI
- Needs: hunger, thirst, sleep, hygiene, stress, health/injury, mood and stamina, with fair gameplay consequences and accessible config.
- Smartphone GUI with bank, jobs, map, contacts, messages, business, vehicle, property and settings apps.
- HUD with money, needs, wanted level and active job. Respect server config and client options.
- Data-driven localization; English default.

### 9. Multiplayer, security and performance
- Dedicated-server-safe networking, packet validation, per-player rate limits, permission checks and authoritative state.
- Correct sync to tracking clients; no duplicate transactions on reconnect.
- Save/load tests, disconnect/reconnect tests, multiple players interacting with one business/vehicle, chunk unload/reload and dimension changes.
- Configurable entity caps, LOD simulation, tick budgets and profiling counters.

## Required deliverables
- A compiling ForgeGradle project and a distributable `lifecity-<version>.jar`.
- All source assets, data packs, recipes, loot tables, language files and configs.
- GitHub Actions that builds on push/PR and uploads the JAR.
- Automated unit tests for economy, jobs, housing and data migration where possible.
- `docs/FEATURE_STATUS.md`, `docs/ARCHITECTURE.md`, `docs/TESTING.md`, and `CHANGELOG.md`.
- An end-user guide with commands, installation, server setup and known limitations.

## First milestone to execute now
1. Compile and repair this existing project.
2. Add Gradle wrapper.
3. Replace placeholder vehicle wireframe with a real model and correct client-side input networking.
4. Add proper NPC daily schedule states, home/work assignments, interaction menu and persistence.
5. Add test coverage for banking, salary cooldowns, property purchase, business purchase and wanted-level logic.
6. Test both runClient and runServer; report failures honestly.

Do not call the mod complete while any item in the target gameplay list is missing. Work in staged milestones, keep the repository buildable at each milestone, and provide a concise implementation report with changed files, build output and remaining limitations.
