package com.github.paolo9688.libgdxleveleditor.lwjgl3.editor;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.github.paolo9688.libgdxleveleditor.io.LevelLoader;
import com.github.paolo9688.libgdxleveleditor.io.ProjectLoader;
import com.github.paolo9688.libgdxleveleditor.model.AssetCatalog;
import com.github.paolo9688.libgdxleveleditor.model.LevelData;
import com.github.paolo9688.libgdxleveleditor.model.ProjectConfig;
import com.github.paolo9688.libgdxleveleditor.render.LevelRenderer;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiTreeNodeFlags;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImBoolean;
import imgui.type.ImFloat;
import imgui.type.ImInt;
import imgui.type.ImString;

import java.io.File;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Schermata principale di LibGdxLevelEditor (Minimal Canvas + Dear ImGui).
 * Totalmente standalone e agnostica rispetto a qualsiasi gioco specifico.
 */
public class LevelEditorScreen extends ScreenAdapter implements QaCaptureHelper.EditorActions {

    public enum Layer {
        GROUND("Ground"),
        PATHS("Paths & Water"),
        PROPS("Props (Y-Sort)"),
        COLLISIONS("Collisions"),
        ENTITIES("Entities");

        public final String label;
        Layer(String label) { this.label = label; }
    }

    public enum Tool {
        BRUSH("Brush", "B"),
        FILL("Fill", "F"),
        ERASER("Eraser", "E"),
        SELECT("Select", "V"),
        COLLISION("Collision", "X");

        public final String label;
        public final String shortcut;
        Tool(String label, String shortcut) {
            this.label = label;
            this.shortcut = shortcut;
        }
    }

    private enum SelectionKind { NONE, PROP, ENTITY, COLLISION }

    private static final float SIDEBAR_WIDTH = 270f;
    private static final float MENU_BAR_HEIGHT = 24f;
    private static final int MAX_UNDO = 40;

    private final LevelEditorApp app;
    private final OrthographicCamera camera;
    private final SpriteBatch batch;
    private final ShapeRenderer shapeRenderer;
    private final AssetCatalog catalog;
    private final LevelRenderer levelRenderer;
    private final AssetImportModals assetModals;

    private ProjectConfig projectConfig = new ProjectConfig("Starter Workspace");
    private FileHandle projectFile = null;
    private LevelData level;
    private String currentFilePath = LevelLoader.DEFAULT_LEVEL_PATH;
    private boolean dirty = false;

    private Layer activeLayer = Layer.GROUND;
    private Tool activeTool = Tool.BRUSH;
    private final boolean[] layerVisible = { true, true, true, true, true };
    private boolean showGrid = true;
    private boolean snapToGrid = true;

    private String selectedTileId = "grass";
    private String selectedPropId = "tree";
    private String selectedEntityId = "player_spawn";
    private int activePaletteTab = 0; // 0=Tiles, 1=Props, 2=Entities

    private SelectionKind selectionKind = SelectionKind.NONE;
    private int selectedIndex = -1;
    private boolean inspectorOpen = true;
    private boolean draggingSelection = false;
    private float dragOffsetX = 0f;
    private float dragOffsetY = 0f;

    private boolean drawingCollision = false;
    private float collisionStartX = 0f;
    private float collisionStartY = 0f;

    private boolean panning = false;
    private float lastPanScreenX = 0f;
    private float lastPanScreenY = 0f;
    private final Vector3 mouseWorld = new Vector3();
    private int hoverTileX = 0;
    private int hoverTileY = 0;

    private final Deque<LevelData> undoStack = new ArrayDeque<>();
    private final Deque<LevelData> redoStack = new ArrayDeque<>();
    private boolean strokeSnapshotTaken = false;

    private boolean showNewMapPopup = false;
    private boolean showOpenMapPopup = false;
    private boolean showSaveAsPopup = false;
    private boolean showResizePopup = false;
    private final ImString modalNameInput = new ImString("level_1", 64);
    private final ImInt modalWidthInput = new ImInt(40);
    private final ImInt modalHeightInput = new ImInt(30);
    private String statusToast = "";
    private float statusToastTimer = 0f;

    private final ImFloat inspX = new ImFloat();
    private final ImFloat inspY = new ImFloat();
    private final ImFloat inspW = new ImFloat();
    private final ImFloat inspH = new ImFloat();
    private final ImBoolean inspSolid = new ImBoolean();

    public LevelEditorScreen(LevelEditorApp app) {
        this.app = app;
        this.camera = new OrthographicCamera();
        this.batch = new SpriteBatch();
        this.shapeRenderer = new ShapeRenderer();
        this.catalog = new AssetCatalog();
        this.levelRenderer = new LevelRenderer(catalog);
        this.assetModals = new AssetImportModals(new AssetImportModals.Callbacks() {
            @Override public ProjectConfig getProjectConfig() { return projectConfig; }
            @Override public FileHandle getProjectDir() { return getProjectDirectory(); }
            @Override public AssetCatalog getCatalog() { return catalog; }

            @Override
            public void onTilesetImported(String firstTileId, int count, String name) {
                if (firstTileId != null) selectedTileId = firstTileId;
                activePaletteTab = 0;
                if (activeLayer != Layer.GROUND && activeLayer != Layer.PATHS) activeLayer = Layer.GROUND;
                activeTool = Tool.BRUSH;
                saveProjectIfBound();
                showToast("Importati " + count + " tile da " + name);
            }

            @Override
            public void onPropImported(String propId, String name) {
                selectedPropId = propId;
                activePaletteTab = 1;
                activeLayer = Layer.PROPS;
                activeTool = Tool.BRUSH;
                saveProjectIfBound();
                showToast("Importato prop: " + name);
            }

            @Override
            public void onProjectConfigChanged(boolean reloadCatalog, String toastMessage) {
                if (reloadCatalog) {
                    catalog.reloadFromProject(projectConfig, getProjectDirectory());
                    ensureValidPaletteSelections();
                }
                saveProjectIfBound();
                if (toastMessage != null && !toastMessage.isEmpty()) showToast(toastMessage);
            }
        });

        this.level = LevelLoader.loadDefaultOrCreate();
        resetCameraToMapCenter();
    }

    private void resetCameraToMapCenter() {
        camera.setToOrtho(false, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        camera.zoom = 0.5f;
        camera.position.set(
            level.getPixelWidth() / 2f - (SIDEBAR_WIDTH * camera.zoom) / 2f,
            level.getPixelHeight() / 2f,
            0f
        );
        camera.update();
    }

    @Override
    public void show() {
        Gdx.input.setCursorCatched(false);
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    @Override
    public void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        camera.viewportWidth = width;
        camera.viewportHeight = height;
        camera.update();
    }

    @Override
    public void render(float delta) {
        if (statusToastTimer > 0f) {
            statusToastTimer = Math.max(0f, statusToastTimer - delta);
        }

        Gdx.gl.glViewport(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        Gdx.gl.glClearColor(0.08f, 0.08f, 0.10f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        app.beginImGuiFrame();

        buildMenuBar();
        buildLeftSidebar();
        buildFloatingTopToolbar();
        buildFloatingInspector();
        buildBottomRightStatusPill();
        buildModals();

        handleGlobalShortcuts();
        handleCanvasInput();

        camera.update();
        renderWorldCanvas();

        app.endImGuiFrame();
        app.stepQaAfterFrame();
    }

    // =========================================================================
    // RENDERING CANVAS 2D
    // =========================================================================

    private void renderWorldCanvas() {
        shapeRenderer.setProjectionMatrix(camera.combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0.12f, 0.14f, 0.13f, 1f);
        shapeRenderer.rect(0, 0, level.getPixelWidth(), level.getPixelHeight());
        shapeRenderer.end();

        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        levelRenderer.renderTileLayers(batch, level, camera,
            layerVisible[Layer.GROUND.ordinal()],
            layerVisible[Layer.PATHS.ordinal()]);

        if (layerVisible[Layer.PROPS.ordinal()]) {
            levelRenderer.renderPropsSorted(batch, level);
        }
        if (layerVisible[Layer.ENTITIES.ordinal()]) {
            renderEntities();
        }
        renderGhostPreview();
        batch.end();

        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        renderGridAndBounds();
        if (layerVisible[Layer.COLLISIONS.ordinal()]) {
            renderCollisionsOverlay();
        }
        renderSelectionOverlay();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    private void renderEntities() {
        for (int i = 0; i < level.entities.size; i++) {
            LevelData.EntitySpawn e = level.entities.get(i);
            AssetCatalog.EntityDef def = catalog.getEntity(e.type);
            if (def != null) {
                batch.draw(def.icon, e.x - def.drawWidth / 2f, e.y - def.drawHeight / 2f, def.drawWidth, def.drawHeight);
            }
        }
    }

    private void renderGhostPreview() {
        if (ImGui.getIO().getWantCaptureMouse() || panning || activeTool != Tool.BRUSH) return;

        float oldColor = batch.getPackedColor();
        batch.setColor(1f, 1f, 1f, 0.55f);

        int ts = level.tileSize;
        if (activeLayer == Layer.GROUND || activeLayer == Layer.PATHS) {
            if (level.inBounds(hoverTileX, hoverTileY)) {
                AssetCatalog.TileDef tile = catalog.getTile(selectedTileId);
                if (tile != null) batch.draw(tile.region, hoverTileX * ts, hoverTileY * ts, ts, ts);
            }
        } else if (activeLayer == Layer.PROPS) {
            AssetCatalog.PropDef prop = catalog.getProp(selectedPropId);
            if (prop != null) {
                float px = getPlacementCoord(mouseWorld.x - prop.width / 2f);
                float py = getPlacementCoord(mouseWorld.y - prop.height / 2f);
                batch.draw(prop.region, px, py, prop.width, prop.height);
            }
        } else if (activeLayer == Layer.ENTITIES) {
            AssetCatalog.EntityDef ent = catalog.getEntity(selectedEntityId);
            if (ent != null) {
                float ex = getPlacementCoord(mouseWorld.x);
                float ey = getPlacementCoord(mouseWorld.y);
                batch.draw(ent.icon, ex - ent.drawWidth / 2f, ey - ent.drawHeight / 2f, ent.drawWidth, ent.drawHeight);
            }
        }

        batch.setPackedColor(oldColor);
    }

    private void renderGridAndBounds() {
        shapeRenderer.setProjectionMatrix(camera.combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);

        int ts = level.tileSize;
        float mapW = level.getPixelWidth();
        float mapH = level.getPixelHeight();

        if (showGrid) {
            shapeRenderer.setColor(1f, 1f, 1f, 0.12f);
            for (int x = 0; x <= level.width; x++) shapeRenderer.line(x * ts, 0, x * ts, mapH);
            for (int y = 0; y <= level.height; y++) shapeRenderer.line(0, y * ts, mapW, y * ts);
        }

        shapeRenderer.setColor(0.90f, 0.66f, 0.24f, 0.70f);
        shapeRenderer.rect(0, 0, mapW, mapH);

        if (!ImGui.getIO().getWantCaptureMouse() && level.inBounds(hoverTileX, hoverTileY)
            && (activeLayer == Layer.GROUND || activeLayer == Layer.PATHS)
            && (activeTool == Tool.BRUSH || activeTool == Tool.FILL || activeTool == Tool.ERASER)) {
            shapeRenderer.setColor(activeTool == Tool.ERASER ? Color.SALMON : Color.GOLD);
            shapeRenderer.rect(hoverTileX * ts, hoverTileY * ts, ts, ts);
        }
        shapeRenderer.end();
    }

    private void renderCollisionsOverlay() {
        shapeRenderer.setProjectionMatrix(camera.combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0.92f, 0.22f, 0.22f, 0.24f);

        for (int i = 0; i < level.collisions.size; i++) {
            LevelData.CollisionBox c = level.collisions.get(i);
            shapeRenderer.rect(c.x, c.y, c.w, c.h);
        }
        for (int i = 0; i < level.props.size; i++) {
            LevelData.PropPlacement p = level.props.get(i);
            if (!p.solid) continue;
            AssetCatalog.PropDef def = catalog.getProp(p.type);
            if (def != null && def.colliderWidth > 0 && def.colliderHeight > 0) {
                shapeRenderer.rect(p.x + def.colliderOffsetX, p.y + def.colliderOffsetY, def.colliderWidth, def.colliderHeight);
            }
        }
        if (drawingCollision) {
            float rx = Math.min(collisionStartX, getPlacementCoord(mouseWorld.x));
            float ry = Math.min(collisionStartY, getPlacementCoord(mouseWorld.y));
            float rw = Math.abs(getPlacementCoord(mouseWorld.x) - collisionStartX);
            float rh = Math.abs(getPlacementCoord(mouseWorld.y) - collisionStartY);
            shapeRenderer.setColor(1.0f, 0.45f, 0.20f, 0.35f);
            shapeRenderer.rect(rx, ry, rw, rh);
        }
        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(0.98f, 0.30f, 0.26f, 0.85f);
        for (int i = 0; i < level.collisions.size; i++) {
            LevelData.CollisionBox c = level.collisions.get(i);
            shapeRenderer.rect(c.x, c.y, c.w, c.h);
        }
        shapeRenderer.setColor(0.98f, 0.55f, 0.25f, 0.65f);
        for (int i = 0; i < level.props.size; i++) {
            LevelData.PropPlacement p = level.props.get(i);
            if (!p.solid) continue;
            AssetCatalog.PropDef def = catalog.getProp(p.type);
            if (def != null && def.colliderWidth > 0 && def.colliderHeight > 0) {
                shapeRenderer.rect(p.x + def.colliderOffsetX, p.y + def.colliderOffsetY, def.colliderWidth, def.colliderHeight);
            }
        }
        shapeRenderer.end();
    }

    private void renderSelectionOverlay() {
        if (selectionKind == SelectionKind.NONE || selectedIndex < 0) return;

        shapeRenderer.setProjectionMatrix(camera.combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(0.95f, 0.72f, 0.25f, 1.0f);

        if (selectionKind == SelectionKind.PROP && selectedIndex < level.props.size) {
            LevelData.PropPlacement p = level.props.get(selectedIndex);
            AssetCatalog.PropDef def = catalog.getProp(p.type);
            if (def != null) shapeRenderer.rect(p.x - 1, p.y - 1, def.width + 2, def.height + 2);
        } else if (selectionKind == SelectionKind.ENTITY && selectedIndex < level.entities.size) {
            LevelData.EntitySpawn e = level.entities.get(selectedIndex);
            AssetCatalog.EntityDef def = catalog.getEntity(e.type);
            float w = def != null ? def.drawWidth : 20f;
            float h = def != null ? def.drawHeight : 20f;
            shapeRenderer.rect(e.x - w / 2f - 1, e.y - h / 2f - 1, w + 2, h + 2);
        } else if (selectionKind == SelectionKind.COLLISION && selectedIndex < level.collisions.size) {
            LevelData.CollisionBox c = level.collisions.get(selectedIndex);
            shapeRenderer.rect(c.x - 1, c.y - 1, c.w + 2, c.h + 2);
        }
        shapeRenderer.end();
    }

    // =========================================================================
    // INPUT CANVAS & SHORTCUTS
    // =========================================================================

    private void handleGlobalShortcuts() {
        if (ImGui.getIO().getWantCaptureKeyboard()) return;
        boolean ctrl = Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT) || Gdx.input.isKeyPressed(Input.Keys.CONTROL_RIGHT);

        if (Gdx.input.isKeyJustPressed(Input.Keys.F5)) {
            triggerExternalRun();
            return;
        }
        if (ctrl && Gdx.input.isKeyJustPressed(Input.Keys.S)) { saveCurrentLevel(); return; }
        if (ctrl && Gdx.input.isKeyJustPressed(Input.Keys.Z)) { undo(); return; }
        if (ctrl && Gdx.input.isKeyJustPressed(Input.Keys.Y)) { redo(); return; }

        if (!ctrl) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.B)) activeTool = Tool.BRUSH;
            else if (Gdx.input.isKeyJustPressed(Input.Keys.F)) activeTool = Tool.FILL;
            else if (Gdx.input.isKeyJustPressed(Input.Keys.E)) activeTool = Tool.ERASER;
            else if (Gdx.input.isKeyJustPressed(Input.Keys.V)) activeTool = Tool.SELECT;
            else if (Gdx.input.isKeyJustPressed(Input.Keys.X)) {
                activeTool = Tool.COLLISION;
                activeLayer = Layer.COLLISIONS;
            } else if (Gdx.input.isKeyJustPressed(Input.Keys.G)) {
                showGrid = !showGrid;
            } else if (Gdx.input.isKeyJustPressed(Input.Keys.C)) {
                layerVisible[Layer.COLLISIONS.ordinal()] = !layerVisible[Layer.COLLISIONS.ordinal()];
            } else if (Gdx.input.isKeyJustPressed(Input.Keys.FORWARD_DEL) || Gdx.input.isKeyJustPressed(Input.Keys.DEL)) {
                deleteCurrentSelection();
            }
        }
    }

    private void handleCanvasInput() {
        mouseWorld.set(Gdx.input.getX(), Gdx.input.getY(), 0f);
        camera.unproject(mouseWorld);
        hoverTileX = (int) Math.floor(mouseWorld.x / level.tileSize);
        hoverTileY = (int) Math.floor(mouseWorld.y / level.tileSize);

        if (ImGui.getIO().getWantCaptureMouse()) {
            panning = false;
            strokeSnapshotTaken = false;
            return;
        }

        float wheel = ImGui.getIO().getMouseWheel();
        if (Math.abs(wheel) > 0.01f) {
            float prevZoom = camera.zoom;
            float factor = wheel > 0 ? 0.85f : 1.15f;
            camera.zoom = MathUtils.clamp(camera.zoom * factor, 0.15f, 2.5f);
            float zoomDelta = prevZoom - camera.zoom;
            camera.position.x += (mouseWorld.x - camera.position.x) * (zoomDelta / prevZoom);
            camera.position.y += (mouseWorld.y - camera.position.y) * (zoomDelta / prevZoom);
        }

        boolean panButton = Gdx.input.isButtonPressed(Input.Buttons.RIGHT)
            || Gdx.input.isButtonPressed(Input.Buttons.MIDDLE)
            || (Gdx.input.isKeyPressed(Input.Keys.SPACE) && Gdx.input.isButtonPressed(Input.Buttons.LEFT));

        if (panButton) {
            if (!panning) {
                panning = true;
                lastPanScreenX = Gdx.input.getX();
                lastPanScreenY = Gdx.input.getY();
            } else {
                float dx = (Gdx.input.getX() - lastPanScreenX) * camera.zoom;
                float dy = (Gdx.input.getY() - lastPanScreenY) * camera.zoom;
                camera.position.x -= dx;
                camera.position.y += dy;
                lastPanScreenX = Gdx.input.getX();
                lastPanScreenY = Gdx.input.getY();
            }
            return;
        } else {
            panning = false;
        }

        boolean leftPressed = Gdx.input.isButtonPressed(Input.Buttons.LEFT);
        boolean leftJustPressed = Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);

        if (!leftPressed) {
            if (drawingCollision) finishCollisionDraw();
            draggingSelection = false;
            strokeSnapshotTaken = false;
            return;
        }

        switch (activeTool) {
            case BRUSH:     handleBrushAction(leftJustPressed); break;
            case FILL:      if (leftJustPressed) handleFillAction(); break;
            case ERASER:    handleEraserAction(leftJustPressed); break;
            case SELECT:    handleSelectAction(leftJustPressed); break;
            case COLLISION:
                if (leftJustPressed) {
                    drawingCollision = true;
                    collisionStartX = getPlacementCoord(mouseWorld.x);
                    collisionStartY = getPlacementCoord(mouseWorld.y);
                }
                break;
        }
    }

    private float getPlacementCoord(float raw) {
        boolean freeMove = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
        if (!snapToGrid || freeMove) return Math.round(raw);
        return Math.round(raw / level.tileSize) * level.tileSize;
    }

    private void handleBrushAction(boolean justPressed) {
        if (activeLayer == Layer.GROUND || activeLayer == Layer.PATHS) {
            if (!level.inBounds(hoverTileX, hoverTileY)) return;
            String current = (activeLayer == Layer.GROUND)
                ? level.getGroundTile(hoverTileX, hoverTileY)
                : level.getPathTile(hoverTileX, hoverTileY);
            if (selectedTileId != null && selectedTileId.equals(current)) return;

            if (!strokeSnapshotTaken) {
                pushUndoSnapshot();
                strokeSnapshotTaken = true;
            }
            if (activeLayer == Layer.GROUND) level.setGroundTile(hoverTileX, hoverTileY, selectedTileId);
            else level.setPathTile(hoverTileX, hoverTileY, selectedTileId);
            dirty = true;
        } else if (activeLayer == Layer.PROPS && justPressed) {
            AssetCatalog.PropDef def = catalog.getProp(selectedPropId);
            if (def == null) return;
            pushUndoSnapshot();
            float px = getPlacementCoord(mouseWorld.x - def.width / 2f);
            float py = getPlacementCoord(mouseWorld.y - def.height / 2f);
            boolean defaultSolid = def.colliderWidth > 0 && def.colliderHeight > 0;
            level.props.add(new LevelData.PropPlacement(def.id, px, py, defaultSolid));
            selectItem(SelectionKind.PROP, level.props.size - 1);
            dirty = true;
        } else if (activeLayer == Layer.ENTITIES && justPressed) {
            AssetCatalog.EntityDef def = catalog.getEntity(selectedEntityId);
            if (def == null) return;
            pushUndoSnapshot();
            float ex = getPlacementCoord(mouseWorld.x);
            float ey = getPlacementCoord(mouseWorld.y);
            if ("player_spawn".equals(def.id)) {
                for (int i = 0; i < level.entities.size; i++) {
                    if ("player_spawn".equals(level.entities.get(i).type)) {
                        level.entities.get(i).x = ex;
                        level.entities.get(i).y = ey;
                        selectItem(SelectionKind.ENTITY, i);
                        dirty = true;
                        return;
                    }
                }
            }
            level.entities.add(new LevelData.EntitySpawn(def.id, ex, ey));
            selectItem(SelectionKind.ENTITY, level.entities.size - 1);
            dirty = true;
        }
    }

    private void handleFillAction() {
        if (activeLayer != Layer.GROUND && activeLayer != Layer.PATHS) return;
        if (!level.inBounds(hoverTileX, hoverTileY)) return;

        String target = (activeLayer == Layer.GROUND)
            ? level.getGroundTile(hoverTileX, hoverTileY)
            : level.getPathTile(hoverTileX, hoverTileY);
        if ((target == null && selectedTileId == null) || (target != null && target.equals(selectedTileId))) return;

        pushUndoSnapshot();
        boolean[] visited = new boolean[level.width * level.height];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(hoverTileY * level.width + hoverTileX);
        visited[hoverTileY * level.width + hoverTileX] = true;

        while (!queue.isEmpty()) {
            int idx = queue.poll();
            int cx = idx % level.width;
            int cy = idx / level.width;
            if (activeLayer == Layer.GROUND) level.setGroundTile(cx, cy, selectedTileId);
            else level.setPathTile(cx, cy, selectedTileId);

            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : dirs) {
                int nx = cx + d[0], ny = cy + d[1];
                if (!level.inBounds(nx, ny)) continue;
                int nIdx = ny * level.width + nx;
                if (visited[nIdx]) continue;
                String nVal = (activeLayer == Layer.GROUND) ? level.getGroundTile(nx, ny) : level.getPathTile(nx, ny);
                if ((target == null && nVal == null) || (target != null && target.equals(nVal))) {
                    visited[nIdx] = true;
                    queue.add(nIdx);
                }
            }
        }
        dirty = true;
    }

    private void handleEraserAction(boolean justPressed) {
        if (activeLayer == Layer.GROUND || activeLayer == Layer.PATHS) {
            if (!level.inBounds(hoverTileX, hoverTileY)) return;
            String current = (activeLayer == Layer.GROUND)
                ? level.getGroundTile(hoverTileX, hoverTileY)
                : level.getPathTile(hoverTileX, hoverTileY);
            if (current == null) return;
            if (!strokeSnapshotTaken) {
                pushUndoSnapshot();
                strokeSnapshotTaken = true;
            }
            if (activeLayer == Layer.GROUND) level.setGroundTile(hoverTileX, hoverTileY, null);
            else level.setPathTile(hoverTileX, hoverTileY, null);
            dirty = true;
        } else if (justPressed && tryPickAtMouse(mouseWorld.x, mouseWorld.y)) {
            deleteCurrentSelection();
        }
    }

    private void handleSelectAction(boolean justPressed) {
        if (justPressed) {
            if (tryPickAtMouse(mouseWorld.x, mouseWorld.y)) {
                draggingSelection = true;
                strokeSnapshotTaken = false;
                if (selectionKind == SelectionKind.PROP) {
                    LevelData.PropPlacement p = level.props.get(selectedIndex);
                    dragOffsetX = mouseWorld.x - p.x;
                    dragOffsetY = mouseWorld.y - p.y;
                } else if (selectionKind == SelectionKind.ENTITY) {
                    LevelData.EntitySpawn e = level.entities.get(selectedIndex);
                    dragOffsetX = mouseWorld.x - e.x;
                    dragOffsetY = mouseWorld.y - e.y;
                } else if (selectionKind == SelectionKind.COLLISION) {
                    LevelData.CollisionBox c = level.collisions.get(selectedIndex);
                    dragOffsetX = mouseWorld.x - c.x;
                    dragOffsetY = mouseWorld.y - c.y;
                }
            } else {
                clearSelection();
            }
        } else if (draggingSelection && selectionKind != SelectionKind.NONE) {
            if (!strokeSnapshotTaken) {
                pushUndoSnapshot();
                strokeSnapshotTaken = true;
            }
            float newX = getPlacementCoord(mouseWorld.x - dragOffsetX);
            float newY = getPlacementCoord(mouseWorld.y - dragOffsetY);
            if (selectionKind == SelectionKind.PROP && selectedIndex < level.props.size) {
                level.props.get(selectedIndex).x = newX;
                level.props.get(selectedIndex).y = newY;
                dirty = true;
            } else if (selectionKind == SelectionKind.ENTITY && selectedIndex < level.entities.size) {
                level.entities.get(selectedIndex).x = newX;
                level.entities.get(selectedIndex).y = newY;
                dirty = true;
            } else if (selectionKind == SelectionKind.COLLISION && selectedIndex < level.collisions.size) {
                level.collisions.get(selectedIndex).x = newX;
                level.collisions.get(selectedIndex).y = newY;
                dirty = true;
            }
        }
    }

    private boolean tryPickAtMouse(float wx, float wy) {
        if (layerVisible[Layer.ENTITIES.ordinal()]) {
            for (int i = level.entities.size - 1; i >= 0; i--) {
                LevelData.EntitySpawn e = level.entities.get(i);
                AssetCatalog.EntityDef def = catalog.getEntity(e.type);
                float hw = (def != null ? def.drawWidth : 20f) / 2f;
                float hh = (def != null ? def.drawHeight : 20f) / 2f;
                if (wx >= e.x - hw && wx <= e.x + hw && wy >= e.y - hh && wy <= e.y + hh) {
                    selectItem(SelectionKind.ENTITY, i);
                    return true;
                }
            }
        }
        if (layerVisible[Layer.PROPS.ordinal()]) {
            for (int i = level.props.size - 1; i >= 0; i--) {
                LevelData.PropPlacement p = level.props.get(i);
                AssetCatalog.PropDef def = catalog.getProp(p.type);
                if (def != null && wx >= p.x && wx <= p.x + def.width && wy >= p.y && wy <= p.y + def.height) {
                    selectItem(SelectionKind.PROP, i);
                    return true;
                }
            }
        }
        if (layerVisible[Layer.COLLISIONS.ordinal()]) {
            for (int i = level.collisions.size - 1; i >= 0; i--) {
                LevelData.CollisionBox c = level.collisions.get(i);
                if (wx >= c.x && wx <= c.x + c.w && wy >= c.y && wy <= c.y + c.h) {
                    selectItem(SelectionKind.COLLISION, i);
                    return true;
                }
            }
        }
        return false;
    }

    private void finishCollisionDraw() {
        drawingCollision = false;
        float endX = getPlacementCoord(mouseWorld.x);
        float endY = getPlacementCoord(mouseWorld.y);
        float rx = Math.min(collisionStartX, endX);
        float ry = Math.min(collisionStartY, endY);
        float rw = Math.abs(endX - collisionStartX);
        float rh = Math.abs(endY - collisionStartY);
        if (rw >= 4f && rh >= 4f) {
            pushUndoSnapshot();
            level.collisions.add(new LevelData.CollisionBox(rx, ry, rw, rh));
            selectItem(SelectionKind.COLLISION, level.collisions.size - 1);
            dirty = true;
        }
    }

    private void selectItem(SelectionKind kind, int index) {
        this.selectionKind = kind;
        this.selectedIndex = index;
        this.inspectorOpen = true;
    }

    private void clearSelection() {
        this.selectionKind = SelectionKind.NONE;
        this.selectedIndex = -1;
    }

    private void deleteCurrentSelection() {
        if (selectionKind == SelectionKind.NONE || selectedIndex < 0) return;
        pushUndoSnapshot();
        if (selectionKind == SelectionKind.PROP && selectedIndex < level.props.size) level.props.removeIndex(selectedIndex);
        else if (selectionKind == SelectionKind.ENTITY && selectedIndex < level.entities.size) level.entities.removeIndex(selectedIndex);
        else if (selectionKind == SelectionKind.COLLISION && selectedIndex < level.collisions.size) level.collisions.removeIndex(selectedIndex);
        clearSelection();
        dirty = true;
    }

    // =========================================================================
    // UNDO / REDO & PERSISTENZA
    // =========================================================================

    private void pushUndoSnapshot() {
        undoStack.push(level.deepCopy());
        if (undoStack.size() > MAX_UNDO) undoStack.removeLast();
        redoStack.clear();
    }

    private void undo() {
        if (undoStack.isEmpty()) return;
        redoStack.push(level.deepCopy());
        level = undoStack.pop();
        clearSelection();
        dirty = true;
        showToast("Undo");
    }

    private void redo() {
        if (redoStack.isEmpty()) return;
        undoStack.push(level.deepCopy());
        level = redoStack.pop();
        clearSelection();
        dirty = true;
        showToast("Redo");
    }

    private FileHandle getProjectDirectory() {
        return (projectFile != null && projectFile.parent() != null) ? projectFile.parent() : Gdx.files.local(".");
    }

    private void saveProjectIfBound() {
        if (projectFile != null) {
            ProjectLoader.save(projectConfig, projectFile);
        }
    }

    private void ensureValidPaletteSelections() {
        if (catalog.getTile(selectedTileId) == null && catalog.getTiles().size > 0) {
            selectedTileId = catalog.getTiles().first().id;
        }
        if (catalog.getProp(selectedPropId) == null && catalog.getProps().size > 0) {
            selectedPropId = catalog.getProps().first().id;
        }
        if (catalog.getEntity(selectedEntityId) == null && catalog.getEntities().size > 0) {
            selectedEntityId = catalog.getEntities().first().id;
        }
    }

    private FileHandle resolveMapFile(String path) {
        if (path == null || path.trim().isEmpty()) {
            return Gdx.files.local(LevelLoader.DEFAULT_LEVEL_PATH);
        }
        File f = new File(path);
        return f.isAbsolute() ? Gdx.files.absolute(path) : Gdx.files.local(path);
    }

    private void saveCurrentLevel() {
        FileHandle file = resolveMapFile(currentFilePath);
        LevelLoader.save(level, file);
        dirty = false;
        if (projectConfig != null) {
            projectConfig.lastMapPath = ProjectLoader.toProjectRelativePath(getProjectDirectory(), file.file().getAbsolutePath());
            saveProjectIfBound();
        }
        showToast("Salvato: " + file.name());
    }

    private void triggerExternalRun() {
        saveCurrentLevel();
        if (projectConfig != null && projectConfig.runCommand != null && !projectConfig.runCommand.trim().isEmpty()) {
            showToast("Salvato! Run Command pronto (esecuzione in Fase 4)");
        } else {
            showToast("Salvato! Configura Run Command in File > Project Settings");
        }
    }

    private void openNewProjectDialog() {
        String defaultPath = getProjectDirectory().child(ProjectLoader.DEFAULT_PROJECT_FILENAME).file().getAbsolutePath();
        String chosen = FileDialogHelper.saveFile("New Project Workspace", defaultPath, "Editor Project (*.json)", "*.json");
        if (chosen == null) return;
        if (!chosen.toLowerCase().endsWith(".json")) chosen += ".json";
        projectFile = Gdx.files.absolute(chosen);
        String projName = projectFile.nameWithoutExtension().replace(".editor", "");
        projectConfig = new ProjectConfig(projName.isEmpty() ? "My Project" : projName);
        ProjectLoader.save(projectConfig, projectFile);
        catalog.reloadFromProject(projectConfig, getProjectDirectory());
        ensureValidPaletteSelections();
        showToast("Nuovo progetto: " + projectConfig.projectName);
    }

    private void openExistingProjectDialog() {
        String defaultPath = getProjectDirectory().file().getAbsolutePath();
        String chosen = FileDialogHelper.openFile("Open Project Workspace", defaultPath, "Editor Project (*.json)", "*.json");
        if (chosen == null) return;
        projectFile = Gdx.files.absolute(chosen);
        projectConfig = ProjectLoader.load(projectFile);
        catalog.reloadFromProject(projectConfig, getProjectDirectory());
        ensureValidPaletteSelections();
        if (projectConfig.lastMapPath != null && !projectConfig.lastMapPath.trim().isEmpty()) {
            FileHandle mapFh = ProjectLoader.resolveAssetPath(getProjectDirectory(), projectConfig.lastMapPath);
            if (mapFh != null && mapFh.exists()) {
                level = LevelLoader.load(mapFh);
                currentFilePath = mapFh.file().getAbsolutePath();
                undoStack.clear(); redoStack.clear(); clearSelection();
                dirty = false;
                resetCameraToMapCenter();
            }
        }
        showToast("Progetto caricato: " + projectConfig.projectName);
    }

    private void saveProjectExplicit() {
        if (projectFile == null) {
            String defaultPath = getProjectDirectory().child(ProjectLoader.DEFAULT_PROJECT_FILENAME).file().getAbsolutePath();
            String chosen = FileDialogHelper.saveFile("Save Project Workspace", defaultPath, "Editor Project (*.json)", "*.json");
            if (chosen == null) return;
            if (!chosen.toLowerCase().endsWith(".json")) chosen += ".json";
            projectFile = Gdx.files.absolute(chosen);
        }
        ProjectLoader.save(projectConfig, projectFile);
        showToast("Progetto salvato: " + projectFile.name());
    }

    private void openMapNativeDialog() {
        String defaultDir = getProjectDirectory().file().getAbsolutePath();
        String chosen = FileDialogHelper.openFile("Open Map JSON", defaultDir, "Level JSON (*.json)", "*.json");
        if (chosen == null) return;
        FileHandle fh = Gdx.files.absolute(chosen);
        if (!fh.exists()) return;
        level = LevelLoader.load(fh);
        currentFilePath = fh.file().getAbsolutePath();
        undoStack.clear(); redoStack.clear(); clearSelection();
        dirty = false;
        resetCameraToMapCenter();
        showToast("Caricata mappa: " + fh.name());
    }

    private void saveMapAsNativeDialog() {
        String defaultPath = resolveMapFile(currentFilePath).file().getAbsolutePath();
        String chosen = FileDialogHelper.saveFile("Save Map As", defaultPath, "Level JSON (*.json)", "*.json");
        if (chosen == null) return;
        if (!chosen.toLowerCase().endsWith(".json")) chosen += ".json";
        FileHandle fh = Gdx.files.absolute(chosen);
        level.name = fh.nameWithoutExtension();
        currentFilePath = fh.file().getAbsolutePath();
        saveCurrentLevel();
    }

    private void showToast(String message) {
        statusToast = message;
        statusToastTimer = 2.4f;
    }

    // =========================================================================
    // INTERFACCIA DEAR IMGUI — "MINIMAL CANVAS"
    // =========================================================================

    private void buildMenuBar() {
        if (ImGui.beginMainMenuBar()) {
            if (ImGui.beginMenu("File")) {
                if (ImGui.menuItem("New Project...")) openNewProjectDialog();
                if (ImGui.menuItem("Open Project...")) openExistingProjectDialog();
                if (ImGui.menuItem("Save Project")) saveProjectExplicit();
                if (ImGui.menuItem("Project Settings...")) assetModals.openProjectSettings();
                ImGui.separator();
                if (ImGui.menuItem("New Map...")) {
                    modalNameInput.set("new_level");
                    modalWidthInput.set(40);
                    modalHeightInput.set(30);
                    showNewMapPopup = true;
                }
                if (ImGui.menuItem("Open Map...")) openMapNativeDialog();
                if (ImGui.menuItem("Open Map (Maps/)...")) showOpenMapPopup = true;
                ImGui.separator();
                if (ImGui.menuItem("Save", "Ctrl+S")) saveCurrentLevel();
                if (ImGui.menuItem("Save As...")) saveMapAsNativeDialog();
                ImGui.separator();
                if (ImGui.menuItem("Exit")) Gdx.app.exit();
                ImGui.endMenu();
            }

            if (ImGui.beginMenu("Edit")) {
                if (ImGui.menuItem("Undo", "Ctrl+Z", false, !undoStack.isEmpty())) undo();
                if (ImGui.menuItem("Redo", "Ctrl+Y", false, !redoStack.isEmpty())) redo();
                ImGui.separator();
                if (ImGui.menuItem("Delete Selected", "Del", false, selectionKind != SelectionKind.NONE)) deleteCurrentSelection();
                ImGui.endMenu();
            }

            if (ImGui.beginMenu("Map")) {
                if (ImGui.menuItem("Resize Map...")) {
                    modalWidthInput.set(level.width);
                    modalHeightInput.set(level.height);
                    showResizePopup = true;
                }
                if (ImGui.menuItem("Clear Active Layer")) clearActiveLayer();
                ImGui.endMenu();
            }

            if (ImGui.beginMenu("Assets")) {
                if (ImGui.menuItem("Import Tileset (PNG)...")) assetModals.openImportTileset(null);
                if (ImGui.menuItem("Import Prop (PNG)...")) assetModals.openImportProp(null);
                ImGui.separator();
                if (ImGui.menuItem("Reload Project Assets")) {
                    catalog.reloadFromProject(projectConfig, getProjectDirectory());
                    ensureValidPaletteSelections();
                    showToast("Asset ricaricati");
                }
                ImGui.endMenu();
            }

            if (ImGui.beginMenu("View")) {
                if (ImGui.menuItem("Grid", "G", showGrid)) showGrid = !showGrid;
                if (ImGui.menuItem("Snap to Grid (16px)", "Shift=Free", snapToGrid)) snapToGrid = !snapToGrid;
                if (ImGui.menuItem("Show Collisions", "C", layerVisible[Layer.COLLISIONS.ordinal()])) {
                    layerVisible[Layer.COLLISIONS.ordinal()] = !layerVisible[Layer.COLLISIONS.ordinal()];
                }
                ImGui.separator();
                if (ImGui.menuItem("Reset Camera / Zoom")) resetCameraToMapCenter();
                ImGui.endMenu();
            }

            String fileLabel = level.name + ".json" + (dirty ? " *" : "");
            float textW = ImGui.calcTextSize(fileLabel).x;
            float avail = ImGui.getWindowWidth();
            ImGui.setCursorPosX(Math.max(ImGui.getCursorPosX() + 16f, avail - textW - 14f));
            if (dirty) ImGui.textColored(0.95f, 0.72f, 0.25f, 1.0f, fileLabel);
            else ImGui.textDisabled(fileLabel);

            ImGui.endMainMenuBar();
        }
    }

    private void clearActiveLayer() {
        pushUndoSnapshot();
        switch (activeLayer) {
            case GROUND:     level.fillGround(null); break;
            case PATHS:      for (int i = 0; i < level.paths.length; i++) level.paths[i] = null; break;
            case PROPS:      level.props.clear(); break;
            case COLLISIONS: level.collisions.clear(); break;
            case ENTITIES:   level.entities.clear(); break;
        }
        clearSelection();
        dirty = true;
        showToast("Layer svuotato: " + activeLayer.label);
    }

    private void buildLeftSidebar() {
        float winHeight = Gdx.graphics.getHeight() - MENU_BAR_HEIGHT;
        ImGui.setNextWindowPos(0f, MENU_BAR_HEIGHT, ImGuiCond.Always);
        ImGui.setNextWindowSize(SIDEBAR_WIDTH, winHeight, ImGuiCond.Always);

        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoBringToFrontOnFocus;

        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 0f);
        if (ImGui.begin("##LeftSidebar", flags)) {
            if (ImGui.collapsingHeader("Layers", ImGuiTreeNodeFlags.DefaultOpen)) {
                for (Layer layer : Layer.values()) {
                    int idx = layer.ordinal();
                    boolean isActive = (activeLayer == layer);

                    if (isActive) ImGuiTheme.pushAccentButton();
                    if (ImGui.button(layer.label + "##layerBtn", SIDEBAR_WIDTH - 66f, 26f)) {
                        activeLayer = layer;
                        if (layer == Layer.PROPS) activePaletteTab = 1;
                        else if (layer == Layer.ENTITIES) activePaletteTab = 2;
                        else if (layer == Layer.GROUND || layer == Layer.PATHS) activePaletteTab = 0;
                    }
                    if (isActive) ImGuiTheme.popAccentButton();

                    ImGui.sameLine();
                    boolean wasHidden = !layerVisible[idx];
                    String eyeLabel = wasHidden ? "OFF##eye" + idx : "ON##eye" + idx;
                    if (wasHidden) ImGui.pushStyleColor(ImGuiCol.Text, 0.45f, 0.45f, 0.50f, 1.0f);
                    if (ImGui.button(eyeLabel, 38f, 26f)) layerVisible[idx] = !layerVisible[idx];
                    if (wasHidden) ImGui.popStyleColor();
                }
            }

            ImGui.spacing();
            ImGui.separator();
            ImGui.spacing();

            if (ImGui.collapsingHeader("Palette", ImGuiTreeNodeFlags.DefaultOpen)) {
                float tabW = (SIDEBAR_WIDTH - 34f) / 3f;
                String[] tabNames = { "Tiles", "Props", "Entities" };
                for (int t = 0; t < 3; t++) {
                    if (t > 0) ImGui.sameLine();
                    boolean selected = (activePaletteTab == t);
                    if (selected) ImGuiTheme.pushAccentButton();
                    if (ImGui.button(tabNames[t] + "##tab", tabW, 26f)) {
                        activePaletteTab = t;
                        if (t == 0 && activeLayer != Layer.GROUND && activeLayer != Layer.PATHS) activeLayer = Layer.GROUND;
                        else if (t == 1) activeLayer = Layer.PROPS;
                        else if (t == 2) activeLayer = Layer.ENTITIES;
                        activeTool = Tool.BRUSH;
                    }
                    if (selected) ImGuiTheme.popAccentButton();
                }

                ImGui.spacing();

                ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 4f, 4f);
                ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 5f, 5f);
                if (ImGui.beginChild("##PaletteScroll", 0f, 0f, true)) {
                    if (activePaletteTab == 0) renderTilesPalette();
                    else if (activePaletteTab == 1) renderPropsPalette();
                    else renderEntitiesPalette();
                }
                ImGui.endChild();
                ImGui.popStyleVar(2);
            }
        }
        ImGui.end();
        ImGui.popStyleVar();
    }

    private float computePaletteButtonSize(int cols) {
        float availW = ImGui.getContentRegionAvailX();
        float spacingX = ImGui.getStyle().getItemSpacingX();
        float framePadX = ImGui.getStyle().getFramePaddingX();
        float totalPerCol = (availW - spacingX * (cols - 1) - 2f) / cols;
        return Math.max(24f, (float) Math.floor(totalPerCol - framePadX * 2f));
    }

    private void renderTilesPalette() {
        Array<AssetCatalog.TileDef> tiles = catalog.getTiles();
        int cols = 4;
        float btnSize = computePaletteButtonSize(cols);
        for (int i = 0; i < tiles.size; i++) {
            AssetCatalog.TileDef def = tiles.get(i);
            if (i % cols != 0) ImGui.sameLine();

            boolean isSelected = def.id.equals(selectedTileId);
            if (isSelected) {
                ImGui.pushStyleColor(ImGuiCol.Button, 0.90f, 0.66f, 0.24f, 0.95f);
                ImGui.pushStyleColor(ImGuiCol.Border, 1.0f, 0.85f, 0.40f, 1.0f);
                ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 2f);
            }

            TextureRegion r = def.region;
            ImGui.pushID("tile_" + def.id);
            if (ImGui.imageButton(r.getTexture().getTextureObjectHandle(),
                btnSize, btnSize, r.getU(), r.getV(), r.getU2(), r.getV2())) {
                selectedTileId = def.id;
                activeTool = Tool.BRUSH;
                if (activeLayer != Layer.GROUND && activeLayer != Layer.PATHS) activeLayer = Layer.GROUND;
            }
            ImGui.popID();
            if (ImGui.isItemHovered()) ImGui.setTooltip(def.displayName + " [" + def.category + "]");

            if (isSelected) {
                ImGui.popStyleVar();
                ImGui.popStyleColor(2);
            }
        }
        ImGui.spacing();
        if (ImGui.button("+ Import Tileset (PNG)##palImpTs", -1f, 24f)) {
            assetModals.openImportTileset(null);
        }
    }

    private void renderPropsPalette() {
        Array<AssetCatalog.PropDef> props = catalog.getProps();
        int cols = 3;
        float btnSize = computePaletteButtonSize(cols);
        for (int i = 0; i < props.size; i++) {
            AssetCatalog.PropDef def = props.get(i);
            if (i % cols != 0) ImGui.sameLine();

            boolean isSelected = def.id.equals(selectedPropId);
            if (isSelected) {
                ImGui.pushStyleColor(ImGuiCol.Button, 0.90f, 0.66f, 0.24f, 0.90f);
                ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 2f);
            }

            TextureRegion r = def.region;
            ImGui.pushID("prop_" + def.id);
            if (ImGui.imageButton(r.getTexture().getTextureObjectHandle(),
                btnSize, btnSize, r.getU(), r.getV(), r.getU2(), r.getV2())) {
                selectedPropId = def.id;
                activeLayer = Layer.PROPS;
                activeTool = Tool.BRUSH;
            }
            ImGui.popID();
            if (ImGui.isItemHovered()) ImGui.setTooltip(def.displayName + " (" + (int) def.width + "x" + (int) def.height + ")");

            if (isSelected) {
                ImGui.popStyleVar();
                ImGui.popStyleColor();
            }
        }
        ImGui.spacing();
        if (ImGui.button("+ Import Prop (PNG)##palImpPr", -1f, 24f)) {
            assetModals.openImportProp(null);
        }
    }

    private void renderEntitiesPalette() {
        Array<AssetCatalog.EntityDef> entities = catalog.getEntities();
        int cols = 3;
        float btnSize = Math.min(computePaletteButtonSize(cols), 54f);
        for (int i = 0; i < entities.size; i++) {
            AssetCatalog.EntityDef def = entities.get(i);
            if (i % cols != 0) ImGui.sameLine();

            boolean isSelected = def.id.equals(selectedEntityId);
            if (isSelected) {
                ImGui.pushStyleColor(ImGuiCol.Button, 0.90f, 0.66f, 0.24f, 0.90f);
                ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 2f);
            }

            TextureRegion r = def.icon;
            ImGui.pushID("ent_" + def.id);
            if (ImGui.imageButton(r.getTexture().getTextureObjectHandle(),
                btnSize, btnSize, r.getU(), r.getV(), r.getU2(), r.getV2())) {
                selectedEntityId = def.id;
                activeLayer = Layer.ENTITIES;
                activeTool = Tool.BRUSH;
            }
            ImGui.popID();
            if (ImGui.isItemHovered()) ImGui.setTooltip(def.displayName);

            if (isSelected) {
                ImGui.popStyleVar();
                ImGui.popStyleColor();
            }
        }
    }

    private void buildFloatingTopToolbar() {
        float canvasCenterX = SIDEBAR_WIDTH + (Gdx.graphics.getWidth() - SIDEBAR_WIDTH) / 2f;
        ImGui.setNextWindowPos(canvasCenterX, MENU_BAR_HEIGHT + 14f, ImGuiCond.Always, 0.5f, 0f);
        ImGui.setNextWindowBgAlpha(0.95f);

        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.AlwaysAutoResize | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;

        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 8f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 10f, 8f);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 7f, 0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 1.5f);

        if (ImGui.begin("##FloatingToolbar", flags)) {
            if (EditorIcons.iconButton("##tbBrush", EditorIcons.Icon.BRUSH, activeTool == Tool.BRUSH, "Brush (B) - Disegna tile / piazza oggetti")) {
                activeTool = Tool.BRUSH;
            }
            ImGui.sameLine();

            if (EditorIcons.iconButton("##tbFill", EditorIcons.Icon.FILL, activeTool == Tool.FILL, "Fill (F) - Secchiello riempimento area")) {
                activeTool = Tool.FILL;
            }
            ImGui.sameLine();

            if (EditorIcons.iconButton("##tbEraser", EditorIcons.Icon.ERASER, activeTool == Tool.ERASER, "Eraser (E) - Cancella tile o oggetti")) {
                activeTool = Tool.ERASER;
            }
            ImGui.sameLine();

            if (EditorIcons.iconButton("##tbSelect", EditorIcons.Icon.SELECT, activeTool == Tool.SELECT, "Select (V) - Seleziona e sposta oggetti")) {
                activeTool = Tool.SELECT;
            }
            ImGui.sameLine();

            if (EditorIcons.iconButton("##tbCollision", EditorIcons.Icon.COLLISION, activeTool == Tool.COLLISION, "Collision (X) - Disegna rettangoli collisione")) {
                activeTool = Tool.COLLISION;
                activeLayer = Layer.COLLISIONS;
            }
            ImGui.sameLine();

            EditorIcons.toolbarSeparator();
            ImGui.sameLine();

            if (EditorIcons.iconButton("##tbGrid", EditorIcons.Icon.GRID, showGrid, "Grid (G) - Mostra/Nascondi griglia")) {
                showGrid = !showGrid;
            }
            ImGui.sameLine();

            if (EditorIcons.iconButton("##tbSave", EditorIcons.Icon.SAVE, false, "Save (Ctrl+S) - Salva livello JSON")) {
                saveCurrentLevel();
            }
            ImGui.sameLine();

            EditorIcons.toolbarSeparator();
            ImGui.sameLine();

            if (EditorIcons.playButton("##tbRun", "Run", "Salva ed esegui Run Command esterno (F5)")) {
                triggerExternalRun();
            }
        }
        ImGui.end();
        ImGui.popStyleVar(4);
    }

    private void buildFloatingInspector() {
        if (selectionKind == SelectionKind.NONE || selectedIndex < 0 || !inspectorOpen) return;

        float winW = Gdx.graphics.getWidth();
        float winH = Gdx.graphics.getHeight();
        ImGui.setNextWindowPos(winW - 14f, winH - 46f, ImGuiCond.Always, 1.0f, 1.0f);
        ImGui.setNextWindowSize(245f, 0f, ImGuiCond.Always);
        ImGui.setNextWindowBgAlpha(0.94f);

        int flags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoCollapse
            | ImGuiWindowFlags.AlwaysAutoResize | ImGuiWindowFlags.NoSavedSettings;

        ImBoolean openFlag = new ImBoolean(true);
        if (ImGui.begin("Inspector##Floating", openFlag, flags)) {
            if (selectionKind == SelectionKind.PROP && selectedIndex < level.props.size) {
                LevelData.PropPlacement p = level.props.get(selectedIndex);
                AssetCatalog.PropDef def = catalog.getProp(p.type);
                ImGui.textColored(0.95f, 0.72f, 0.25f, 1f, "Prop: " + (def != null ? def.displayName : p.type));
                ImGui.separator();

                inspX.set(p.x); inspY.set(p.y); inspSolid.set(p.solid);
                ImGui.setNextItemWidth(90f);
                if (ImGui.dragFloat("X##px", inspX.getData(), 1f)) { p.x = inspX.get(); dirty = true; }
                ImGui.sameLine();
                ImGui.setNextItemWidth(90f);
                if (ImGui.dragFloat("Y##py", inspY.getData(), 1f)) { p.y = inspY.get(); dirty = true; }

                if (ImGui.checkbox("Solid Collision", inspSolid)) {
                    pushUndoSnapshot();
                    p.solid = inspSolid.get();
                    dirty = true;
                }
            } else if (selectionKind == SelectionKind.ENTITY && selectedIndex < level.entities.size) {
                LevelData.EntitySpawn e = level.entities.get(selectedIndex);
                AssetCatalog.EntityDef def = catalog.getEntity(e.type);
                ImGui.textColored(0.95f, 0.72f, 0.25f, 1f, "Entity: " + (def != null ? def.displayName : e.type));
                ImGui.separator();

                inspX.set(e.x); inspY.set(e.y);
                ImGui.setNextItemWidth(90f);
                if (ImGui.dragFloat("X##ex", inspX.getData(), 1f)) { e.x = inspX.get(); dirty = true; }
                ImGui.sameLine();
                ImGui.setNextItemWidth(90f);
                if (ImGui.dragFloat("Y##ey", inspY.getData(), 1f)) { e.y = inspY.get(); dirty = true; }
            } else if (selectionKind == SelectionKind.COLLISION && selectedIndex < level.collisions.size) {
                LevelData.CollisionBox c = level.collisions.get(selectedIndex);
                ImGui.textColored(0.98f, 0.42f, 0.36f, 1f, "Collision Box");
                ImGui.separator();

                inspX.set(c.x); inspY.set(c.y); inspW.set(c.w); inspH.set(c.h);
                ImGui.setNextItemWidth(85f);
                if (ImGui.dragFloat("X##cx", inspX.getData(), 1f)) { c.x = inspX.get(); dirty = true; }
                ImGui.sameLine();
                ImGui.setNextItemWidth(85f);
                if (ImGui.dragFloat("Y##cy", inspY.getData(), 1f)) { c.y = inspY.get(); dirty = true; }

                ImGui.setNextItemWidth(85f);
                if (ImGui.dragFloat("W##cw", inspW.getData(), 1f, 4f, 1024f)) { c.w = Math.max(4f, inspW.get()); dirty = true; }
                ImGui.sameLine();
                ImGui.setNextItemWidth(85f);
                if (ImGui.dragFloat("H##ch", inspH.getData(), 1f, 4f, 1024f)) { c.h = Math.max(4f, inspH.get()); dirty = true; }
            }

            ImGui.spacing();
            ImGuiTheme.pushDangerButton();
            if (ImGui.button("Delete (Del)", -1f, 24f)) deleteCurrentSelection();
            ImGuiTheme.popDangerButton();
        }
        ImGui.end();

        if (!openFlag.get()) inspectorOpen = false;
    }

    private void buildBottomRightStatusPill() {
        float winW = Gdx.graphics.getWidth();
        float winH = Gdx.graphics.getHeight();
        ImGui.setNextWindowPos(winW - 14f, winH - 12f, ImGuiCond.Always, 1.0f, 1.0f);
        ImGui.setNextWindowBgAlpha(0.88f);

        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.AlwaysAutoResize | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;

        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 10f, 5f);
        if (ImGui.begin("##StatusPill", flags)) {
            int zoomPct = Math.round(100f / camera.zoom);
            String colState = layerVisible[Layer.COLLISIONS.ordinal()] ? "ON" : "OFF";
            String status = "Tile (" + hoverTileX + ", " + hoverTileY + ")  |  Zoom " + zoomPct + "%  |  Collisions: "
                + colState + "  |  " + Gdx.graphics.getFramesPerSecond() + " FPS";
            if (statusToastTimer > 0f && !statusToast.isEmpty()) {
                ImGui.textColored(0.95f, 0.72f, 0.25f, 1f, statusToast + "   |  ");
                ImGui.sameLine(0f, 0f);
            }
            ImGui.text(status);
        }
        ImGui.end();
        ImGui.popStyleVar();
    }

    private void buildModals() {
        if (showNewMapPopup) { ImGui.openPopup("New Map"); showNewMapPopup = false; }
        if (ImGui.beginPopupModal("New Map", ImGuiWindowFlags.AlwaysAutoResize)) {
            ImGui.inputText("Nome Mappa", modalNameInput);
            ImGui.inputInt("Larghezza (tile)", modalWidthInput);
            ImGui.inputInt("Altezza (tile)", modalHeightInput);
            ImGui.spacing();
            ImGuiTheme.pushAccentButton();
            if (ImGui.button("Crea", 100f, 26f)) {
                String cleanName = sanitizeFileName(modalNameInput.get());
                level = new LevelData(cleanName, modalWidthInput.get(), modalHeightInput.get(), 16);
                level.fillGround("grass");
                level.entities.add(new LevelData.EntitySpawn("player_spawn", level.getPixelWidth() / 2f, level.getPixelHeight() / 2f));
                currentFilePath = LevelLoader.DEFAULT_MAPS_DIR + "/" + cleanName + ".json";
                undoStack.clear(); redoStack.clear(); clearSelection();
                dirty = true;
                resetCameraToMapCenter();
                ImGui.closeCurrentPopup();
            }
            ImGuiTheme.popAccentButton();
            ImGui.sameLine();
            if (ImGui.button("Annulla", 100f, 26f)) ImGui.closeCurrentPopup();
            ImGui.endPopup();
        }

        if (showOpenMapPopup) { ImGui.openPopup("Open Map"); showOpenMapPopup = false; }
        if (ImGui.beginPopupModal("Open Map", ImGuiWindowFlags.AlwaysAutoResize)) {
            ImGui.text("Seleziona una mappa in Maps/:");
            ImGui.separator();
            FileHandle mapsDir = Gdx.files.local(LevelLoader.DEFAULT_MAPS_DIR);
            FileHandle[] files = mapsDir.exists() ? mapsDir.list(".json") : new FileHandle[0];
            if (files.length == 0) {
                ImGui.textDisabled("(Nessun file .json salvato in Maps/)");
            } else {
                for (FileHandle f : files) {
                    if (ImGui.button(f.name(), 240f, 26f)) {
                        level = LevelLoader.load(f);
                        currentFilePath = LevelLoader.DEFAULT_MAPS_DIR + "/" + f.name();
                        undoStack.clear(); redoStack.clear(); clearSelection();
                        dirty = false;
                        resetCameraToMapCenter();
                        showToast("Caricata: " + f.name());
                        ImGui.closeCurrentPopup();
                    }
                }
            }
            ImGui.spacing();
            if (ImGui.button("Chiudi", 100f, 26f)) ImGui.closeCurrentPopup();
            ImGui.endPopup();
        }

        if (showSaveAsPopup) { ImGui.openPopup("Save Map As"); showSaveAsPopup = false; }
        if (ImGui.beginPopupModal("Save Map As", ImGuiWindowFlags.AlwaysAutoResize)) {
            ImGui.inputText("Nome File", modalNameInput);
            ImGui.spacing();
            ImGuiTheme.pushAccentButton();
            if (ImGui.button("Salva", 100f, 26f)) {
                String cleanName = sanitizeFileName(modalNameInput.get());
                level.name = cleanName;
                currentFilePath = LevelLoader.DEFAULT_MAPS_DIR + "/" + cleanName + ".json";
                saveCurrentLevel();
                ImGui.closeCurrentPopup();
            }
            ImGuiTheme.popAccentButton();
            ImGui.sameLine();
            if (ImGui.button("Annulla", 100f, 26f)) ImGui.closeCurrentPopup();
            ImGui.endPopup();
        }

        if (showResizePopup) { ImGui.openPopup("Resize Map"); showResizePopup = false; }
        if (ImGui.beginPopupModal("Resize Map", ImGuiWindowFlags.AlwaysAutoResize)) {
            ImGui.inputInt("Nuova Larghezza (tile)", modalWidthInput);
            ImGui.inputInt("Nuova Altezza (tile)", modalHeightInput);
            ImGui.spacing();
            ImGuiTheme.pushAccentButton();
            if (ImGui.button("Applica", 100f, 26f)) {
                pushUndoSnapshot();
                level.resize(modalWidthInput.get(), modalHeightInput.get(), "grass");
                dirty = true;
                showToast("Mappa ridimensionata: " + level.width + "x" + level.height);
                ImGui.closeCurrentPopup();
            }
            ImGuiTheme.popAccentButton();
            ImGui.sameLine();
            if (ImGui.button("Annulla", 100f, 26f)) ImGui.closeCurrentPopup();
            ImGui.endPopup();
        }

        assetModals.render();
    }

    private String sanitizeFileName(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "level_1";
        return raw.trim().replaceAll("[^a-zA-Z0-9_\\-]", "_");
    }

    // =========================================================================
    // AZIONI QA INTERATTIVE (QaCaptureHelper.EditorActions)
    // =========================================================================

    @Override
    public void selectTool(String toolName) {
        try {
            activeTool = Tool.valueOf(toolName.toUpperCase());
            if (activeTool == Tool.COLLISION) activeLayer = Layer.COLLISIONS;
        } catch (IllegalArgumentException ignored) {}
    }

    @Override
    public void selectLayer(String layerName) {
        try {
            activeLayer = Layer.valueOf(layerName.toUpperCase());
            if (activeLayer == Layer.PROPS) activePaletteTab = 1;
            else if (activeLayer == Layer.ENTITIES) activePaletteTab = 2;
            else if (activeLayer == Layer.GROUND || activeLayer == Layer.PATHS) activePaletteTab = 0;
        } catch (IllegalArgumentException ignored) {}
    }

    @Override
    public void toggleLayerVisibility(String layerName) {
        try {
            Layer l = Layer.valueOf(layerName.toUpperCase());
            layerVisible[l.ordinal()] = !layerVisible[l.ordinal()];
        } catch (IllegalArgumentException ignored) {}
    }

    @Override
    public void toggleGrid() {
        showGrid = !showGrid;
    }

    @Override
    public void selectFirstProp() {
        if (level.props.size > 0) {
            activeTool = Tool.SELECT;
            selectItem(SelectionKind.PROP, 0);
        }
    }

    @Override
    public void openImportTilesetModal(String pngPath) {
        assetModals.openImportTileset(pngPath);
    }

    @Override
    public void confirmImportTileset() {
        assetModals.confirmImportTilesetProgrammatic();
    }

    @Override
    public void openImportPropModal(String pngPath) {
        assetModals.openImportProp(pngPath);
    }

    @Override
    public void confirmImportProp() {
        assetModals.confirmImportPropProgrammatic();
    }

    @Override
    public void openProjectSettingsModal() {
        assetModals.openProjectSettings();
    }

    @Override
    public void closeModals() {
        assetModals.closeAll();
    }

    @Override
    public void saveProjectTo(String path) {
        if (path == null || path.trim().isEmpty()) return;
        projectFile = Gdx.files.absolute(path.trim());
        ProjectLoader.save(projectConfig, projectFile);
        showToast("Progetto salvato: " + projectFile.name());
    }

    @Override
    public void dispose() {
        assetModals.dispose();
        batch.dispose();
        shapeRenderer.dispose();
        catalog.dispose();
    }
}
