# Activity Finder

Meteor Client addon that detects player activity leaking through anti-ESP systems (e.g. DonutSMP-style) and renders scored chunks with dig-down hotspots.

## Modules

### Base Finder (`base-finder`)
- Listens to `ChunkDeltaUpdate` and `BlockUpdate` packets
- Clusters non-natural block/air updates below a configurable Y
- Scores chunks by update density and simulation distance
- Alerts via chat and/or toast when a new chunk is flagged

### Chunk Finder (`chunk-finder`)
- Renders flagged chunks within render distance
- Color grades by score (green → yellow → red)
- Optional vertical dig-beacon on the hottest hotspot
- Corner markers on chunk borders

## Settings
- **simulation-distance** – lower values weight updates more heavily
- **sensitivity** – clue score multiplier
- **max-y** – ignore surface noise
- **min-score** – render threshold
- **dig-beacon** – show vertical guide line

## Build

```bash
./gradlew build
```

Output JAR will be in `build/libs/`.

Place the JAR in your `.minecraft/mods` folder together with Meteor Client.

## License

CC0-1.0
