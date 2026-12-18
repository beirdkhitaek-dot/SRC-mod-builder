# Feature status — honest implementation matrix

## Implemented in source
- Forge 1.20.1 mod entry point, deferred entity/item registration and metadata.
- Server-owned persistent player wallet, bank, job, level, work cooldown, needs, wanted level, debt, reputation, home marker and owned-business IDs.
- Safe deposit/withdraw validation, a 100-entry transaction ledger, fixed-price business purchases and an allowlisted starter shop.
- Career catalogue (cashier, builder, doctor, police, mechanic, delivery, teacher, chef, farmer, taxi, security, journalist, bus driver).
- Work payout cooldown, job XP/promotions and periodic bank payroll.
- Hunger, thirst and energy values with simple periodic decay and basic eat/drink/sleep commands.
- Citizen entity with generated name, occupation, saved needs/mood, coarse daily schedule states, basic wandering/look goals, day/night energy changes, persistent player relationship scores and interaction dialogue.
- Police-occupation citizens can target players whose wanted level is above zero; a bounded wanted-level dispatch prototype spawns nearby officers.
- Basic experimental vehicle entity with fuel/condition persistence, passenger seat and server-side movement calculation; renderer is a wireframe placeholder.
- Home coordinate persistence and teleport command.
- Crime/wanted-level/fine data logic, capped credit loans, repayment and daily interest.
- Smartphone, bank-card and identity-card item registrations.
- Daily passive business revenue with 5% tax, home utility bills, debt interest, transaction history, fixed-price starter shop and basic loans.
- GitHub Actions build workflow.

## Partial / prototype only
- Citizens have coarse schedule labels and player relationship scores, but do not yet have complete path-based home/work schedules, family trees, individual bank accounts, shop jobs, branching dialogue trees or needs-driven behavior.
- Police AI is a basic wanted-level dispatch/hostile-target prototype, not a full evidence, pursuit, arrest and jail system.
- Vehicles are not production-ready: no detailed model, animation, custom steering input protocol, engine audio, collision damage, traffic rules, fuel-station UI or vehicle ownership/registration.
- Businesses are ownership records with simplified fixed daily passive revenue; there are no physical shop inventories, staff simulation, customer flow, real operating costs or supply chains.
- Housing is a saved waypoint/ownership marker, not a real estate market, rent, furniture or utility simulation.
- Smartphone currently displays a text summary; there is no graphical phone UI or map app. The starter shop is command-driven and uses a small item allowlist.
- Needs are simulation values and are not yet integrated into vanilla health effects or food item consumption.
- Multiplayer is supported through server-authoritative state and normal entity tracking, but there is no custom client HUD/network sync protocol yet.

## Not implemented
- Procedural city generation and road/building infrastructure.
- Full pedestrian crowd manager, traffic lights, buses/taxis as scheduled NPC services.
- Hospital treatment, injuries, ambulance and fire department gameplay.
- Education progression, skill trees, licenses and criminal court.
- Credit scoring, variable interest rates, insurance and dynamic market pricing. (Basic fixed-rate loan, utility bill and flat business tax prototypes exist.)
- Working vehicle dealership, garage UI, car customization and repair minigames.
- Full 3D vehicle assets, sounds, animations, polished GUI, localization and accessibility.

A feature is not considered complete until it is implemented, compiled, tested in singleplayer and dedicated multiplayer, and documented here.
