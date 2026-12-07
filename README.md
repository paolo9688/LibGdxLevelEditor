# LibGdxLevelEditor

A lightweight, standalone, open-source **2D Level Editor** built with **LibGDX + Dear ImGui** (`Minimal Canvas` UI), designed as a fast, modern alternative to Tiled/LDtk for 2D indie games.

![LibGdxLevelEditor Minimal Canvas UI](https://github.com/paolo9688/LibGdxLevelEditor/blob/qa-artifacts/issues/7/le_issue7_standalone_jar.png?raw=true)

---

## Features

- **Minimal Canvas UI (Dear ImGui)**: ~78% dedicated viewport, floating vector toolbar, contextual floating Inspector, and crisp pixel-perfect previews.
- **Built-in Procedural Starter Pack**: launches immediately out-of-the-box with zero external asset dependencies.
- **Dynamic PNG Asset Importer & Native File Picker (`TinyFileDialogs`)**:
  - Import any `.png` **Tileset** with automatic grid slicing (`16x16`, `32x32`, `48x48`, custom margin/spacing), live grid preview, and `Skip Empty Tiles` alpha filtering.
  - Import any `.png` **Prop** with live collider rectangle preview (`offsetX/Y`, `width/height`, `sortYOffset`).
  - Save and reload everything in a portable `project.editor.json` workspace.
- **Dynamic Layers (`LevelData` v2)**:
  - Create, rename, reorder (`Up`/`Dn`), toggle (`ON`/`OFF`), and delete typed layers (`TILE`, `PROP`, `COLLISION`, `ENTITY`).
  - Painter's-order rendering with frustum culling for tiles and top-down Y-sorting for props.
- **Entity Templates & Custom Properties**:
  - Define custom entity templates (name, badge color, shape `CIRCLE`/`STAR`/`DIAMOND`/`SQUARE`, default key-value properties).
  - Edit per-instance custom key-value properties directly inside the contextual floating Inspector.
- **External Play / Run Command (`F5`)**:
  - Configure `runWorkingDir` and `runCommand` (with `{MAP_PATH}`, `{MAP_NAME}`, `{PROJECT_DIR}` placeholders) in `File > Project Settings...`.
  - Pressing **`▶ Run` (`F5`)** auto-saves the map, launches your target game, and streams live stdout/stderr inside the **Run Output** console.
- **Zero-ImGui Java Runtime Helper (`LevelRuntimeHelper`)**:
  - Load `project.editor.json` + map JSON in any LibGDX game with 1 line, render all layers, extract all collision rectangles (explicit + solid props), and query entities & custom properties.

---

## Quick Start

### Run from source
```bash
./gradlew :lwjgl3:run
```
*(On Windows PowerShell: `.\gradlew.bat :lwjgl3:run`)*

### Build Standalone Distributable JAR
```bash
./gradlew :lwjgl3:jarWin      # Windows standalone fat JAR
./gradlew :lwjgl3:jarLinux    # Linux standalone fat JAR
./gradlew :lwjgl3:jarMac      # macOS standalone fat JAR
./gradlew :lwjgl3:jar         # Cross-platform fat JAR
```
The built JAR is placed in `lwjgl3/build/libs/` and can be launched with:
```bash
java -jar lwjgl3/build/libs/LibGdxLevelEditor-1.0.0-win.jar
```

---

## Using Maps in Your LibGDX Game (`LevelRuntimeHelper`)

The `core` module has **zero dependencies on Dear ImGui or LWJGL3**:

```java
LevelRuntimeHelper.LevelBundle bundle = LevelRuntimeHelper.loadBundle(
    Gdx.files.internal("project.editor.json"),
    Gdx.files.internal("Maps/level_1.json")
);

// Render all visible tile & Y-sorted prop layers
batch.begin();
bundle.render(batch, camera);
batch.end();

// Extract all collision rectangles (explicit collision layers + solid props)
Array<Rectangle> colliders = bundle.collectAllCollisions();

// Query entities and custom properties
LevelData.EntitySpawn player = bundle.findFirstEntity("player_spawn");
String facing = LevelRuntimeHelper.getProperty(player, "facing", "down");

// Clean up GPU textures in Screen.dispose()
bundle.dispose();
```

---

## Keyboard Shortcuts

| Shortcut | Action |
| :--- | :--- |
| `B` / `F` / `E` / `V` / `X` | Brush / Fill / Eraser / Select / Collision Box |
| `G` / `C` | Toggle Grid / Toggle Collisions overlay |
| `Right-Click` / `Middle-Click` / `Space + Drag` | Pan camera |
| `Mouse Wheel` | Zoom at cursor |
| `Shift` (hold) | Free placement (temporarily disable grid snap) |
| `Ctrl+S` | Save map JSON |
| `Ctrl+Z` / `Ctrl+Y` | Undo / Redo |
| `Del` | Delete selected Prop / Entity / Collision |
| `F5` | Save & execute External Play / Run Command |
| `F12` | Capture PNG screenshot |

---

## License

Copyright 2026 Paolo Prazzoli

Licensed under the **Apache License, Version 2.0** — see the [LICENSE](LICENSE) file for details.
