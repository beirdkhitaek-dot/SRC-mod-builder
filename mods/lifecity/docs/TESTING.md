# Testing checklist

## Build checks
- [ ] `gradle --no-daemon clean build`
- [ ] Verify the JAR is produced in `build/libs/`.
- [ ] Launch `gradle runClient` and inspect latest.log for registry/render errors.
- [ ] Launch `gradle runServer` and verify dedicated-server startup without client class loading.

## Gameplay checks
- [ ] Join world; `/life balance` creates and persists a profile.
- [ ] Deposit/withdraw reject invalid and insufficient amounts.
- [ ] Job application accepts only registered jobs.
- [ ] Work payout cooldown survives reconnect/restart.
- [ ] Payroll does not duplicate when players change dimensions or reconnect.
- [ ] Needs values remain in 0..100 and persist.
- [ ] Citizens spawn with names, can be interacted with and retain NBT after reload.
- [ ] Police citizens only target players with wanted level > 0.
- [ ] Home coordinate survives restart and teleport is safe.
- [ ] Business purchases use registry prices and cannot be bought twice.
- [ ] Two players can use the economy without balance desynchronization.
- [ ] Vehicle passenger, movement, fuel and entity tracking are checked on dedicated multiplayer.

## Current verification state
The source authoring environment did not contain Gradle and could not resolve external hosts, so a ForgeGradle compile or runtime test could not be executed here. Run the checks above in GitHub Actions or a local Java 17 + Gradle environment before distributing the JAR.
