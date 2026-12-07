# LibGdxLevelEditor — Specifica Tecnica & Funzionale (Standalone)

Questo documento definisce l'architettura, il layout **Minimal Canvas** e le funzionalità del Level Editor 2D **standalone e open-source** basato su **LibGDX + Dear ImGui** (`com.github.paolo9688.libgdxleveleditor`).

---

## 1. Obiettivo e Filosofia

Creare un editor di livelli 2D leggero, intuitivo e moderno, pensato come alternativa snella a Tiled/LDtk:
- **Immediato e intuitivo**: niente menu annidati o configurazioni rigide.
- **Massimo spazio alla mappa (Viewport-First)**: ~78% della finestra dedicato al canvas, senza colonne laterali superflue.
- **Generico e riutilizzabile (Standalone)**: funziona con **qualsiasi tileset, sprite ed entità** importati dall'utente, salvando un JSON pulito e facilmente caricabile in qualsiasi progetto LibGDX (o altro engine 2D).

---

## 2. Layout UI — "Minimal Canvas"

L'interfaccia utilizza **Dear ImGui** (`imgui-java`) con tema *Warm Dark Charcoal* (`#18181B`) e accenti ambra/oro (`#E5A93C`):

1. **Menu Bar ultra-sottile in cima (24 px, `ImGui.beginMainMenuBar`)**:
   - **File**: `New Project...`, `Open Project...`, `New Map`, `Open Map...`, `Save (Ctrl+S)`, `Save As...`, `Exit`
   - **Edit**: `Undo (Ctrl+Z)`, `Redo (Ctrl+Y)`, `Delete Selected (Del)`
   - **Map**: `Resize Map`, `Clear Active Layer`
   - **Assets**: `Import Tileset (PNG)...`, `Import Prop (PNG)...`, `Entity Templates...`
   - **View**: `Grid (G)`, `Snap to Grid`, `Show Collisions (C)`, `Reset Camera / Zoom`
   - Indicatore file corrente a destra (`livello_1.json *` se non salvato).

2. **Pannello Sinistro Unico (~22% larghezza)**:
   - **Sezione `Layers`**: lista dinamica dei layer (creabili, rinominabili, riordinabili, visibilità ON/OFF).
   - **Sezione `Palette`**: tab `[Tiles] [Props] [Entities]` con anteprime pixel-perfect (`Nearest`) adattate automaticamente alla larghezza disponibile e pulsanti rapidi `+ Import`.

3. **Toolbar Fluttuante in Alto al Centro (bordi squadrati)**:
   - Icone vettoriali nitide (`EditorIcons` via `ImDrawList`) con evidenziazione ambra e tooltip con shortcut:
     - `Brush (B)`, `Fill (F)`, `Eraser (E)`, `Select (V)`, `Collision (X)`, `Grid (G)`, `Save (Ctrl+S)`
     - **`▶ Run (F5)`** — salva la mappa ed esegue il comando esterno configurato (*Run Command*, es. `./gradlew lwjgl3:run` o eseguibile del gioco dell'utente).

4. **Inspector Contestuale Fluttuante + Status Pill (In basso a destra)**:
   - Quando selezioni un prop, un'entità o un collider, compare una scheda compatta e chiudibile con nome/tipo, `X`/`Y` (e `W`/`H`), flag `Solid Collision`, proprietà custom chiave-valore ed elimina (`Del`).
   - Sotto l'Inspector resta sempre visibile la piccola *Status Pill* (`Tile (X, Y) | Zoom % | Collisions: ON/OFF | FPS`).

---

## 3. Funzionalità Standalone (Roadmap di Sviluppo)

### Fase 1 — Migrazione & Pulizia Base Editor
- [x] Portare in `LibGdxLevelEditor` i componenti core agnostici (`LevelData`, `LevelLoader`, `LevelRenderer`, `ImGuiTheme`, `EditorIcons`, `QaCaptureHelper`, `LevelEditorScreen`) rimuovendo ogni dipendenza da `NewRPG` (`GameScreen`, `Player`, `Slime`, `Cute_Fantasy_Free`).
- [x] Configurare `lwjgl3/build.gradle` con `imgui-java` e task `run` / `construo` per distribuzione standalone.

### Fase 2 — Importatore Dinamico Asset & Project Workspace
- [x] **`ProjectConfig` (`project.editor.json`)**: memorizza i tileset importati (`path`, `tileWidth`, `tileHeight`), i prop (`path`, `collider`), gli Entity Template e il `runCommand` opzionale.
- [x] **File Picker nativo (`TinyFileDialogs` LWJGL3)**: importare qualsiasi `.png` dal disco come **Tileset** (slicing automatico in griglia `16x16`, `32x32`, ecc.) o come **Prop** (con editor rettangolo collider).

### Fase 3 — Layer Dinamici & Entity Template
- [x] Layer dinamici creabili, rinominabili, riordinabili ed eliminabili (`Tile Layer`, `Prop Layer`, `Collision Layer`, `Entity Layer`).
- [x] **Entity Templates** configurabili dall'utente (nome, icona/colore, proprietà custom chiave-valore modificabili nell'Inspector).

### Fase 4 — Strumenti Avanzati, Play Test Esterno & Distribuzione
- [x] **Run Command esterno (`F5`)**: salva il JSON ed esegue il comando configurato per testare subito la mappa nel gioco target.
- [x] **Runtime Helper Java (`LevelRuntimeHelper`)**: classe leggera senza dipendenze da ImGui da copiare o importare in qualsiasi progetto LibGDX (incluso `NewRPG`).
- [x] **Build Standalone**: pacchettizzazione `.jar` / `.exe` / `.app` avviabile con doppio click.

---

## 4. Architettura del Repository

- **`core/`** (`com.github.paolo9688.libgdxleveleditor`):
  - `model/` — `LevelData`, `ProjectConfig`, `AssetCatalog`
  - `io/` — `LevelLoader`, `ProjectLoader` (JSON nativo LibGDX)
  - `render/` — `LevelRenderer` (tile layers con frustum culling + prop Y-sorting)
- **`lwjgl3/`** (`com.github.paolo9688.libgdxleveleditor.lwjgl3`):
  - `editor/` — `LevelEditorScreen`, `ImGuiTheme`, `EditorIcons`, `FileDialogHelper`, `QaCaptureHelper`
