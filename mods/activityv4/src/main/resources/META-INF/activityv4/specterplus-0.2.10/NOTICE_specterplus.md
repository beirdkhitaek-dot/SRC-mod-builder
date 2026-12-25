# Specter+ third-party notices

Specter+ bundles or uses the following third-party components. Each keeps its own license.

| Component | License | How Specter+ uses it |
|---|---|---|
| [Fabric API](https://github.com/FabricMC/fabric) modules: api-base, lifecycle-events-v1, networking-api-v1, screen-api-v1, key-binding-api-v1, resource-loader-v1, rendering-v1, command-api-v2 | Apache-2.0 | Bundled jar-in-jar |
| [Fabric Loader](https://github.com/FabricMC/fabric-loader) | Apache-2.0 | Runs the mod (not bundled) |
| [Plus Jakarta Sans](https://github.com/tokotype/PlusJakartaSans) by Tokotype | SIL Open Font License 1.1 | Clean theme font; license in `assets/specterplus/font/plus-jakarta-sans-ofl.txt` |
| [Pixelify Sans](https://github.com/eifetx/Pixelify-Sans) | SIL Open Font License 1.1 | Blocky theme font (as a glyph bitmap); license in `assets/specterplus/font/pixelify-sans-ofl.txt` |
| Gson, fastutil, JOML, LWJGL (shipped with Minecraft) | Apache-2.0 / Apache-2.0 / MIT / BSD-3-Clause | Used through Minecraft (not bundled) |

Specter+ contains no code from Meteor Client or from Specter's Meteor-derived core. It works with Specter Client
(a separate, GPL-3.0 mod) but does not include or link to it. See `PROVENANCE.md`.

Minecraft is a trademark of Mojang. Specter+ is not affiliated with Mojang, Microsoft, Meteor Development or
DonutSMP.
