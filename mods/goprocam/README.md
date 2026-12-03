# GoPro Helmet Cam (Forge 1.20.1)

Client-side mod. Press G to toggle. TACZ aware (auto-reduces effects while aiming).

## Build
1. Install JDK 17.
2. Copy `gradlew`, `gradlew.bat` and the `gradle/` folder from the official
   Forge 1.20.1 MDK (47.x) into this folder. (Or use an installed Gradle 8.1.x.)
3. Run `./gradlew build` (Windows: `gradlew build`).
4. Jar is in `build/libs/goprocam-1.20.1-1.0.0.jar`. Put it in your mods folder.

Test in dev: `./gradlew runClient`

## Files
- src/main/java/com/example/goprocam/GoProHelmetCam.java  - all logic
- src/main/resources/META-INF/mods.toml                    - mod info
- src/main/resources/assets/goprocam/lang/en_us.json       - key names
