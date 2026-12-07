# NewRPG — Level Editor (Specifica Tecnica & Funzionale)

Questo documento definisce l'architettura, il layout **Minimal Canvas (Versione Finale)** e l'elenco delle funzionalità minime indispensabili (MVP) per il Level Editor integrato di **NewRPG**, sviluppato in **LibGDX + Dear ImGui**.

---

## 1. Obiettivo e Filosofia

Creare un editor di livelli **su misura per NewRPG**, nativamente integrato nel progetto LibGDX, che sia:
- **Immediato e intuitivo**: niente menu annidati o configurazioni complesse in stile Tiled.
- **Massimo spazio alla mappa (Viewport-First)**: ~78% della finestra dedicato al canvas di gioco, senza colonne laterali superflue.
- **Nativo per il gioco**: usa gli stessi asset (`Cute_Fantasy_Free`), la stessa risoluzione/proporzione pixel-art, lo stesso renderer e la stessa fisica **Box2D** di `GameScreen`, con **Play Test istantaneo (`F5`)**.

---

## 2. Layout UI — "Final Minimal Canvas"

Per mantenere la pulizia e l'ampiezza della versione *Minimal Canvas* senza rinunciare a nessuna informazione della versione *Studio*, l'interfaccia combina 4 elementi leggeri in **Dear ImGui** (tema dark charcoal `#18181B` con accenti ambra/oro `#E5A93C`):

1. **Menu Bar ultra-sottile in cima (24 px, `ImGui.beginMainMenuBar`)**:
   - Integra tutte le voci di gestione senza rubare spazio verticale alla mappa:
     - **File**: `New Map`, `Open...`, `Save (Ctrl+S)`, `Save As...`
     - **Edit**: `Undo (Ctrl+Z)`, `Redo (Ctrl+Y)`
     - **Map**: `Resize Map`, `Clear Active Layer`
     - **View**: `Grid (G)`, `Show Collisions (C)`, `Reset Zoom`
   - Mostra il nome del file corrente (es. `livello_1.json *` se ci sono modifiche non salvate).

2. **Pannello Sinistro Unico (~22% larghezza)**:
   - **Sezione `Layers`**: lista compatta dei layer con selezione attiva e icona occhio per mostrare/nascondere ciascun layer.
   - **Sezione `Palette`**: tab `[Tiles] [Props] [Entities]` con anteprime grandi e nitide (filtro `Nearest`) caricate direttamente da `assets/Cute_Fantasy_Free/`.

3. **Toolbar Fluttuante in Alto al Centro (Pill Bar sopra la mappa)**:
   - Strumenti rapidi sempre a portata di mano con icone chiare e tooltip con shortcut:
     - `Brush (B)` — Pennello tile
     - `Fill (F)` — Secchiello riempimento area
     - `Eraser (E)` — Gomma
     - `Select (V)` — Selezione e spostamento oggetti/entità/collisioni
     - `Collision (X)` — Disegno rettangoli Box2D
     - `Grid` — Mostra/nascondi griglia
     - `Save` — Salvataggio rapido
     - **`▶ Play (F5)`** — Pulsante verde per testare subito il livello in gioco

4. **Inspector Contestuale Fluttuante + Status Pill (In basso a destra)**:
   - **Nessuna colonna destra fissa**: mentre dipingi i tile, in basso a destra vedi solo la piccola *Status Pill* (`Tile (18, 12) | Zoom 200% | Collisions: ON | 60 FPS`).
   - **Quando selezioni un oggetto, un'entità o una collisione** (con `Select` o appena piazzato), sopra la status pill compare una **scheda Inspector compatta e chiudibile** con:
     - Nome / tipo elemento (es. `Blue-Roof House`, `Slime Spawn`, `Box2D Collider`)
     - Coordinate `X` / `Y` (e `W` / `H` per i rettangoli di collisione)
     - Flag `Solid Collision` (attiva/disattiva la collisione automatica Box2D)
     - Pulsante rapido `Delete`

---

## 3. Funzionalità Minime Indispensabili (MVP)

### 3.1 Gestione File e Mappa
- [ ] **Nuova Mappa**: scelta di larghezza e altezza in tile (es. `40x40`, tile da `16x16` px).
- [ ] **Salvataggio / Caricamento JSON**: salvataggio diretto in `assets/Maps/<nome>.json` tramite `com.badlogic.gdx.utils.Json` (zero dipendenze esterne, formato leggibile e versionabile su Git).
- [ ] **Indicatore modifiche non salvate**: asterisco `*` nella barra in alto per evitare di perdere lavoro.

### 3.2 Navigazione del Canvas
- [ ] **Pan fluido**: trascinamento con tasto centrale del mouse (o tasto destro / `Spazio + click sinistro`).
- [ ] **Zoom fluido**: rotella del mouse con step puliti pixel-art (es. `100%`, `200%`, `300%`, `400%`).
- [ ] **Griglia pixel-art**: overlay semi-trasparente 16×16 attivabile/disattivabile.
- [ ] **Anteprima cursore (Ghost Preview)**: mostra in trasparenza il tile, l'albero o lo Slime che stai per piazzare prima di cliccare.

### 3.3 Sistema di Layer
Cinque layer fissi, chiari e pensati apposta per un RPG 2D top-down:
1. **`Ground`**: terreno base (erba, terra battuta, sabbia, campi).
2. **`Paths & Water`**: sentieri, laghetti, ponti, scogliere.
3. **`Props (Y-Sort)`**: decorazioni e strutture (`Oak_Tree`, `Oak_Tree_Small`, `House_1_Wood_Base_Blue`, `Chest`, `Fences`, ecc.) ordinate automaticamente per coordinata Y così il Player passa davanti o dietro in modo realistico.
4. **`Collisions`**: rettangoli statici **Box2D** visualizzati come wireframe rosso/arancio trasparente.
5. **`Entities`**: punti di spawn del `Player` (unico) e dei nemici (`Slime`, in futuro `Skeleton`).

### 3.4 Strumenti di Editing
- [ ] **Brush (Pennello)**: click singolo o trascinamento continuo per disegnare tile sui layer `Ground` / `Paths & Water`.
- [ ] **Fill (Secchiello)**: flood-fill di aree contigue dello stesso tile (comodissimo per riempire prati o laghi in un click).
- [ ] **Eraser (Gomma)**: cancella tile dal layer attivo oppure rimuove prop/entità/collisioni cliccandoci sopra.
- [ ] **Select (Selettore)**: seleziona un prop, un'entità o un collider per spostarlo col mouse o modificarne le proprietà nell'**Inspector contestuale**.
- [ ] **Collision Box**: click e trascinamento per disegnare rettangoli di collisione Box2D (agganciabili alla griglia o liberi).
- [ ] **Undo / Redo (`Ctrl+Z` / `Ctrl+Y`)**: cronologia delle ultime azioni (almeno 30-50 step).

### 3.5 Integrazione Diretta con NewRPG
- [ ] **`LevelData` + `LevelLoader` + `LevelRenderer` condivisi**: una sola pipeline di caricamento e disegno usata sia dall'Editor sia da `GameScreen`.
- [ ] **Collisioni Box2D automatiche**: al caricamento in gioco, i rettangoli del layer `Collisions` (e le basi solide dei prop come case e tronchi d'albero) generano automaticamente i `StaticBody` tramite `BodyHelperService`.
- [ ] **Play Test Istantaneo (`F5` / tasto `▶ Play`)**:
  - Salva lo stato temporaneo della mappa in memoria (o su file), passa a `GameScreen` con il Player, gli Slime, la fisica Box2D e tutti gli shader attivi.
  - Premendo nuovamente `F5` (o `ESC` dal Play Test) si torna istantaneamente all'editor esattamente dove ci si era fermati.

---

## 4. Formato Dati Mappa (`LevelData.json`)

Struttura prevista del file JSON salvato in `assets/Maps/`:

```json
{
  "name": "livello_1",
  "width": 40,
  "height": 40,
  "tileSize": 16,
  "layers": {
    "ground": [ /* array width*height di ID tile (es. "grass_middle") */ ],
    "paths":  [ /* array width*height di ID tile o null */ ]
  },
  "props": [
    { "type": "oak_tree", "x": 128, "y": 240, "solid": true },
    { "type": "house_blue", "x": 320, "y": 256, "solid": true },
    { "type": "chest", "x": 288, "y": 224, "solid": true }
  ],
  "collisions": [
    { "x": 64, "y": 112, "w": 80, "h": 64 }
  ],
  "entities": [
    { "type": "player_spawn", "x": 210, "y": 180 },
    { "type": "slime_green", "x": 360, "y": 140 }
  ]
}
```

---

## 5. Architettura nel Repository

- **`core/`**:
  - `level/LevelData.java` — modello dati serializzabile in JSON.
  - `level/LevelLoader.java` — carica/salva JSON e costruisce i corpi Box2D + entità.
  - `level/LevelRenderer.java` — disegna layer tile e prop con Y-Sorting (condiviso tra gioco ed editor).
  - `level/AssetRegistry.java` — registra e indicizza i tile/prop di `Cute_Fantasy_Free`.
- **`lwjgl3/` (Desktop-only, dove gira `imgui-java`)**:
  - `editor/LevelEditorScreen.java` — schermata editor completa con Dear ImGui, toolbar, palette, inspector contestuale e switch `Play Test (F5)`.

---

## 6. Idee Post-MVP (Espansioni Future)
Funzionalità non necessarie per la v1, ma facili da aggiungere in seguito grazie al formato JSON:
- **Auto-tiling** per sentieri, acqua e scogliere (bordi automatici quando disegni).
- **Portali / Zone di transizione** tra mappe diverse (es. uscita villaggio → foresta).
- **Trigger eventi / NPC** con proprietà custom nell'Inspector (es. dialogo, loot della cassa).
- **Copia/Incolla di selezioni** e pennelli multi-tile (es. timbro per gruppi di alberi).

---

## 7. Riferimento Visivo Finale

Il mockup della versione finale da sviluppare è disponibile in:
- `docs/editor_mockups/mockup_3_final_minimal_canvas.jpg`

---

## 8. Evoluzione Standalone & Open Source (Fuori da NewRPG)

### 8.1 Stato Attuale (Integrazione Verticale)
Attualmente il Level Editor è progettato **su misura per NewRPG**. Questo garantisce la massima velocità di sviluppo e l'integrazione nativa con il gioco, ma lega l'editor al repository per tre motivi:
1. **`AssetRegistry` cablato**: i percorsi delle texture (`Cute_Fantasy_Free/...`) e i relativi collider sono definiti nel codice Java.
2. **Layer ed Entità fissi**: i 5 layer (`Ground`, `Paths & Water`, `Props`, `Collisions`, `Entities`) e le entità (`player_spawn`, `slime_green`) rispecchiano le classi di NewRPG.
3. **Play Test accoppiato**: `LevelEditorApp` avvia direttamente `GameScreen` alla pressione di `F5`.

Tuttavia, tutta l'infrastruttura grafica e interattiva (canvas con zoom/pan sul cursore, griglia, flood-fill, Undo/Redo, selettore, inspector contestuale e tema Dear ImGui) è già **agnostica rispetto al gameplay** e può essere facilmente estratta.

### 8.2 Passi per Trasformarlo in un'Applicazione Standalone Open Source

1. **Separazione del Repository / Modulo Indipendente**
   - Estrarre `LevelData`, `LevelLoader`, `LevelRenderer` e il package `editor/` in un progetto Gradle autonomo (es. `MinimalTileStudio`), senza dipendenze da `GameScreen`, `Player` o `Slime`.
   - Mantenere `LevelData` + `LevelLoader` in un modulo leggero (o singolo file Java) facilmente copiabile o importabile come dipendenza Maven/JitPack in qualsiasi progetto LibGDX.

2. **Importatore Dinamico di Tileset e Sprite (al posto di `AssetRegistry` fisso)**
   - Sostituire la registrazione hardcoded con un **Project/Workspace Config** salvato in JSON (es. `project.editor.json`) che memorizza i percorsi dei tileset importati.
   - Aggiungere un **File Picker nativo** (es. tramite `TinyFileDialogs` già incluso in LWJGL3) per importare qualsiasi immagine `.png` dal disco, scegliendo da UI la dimensione della griglia (`16x16`, `32x32`, ecc.) o l'intero sprite per i Prop.
   - Permettere di configurare il **collider di default** dei Prop (rettangolo X/Y/W/H) direttamente da UI.

3. **Layer Dinamici e Tipi di Entità Personalizzabili**
   - Sostituire l'enum `Layer` fisso con una lista dinamica di layer creabili, rinominabili, riordinabili ed eliminabili dall'utente (scegliendo il tipo: `Tile Layer`, `Prop Layer`, `Collision Layer`, `Entity Layer`).
   - Permettere di definire **Entity Template** personalizzati (nome, colore/icona, e proprietà custom chiave-valore modificabili nell'Inspector, es. `hp`, `speed`, `dialogId`).

4. **Esportazione Multi-Formato (JSON Universale + Runtime Helper)**
   - Definire uno schema JSON pulito e documentato, indipendente dal linguaggio/engine (utilizzabile in LibGDX, Godot, Love2D, Phaser, ecc.).
   - Aggiungere un pannello *"Export"* opzionale per esportare anche in formato semplificato (es. CSV per i tile o JSON compatto).

5. **Play Test Disaccoppiato (Comando Esterno Configurabile)**
   - In un editor standalone non esiste un `GameScreen` interno: sostituire `startPlayTest()` con un campo configurabile **"Run Command"** (es. `./gradlew lwjgl3:run` oppure il percorso di un `.exe` esterno) che salva il JSON e lancia il gioco dell'utente con `F5`.

6. **Distribuzione Desktop Standalone (`.jar` / `.exe` / `.app`)**
   - Configurare **Construo** (già presente in `lwjgl3/build.gradle`) o `jpackage` per generare eseguibili nativi avviabili con doppio click su Windows, macOS e Linux senza richiedere Gradle o JDK installati all'utente finale.
   - Pubblicare il progetto su GitHub con licenza open-source (es. MIT o Apache 2.0), includendo uno screenshot reale, la documentazione del formato JSON e un esempio di `LevelLoader` per LibGDX.
