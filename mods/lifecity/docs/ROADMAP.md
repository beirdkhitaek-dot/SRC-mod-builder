# LIFE CITY implementation roadmap

## Milestone A — simulation foundation (current)
Server-owned persistent profiles, economy operations, career catalogue, shift cooldowns, villager identity and periodic needs.

## Milestone B — daily life loop
Add sleep/rest actions, hydration/food interactions, illness/injury state, medical treatment, and configurable simulation rates. Needs must be server-authoritative and must not silently overwrite vanilla hunger.

## Milestone C — citizen autonomy
Add bounded citizen schedules, home/work POIs, daily activity state machines, social graph persistence, reputation memory and event reactions. Use chunk-aware ticking and strict per-world tick budgets. Do not run global scans every tick.

## Milestone D — businesses and housing
Add registered blocks/menus, business inventories, opening hours, employee shifts, rent contracts, utility bills and ownership records. Transactions must be atomic and persisted.

## Milestone E — transport
Introduce licensed vehicle entities, fuel, damage, ownership, keys, parking and traffic rules. Vehicle physics must be server authoritative and tested for latency.

## Milestone F — law and emergency services
Add evidence records, witness reports, wanted-level decay, dispatch tasks, arrest/jail workflows, fines and court records. Avoid making arbitrary player punishment without clear in-game evidence.

## Milestone G — city content and UI
Add city-generation structures, phone interface, map, bank terminal, job boards, shop menus, localization and accessibility.

## Engineering requirements
- All currency changes go through a validated service; never trust client-supplied balances.
- Every persistent schema change must have a backward-compatible default or migration.
- Every repeating task must be throttled and bounded by loaded chunks/entities.
- Network packets must validate sender, distance, permissions and input ranges.
- Keep optional integrations isolated so the base mod runs without dependencies.
- Add GameTests/unit tests for economy boundaries, cooldowns, serialization and multiplayer authority before marking a milestone complete.
