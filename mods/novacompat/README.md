# Nova Android Compat v1.1.1

Improved Fabric compatibility mod to help **PC clients** (especially NovaClient and similar) run more stably on Android launchers:

- PojavLauncher
- Amethyst
- Zalith Launcher
- Fold Craft Launcher

## What it does

- Detects Android / Pojav / Amethyst / Zalith environment
- Prevents common window icon crashes
- Soft-caps very high render distance (helps prevent OOM on phones)
- Applies safer system properties
- Logs clear status so you can confirm it is active

## Build (on Termux or PC)

```bash
# Low memory build (Termux)
export GRADLE_OPTS="-Xmx600m -XX:MaxMetaspaceSize=200m -Dorg.gradle.daemon=false"
./gradlew build --no-daemon --max-workers=1 -Dorg.gradle.jvmargs="-Xmx600m"
```

Output jar: `build/libs/nova-android-compat-1.1.1.jar`

## Installation

Put the jar in the same `mods` folder as your PC client (NovaClient etc.).

## Notes

- Currently set for Minecraft 1.21.1.  
  If your client uses 1.21.4 / 1.21.11 etc., edit `gradle.properties` and rebuild.
- This is still a best-effort layer. Some advanced modules inside clients may still need specific fixes.

## License

MIT
