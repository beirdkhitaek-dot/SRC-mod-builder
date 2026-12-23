# NeverSkid v1.5.2 — HUD/GUI Scale settings + build-time identifier renaming

## What's new
- New "HUD Scale" slider in the HUD module: scales every HUD element together, on top of each element's own individual size (still adjustable per-element via scroll while in chat-edit mode).
- New "GUI Scale" slider in the NeverSkid module: scales the whole menu (panels, text, buttons) up or down, across all three menu styles (Terminal, Sidebar Glass, Dropdown iOS).
- Build pipeline: release jars now also go through identifier renaming (classes/methods/fields renamed to random short identifiers, debug info stripped) to reduce jar size and protect the source. A plain (non-renamed) jar is still produced alongside it for debugging crash reports.

## How to use
- HUD Scale: ClickGUI → Client tab → HUD module → "HUD Scale" slider.
- GUI Scale: ClickGUI → Client tab → NeverSkid module → "GUI Scale" slider.
- Both default to 1.0 (unchanged from before this update) — move the slider to resize.
- Private test build — please check: HUD Scale and GUI Scale both resize correctly and clicking/dragging/scrolling still lines up with what's drawn at non-default scale values, on all three menu styles.
