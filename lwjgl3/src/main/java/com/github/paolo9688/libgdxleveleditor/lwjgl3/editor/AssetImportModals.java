package com.github.paolo9688.libgdxleveleditor.lwjgl3.editor;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.utils.Disposable;
import com.github.paolo9688.libgdxleveleditor.io.ProjectLoader;
import com.github.paolo9688.libgdxleveleditor.model.AssetCatalog;
import com.github.paolo9688.libgdxleveleditor.model.ProjectConfig;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImBoolean;
import imgui.type.ImFloat;
import imgui.type.ImInt;
import imgui.type.ImString;

/**
 * Modali Dear ImGui per la Fase 2:
 * - Import Tileset (PNG) con slicing automatico a griglia e anteprima live
 * - Import Prop (PNG) con editor rettangolo collider e anteprima live
 * - Project Settings (nome progetto, tileSize, Run Command esterno, lista asset importati)
 */
public class AssetImportModals implements Disposable {

    public interface Callbacks {
        ProjectConfig getProjectConfig();
        FileHandle getProjectDir();
        AssetCatalog getCatalog();
        void onTilesetImported(String firstTileId, int count, String name);
        void onPropImported(String propId, String name);
        void onProjectConfigChanged(boolean reloadCatalog, String toastMessage);
    }

    private final Callbacks callbacks;

    // --- Stato Import Tileset ---
    private boolean requestOpenTileset = false;
    private boolean tilesetPopupActive = false;
    private final ImString tsPath = new ImString("", 512);
    private final ImString tsName = new ImString("", 96);
    private final ImInt tsTileW = new ImInt(16);
    private final ImInt tsTileH = new ImInt(16);
    private final ImInt tsMargin = new ImInt(0);
    private final ImInt tsSpacing = new ImInt(0);
    private final ImBoolean tsSkipEmpty = new ImBoolean(true);
    private Texture tsPreviewTex = null;
    private String tsPreviewLoadedPath = "";

    // --- Stato Import Prop ---
    private boolean requestOpenProp = false;
    private boolean propPopupActive = false;
    private final ImString prPath = new ImString("", 512);
    private final ImString prName = new ImString("", 96);
    private final ImBoolean prSolid = new ImBoolean(true);
    private final ImFloat prColOffX = new ImFloat(0f);
    private final ImFloat prColOffY = new ImFloat(0f);
    private final ImFloat prColW = new ImFloat(16f);
    private final ImFloat prColH = new ImFloat(12f);
    private final ImFloat prSortY = new ImFloat(2f);
    private Texture prPreviewTex = null;
    private String prPreviewLoadedPath = "";

    // --- Stato Project Settings ---
    private boolean requestOpenSettings = false;
    private boolean settingsPopupActive = false;
    private final ImString cfgName = new ImString("", 128);
    private final ImInt cfgTileSize = new ImInt(16);
    private final ImBoolean cfgIncludeStarter = new ImBoolean(true);
    private final ImString cfgRunDir = new ImString("", 512);
    private final ImString cfgRunCmd = new ImString("", 512);

    private boolean requestCloseAll = false;

    public AssetImportModals(Callbacks callbacks) {
        this.callbacks = callbacks;
    }

    // =========================================================================
    // API APERTURA MODALI (UI & QA)
    // =========================================================================

    public void openImportTileset(String optionalPath) {
        ProjectConfig cfg = callbacks.getProjectConfig();
        tsTileW.set(cfg != null ? cfg.defaultTileSize : 16);
        tsTileH.set(cfg != null ? cfg.defaultTileSize : 16);
        tsMargin.set(0);
        tsSpacing.set(0);
        tsSkipEmpty.set(true);
        if (optionalPath != null && !optionalPath.trim().isEmpty()) {
            setTilesetPath(optionalPath.trim());
        } else {
            tsPath.set("");
            tsName.set("");
            disposeTilesetPreview();
        }
        requestOpenTileset = true;
    }

    public void openImportProp(String optionalPath) {
        prSolid.set(true);
        prSortY.set(2f);
        if (optionalPath != null && !optionalPath.trim().isEmpty()) {
            setPropPath(optionalPath.trim());
        } else {
            prPath.set("");
            prName.set("");
            prColOffX.set(0f);
            prColOffY.set(0f);
            prColW.set(16f);
            prColH.set(12f);
            disposePropPreview();
        }
        requestOpenProp = true;
    }

    public void openProjectSettings() {
        ProjectConfig cfg = callbacks.getProjectConfig();
        if (cfg != null) {
            cfg.ensureArrays();
            cfgName.set(cfg.projectName);
            cfgTileSize.set(cfg.defaultTileSize);
            cfgIncludeStarter.set(cfg.includeBuiltInStarter);
            cfgRunDir.set(cfg.runWorkingDir);
            cfgRunCmd.set(cfg.runCommand);
        }
        requestOpenSettings = true;
    }

    public void closeAll() {
        requestCloseAll = true;
    }

    public boolean confirmImportTilesetProgrammatic() {
        boolean ok = executeTilesetImport();
        if (ok) {
            requestCloseAll = true;
        }
        return ok;
    }

    public boolean confirmImportPropProgrammatic() {
        boolean ok = executePropImport();
        if (ok) {
            requestCloseAll = true;
        }
        return ok;
    }

    // =========================================================================
    // RENDERING MODALI
    // =========================================================================

    public void render() {
        renderImportTilesetModal();
        renderImportPropModal();
        renderProjectSettingsModal();
        requestCloseAll = false;
    }

    private void renderImportTilesetModal() {
        if (requestOpenTileset) {
            ImGui.openPopup("Import Tileset (PNG)");
            requestOpenTileset = false;
        }
        tilesetPopupActive = false;
        if (ImGui.beginPopupModal("Import Tileset (PNG)", ImGuiWindowFlags.AlwaysAutoResize)) {
            tilesetPopupActive = true;
            if (requestCloseAll) {
                ImGui.closeCurrentPopup();
                ImGui.endPopup();
                return;
            }

            ImGui.text("File PNG:");
            ImGui.setNextItemWidth(320f);
            if (ImGui.inputText("##tsPath", tsPath)) {
                refreshTilesetPreviewIfNeeded();
            }
            ImGui.sameLine();
            if (ImGui.button("Browse...##tsBrowse", 84f, 0f)) {
                String picked = FileDialogHelper.openFile("Select Tileset PNG", tsPath.get(), "PNG Images (*.png)", "*.png");
                if (picked != null) {
                    setTilesetPath(picked);
                }
            }

            ImGui.setNextItemWidth(240f);
            ImGui.inputText("Nome Tileset##tsName", tsName);

            ImGui.spacing();
            ImGui.text("Preset Tile:");
            ImGui.sameLine();
            if (ImGui.button("16x16##p16")) { tsTileW.set(16); tsTileH.set(16); }
            ImGui.sameLine();
            if (ImGui.button("32x32##p32")) { tsTileW.set(32); tsTileH.set(32); }
            ImGui.sameLine();
            if (ImGui.button("48x48##p48")) { tsTileW.set(48); tsTileH.set(48); }

            ImGui.setNextItemWidth(90f);
            ImGui.inputInt("Tile W##tsW", tsTileW);
            ImGui.sameLine();
            ImGui.setNextItemWidth(90f);
            ImGui.inputInt("Tile H##tsH", tsTileH);

            ImGui.setNextItemWidth(90f);
            ImGui.inputInt("Margin##tsM", tsMargin);
            ImGui.sameLine();
            ImGui.setNextItemWidth(90f);
            ImGui.inputInt("Spacing##tsS", tsSpacing);

            if (tsTileW.get() < 4) tsTileW.set(4);
            if (tsTileH.get() < 4) tsTileH.set(4);
            if (tsMargin.get() < 0) tsMargin.set(0);
            if (tsSpacing.get() < 0) tsSpacing.set(0);

            ImGui.checkbox("Salta celle completamente trasparenti (Skip Empty)", tsSkipEmpty);

            ImGui.spacing();
            ImGui.separator();
            renderTilesetPreview();
            ImGui.separator();
            ImGui.spacing();

            boolean canImport = tsPreviewTex != null;
            if (!canImport) ImGui.beginDisabled();
            ImGuiTheme.pushAccentButton();
            if (ImGui.button("Import Tileset", 140f, 28f)) {
                if (executeTilesetImport()) {
                    ImGui.closeCurrentPopup();
                }
            }
            ImGuiTheme.popAccentButton();
            if (!canImport) ImGui.endDisabled();

            ImGui.sameLine();
            if (ImGui.button("Annulla##tsCancel", 100f, 28f)) {
                ImGui.closeCurrentPopup();
            }
            ImGui.endPopup();
        }
    }

    private void renderTilesetPreview() {
        if (tsPreviewTex == null) {
            ImGui.textDisabled("Seleziona un file .png per visualizzare l'anteprima e la griglia di taglio.");
            return;
        }
        int imgW = tsPreviewTex.getWidth();
        int imgH = tsPreviewTex.getHeight();
        int tw = Math.max(1, tsTileW.get());
        int th = Math.max(1, tsTileH.get());
        int margin = Math.max(0, tsMargin.get());
        int spacing = Math.max(0, tsSpacing.get());

        int cols = Math.max(0, (imgW - margin + spacing) / (tw + spacing));
        int rows = Math.max(0, (imgH - margin + spacing) / (th + spacing));
        ImGui.textColored(0.95f, 0.72f, 0.25f, 1f,
            "Anteprima: " + imgW + "x" + imgH + " px  |  Griglia: " + cols + "x" + rows + " (" + (cols * rows) + " celle)");

        float maxW = 380f;
        float maxH = 210f;
        float scale = Math.min(maxW / imgW, maxH / imgH);
        if (scale > 4f) scale = 4f;
        float drawW = imgW * scale;
        float drawH = imgH * scale;

        ImVec2 pos = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();
        dl.addRectFilled(pos.x, pos.y, pos.x + drawW, pos.y + drawH, ImGui.getColorU32(0.10f, 0.11f, 0.13f, 1f));
        ImGui.image(tsPreviewTex.getTextureObjectHandle(), drawW, drawH, 0f, 0f, 1f, 1f);

        // Griglia di slicing sovrapposta
        int gridCol = ImGui.getColorU32(0.95f, 0.72f, 0.25f, 0.72f);
        for (int y = margin; y + th <= imgH; y += th + spacing) {
            for (int x = margin; x + tw <= imgW; x += tw + spacing) {
                float x0 = pos.x + x * scale;
                float y0 = pos.y + y * scale;
                float x1 = pos.x + (x + tw) * scale;
                float y1 = pos.y + (y + th) * scale;
                dl.addRect(x0, y0, x1, y1, gridCol, 0f, 0, 1f);
            }
        }
    }

    private void renderImportPropModal() {
        if (requestOpenProp) {
            ImGui.openPopup("Import Prop (PNG)");
            requestOpenProp = false;
        }
        propPopupActive = false;
        if (ImGui.beginPopupModal("Import Prop (PNG)", ImGuiWindowFlags.AlwaysAutoResize)) {
            propPopupActive = true;
            if (requestCloseAll) {
                ImGui.closeCurrentPopup();
                ImGui.endPopup();
                return;
            }

            ImGui.text("File PNG:");
            ImGui.setNextItemWidth(320f);
            if (ImGui.inputText("##prPath", prPath)) {
                refreshPropPreviewIfNeeded();
            }
            ImGui.sameLine();
            if (ImGui.button("Browse...##prBrowse", 84f, 0f)) {
                String picked = FileDialogHelper.openFile("Select Prop PNG", prPath.get(), "PNG Images (*.png)", "*.png");
                if (picked != null) {
                    setPropPath(picked);
                }
            }

            ImGui.setNextItemWidth(240f);
            ImGui.inputText("Nome Prop##prName", prName);
            ImGui.checkbox("Solid Collision##prSolid", prSolid);

            ImGui.setNextItemWidth(90f);
            ImGui.dragFloat("Col Off X##prOX", prColOffX.getData(), 0.5f, 0f, 512f);
            ImGui.sameLine();
            ImGui.setNextItemWidth(90f);
            ImGui.dragFloat("Col Off Y##prOY", prColOffY.getData(), 0.5f, 0f, 512f);

            ImGui.setNextItemWidth(90f);
            ImGui.dragFloat("Col W##prCW", prColW.getData(), 0.5f, 1f, 512f);
            ImGui.sameLine();
            ImGui.setNextItemWidth(90f);
            ImGui.dragFloat("Col H##prCH", prColH.getData(), 0.5f, 1f, 512f);

            ImGui.setNextItemWidth(90f);
            ImGui.dragFloat("Sort Y Offset##prSY", prSortY.getData(), 0.5f, 0f, 128f);

            ImGui.spacing();
            ImGui.separator();
            renderPropPreview();
            ImGui.separator();
            ImGui.spacing();

            boolean canImport = prPreviewTex != null;
            if (!canImport) ImGui.beginDisabled();
            ImGuiTheme.pushAccentButton();
            if (ImGui.button("Import Prop", 140f, 28f)) {
                if (executePropImport()) {
                    ImGui.closeCurrentPopup();
                }
            }
            ImGuiTheme.popAccentButton();
            if (!canImport) ImGui.endDisabled();

            ImGui.sameLine();
            if (ImGui.button("Annulla##prCancel", 100f, 28f)) {
                ImGui.closeCurrentPopup();
            }
            ImGui.endPopup();
        }
    }

    private void renderPropPreview() {
        if (prPreviewTex == null) {
            ImGui.textDisabled("Seleziona un file .png per l'anteprima del Prop e del suo collider.");
            return;
        }
        int imgW = prPreviewTex.getWidth();
        int imgH = prPreviewTex.getHeight();
        ImGui.textColored(0.95f, 0.72f, 0.25f, 1f, "Anteprima Prop: " + imgW + "x" + imgH + " px");

        float maxW = 280f;
        float maxH = 190f;
        float scale = Math.min(maxW / imgW, maxH / imgH);
        if (scale > 6f) scale = 6f;
        float drawW = imgW * scale;
        float drawH = imgH * scale;

        ImVec2 pos = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();
        dl.addRectFilled(pos.x, pos.y, pos.x + drawW, pos.y + drawH, ImGui.getColorU32(0.10f, 0.11f, 0.13f, 1f));
        ImGui.image(prPreviewTex.getTextureObjectHandle(), drawW, drawH, 0f, 0f, 1f, 1f);

        if (prSolid.get()) {
            // Coordinate LibGDX (Y dal basso) convertite in coordinate schermo ImGui (Y dall'alto)
            float cx0 = pos.x + prColOffX.get() * scale;
            float cy1 = pos.y + (imgH - prColOffY.get()) * scale;
            float cx1 = cx0 + prColW.get() * scale;
            float cy0 = cy1 - prColH.get() * scale;
            dl.addRectFilled(cx0, cy0, cx1, cy1, ImGui.getColorU32(0.98f, 0.45f, 0.20f, 0.28f));
            dl.addRect(cx0, cy0, cx1, cy1, ImGui.getColorU32(0.98f, 0.55f, 0.22f, 0.95f), 0f, 0, 2f);
        }
    }

    private void renderProjectSettingsModal() {
        if (requestOpenSettings) {
            ImGui.openPopup("Project Settings");
            requestOpenSettings = false;
        }
        settingsPopupActive = false;
        if (ImGui.beginPopupModal("Project Settings", ImGuiWindowFlags.AlwaysAutoResize)) {
            settingsPopupActive = true;
            if (requestCloseAll) {
                ImGui.closeCurrentPopup();
                ImGui.endPopup();
                return;
            }

            ProjectConfig cfg = callbacks.getProjectConfig();
            ImGui.textColored(0.95f, 0.72f, 0.25f, 1f, "Workspace & Generali");
            ImGui.separator();
            ImGui.setNextItemWidth(260f);
            ImGui.inputText("Nome Progetto##cfgName", cfgName);
            ImGui.setNextItemWidth(100f);
            ImGui.inputInt("Tile Size Default##cfgTs", cfgTileSize);
            if (cfgTileSize.get() < 4) cfgTileSize.set(4);
            ImGui.checkbox("Includi Starter Pack procedurale integrato", cfgIncludeStarter);

            ImGui.spacing();
            ImGui.textColored(0.95f, 0.72f, 0.25f, 1f, "External Play / Run Command");
            ImGui.separator();
            ImGui.setNextItemWidth(310f);
            ImGui.inputText("Working Dir##cfgDir", cfgRunDir);
            ImGui.sameLine();
            if (ImGui.button("Browse...##cfgDirBtn", 84f, 0f)) {
                String folder = FileDialogHelper.selectFolder("Select Target Game Folder", cfgRunDir.get());
                if (folder != null) cfgRunDir.set(folder);
            }
            ImGui.setNextItemWidth(402f);
            ImGui.inputText("Run Command##cfgCmd", cfgRunCmd);
            ImGui.textDisabled("Es: gradlew.bat :lwjgl3:run --args=\"--map {MAP_PATH}\"");

            ImGui.spacing();
            ImGui.textColored(0.95f, 0.72f, 0.25f, 1f, "Asset Importati nel Progetto");
            ImGui.separator();

            boolean removedAny = false;
            if (cfg != null) {
                if (ImGui.beginChild("##ProjectAssetsList", 470f, 130f, true)) {
                    float removeBtnW = 72f;
                    float availW = ImGui.getContentRegionAvailX();
                    float labelMaxW = Math.max(120f, availW - removeBtnW - 12f);

                    ImGui.textColored(0.85f, 0.86f, 0.90f, 1f, "Tilesets (" + cfg.tilesets.size + "):");
                    if (cfg.tilesets.size == 0) {
                        ImGui.textDisabled("  (nessun tileset importato)");
                    }
                    for (int i = 0; i < cfg.tilesets.size; i++) {
                        ProjectConfig.TilesetSource ts = cfg.tilesets.get(i);
                        String shortFile = extractFileName(ts.path);
                        String label = ellipsizeText(ts.name + " (" + ts.tileWidth + "x" + ts.tileHeight + ")  -  " + shortFile, labelMaxW);
                        ImGui.alignTextToFramePadding();
                        ImGui.bullet();
                        ImGui.sameLine();
                        ImGui.text(label);
                        if (ImGui.isItemHovered()) ImGui.setTooltip(ts.path);
                        ImGui.sameLine(availW - removeBtnW);
                        if (ImGui.button("Rimuovi##rmTs" + i, removeBtnW, 22f)) {
                            cfg.tilesets.removeIndex(i);
                            removedAny = true;
                            break;
                        }
                    }

                    ImGui.spacing();
                    ImGui.textColored(0.85f, 0.86f, 0.90f, 1f, "Props (" + cfg.props.size + "):");
                    if (cfg.props.size == 0) {
                        ImGui.textDisabled("  (nessun prop importato)");
                    }
                    for (int i = 0; i < cfg.props.size; i++) {
                        ProjectConfig.PropSource ps = cfg.props.get(i);
                        String shortFile = extractFileName(ps.path);
                        String label = ellipsizeText(ps.name + "  -  " + shortFile, labelMaxW);
                        ImGui.alignTextToFramePadding();
                        ImGui.bullet();
                        ImGui.sameLine();
                        ImGui.text(label);
                        if (ImGui.isItemHovered()) ImGui.setTooltip(ps.path);
                        ImGui.sameLine(availW - removeBtnW);
                        if (ImGui.button("Rimuovi##rmPr" + i, removeBtnW, 22f)) {
                            cfg.props.removeIndex(i);
                            removedAny = true;
                            break;
                        }
                    }
                }
                ImGui.endChild();
            }

            if (removedAny) {
                callbacks.onProjectConfigChanged(true, "Asset rimosso dal progetto");
            }

            ImGui.spacing();
            ImGuiTheme.pushAccentButton();
            if (ImGui.button("Salva Impostazioni", 150f, 28f)) {
                if (cfg != null) {
                    boolean starterChanged = (cfg.includeBuiltInStarter != cfgIncludeStarter.get());
                    cfg.projectName = cfgName.get().trim().isEmpty() ? "Untitled Project" : cfgName.get().trim();
                    cfg.defaultTileSize = Math.max(4, cfgTileSize.get());
                    cfg.includeBuiltInStarter = cfgIncludeStarter.get();
                    cfg.runWorkingDir = cfgRunDir.get().trim();
                    cfg.runCommand = cfgRunCmd.get().trim();
                    callbacks.onProjectConfigChanged(starterChanged, "Impostazioni progetto aggiornate");
                }
                ImGui.closeCurrentPopup();
            }
            ImGuiTheme.popAccentButton();
            ImGui.sameLine();
            if (ImGui.button("Chiudi##cfgClose", 100f, 28f)) {
                ImGui.closeCurrentPopup();
            }
            ImGui.endPopup();
        }
    }

    // =========================================================================
    // LOGICA IMPORTAZIONE & PREVIEW
    // =========================================================================

    private void setTilesetPath(String path) {
        tsPath.set(path);
        FileHandle fh = resolvePreviewFile(path);
        if (fh != null && fh.exists()) {
            tsName.set(fh.nameWithoutExtension());
        }
        refreshTilesetPreviewIfNeeded();
    }

    private void setPropPath(String path) {
        prPath.set(path);
        FileHandle fh = resolvePreviewFile(path);
        if (fh != null && fh.exists()) {
            prName.set(fh.nameWithoutExtension());
        }
        refreshPropPreviewIfNeeded();
        if (prPreviewTex != null) {
            int w = prPreviewTex.getWidth();
            int h = prPreviewTex.getHeight();
            prColOffX.set(Math.max(0f, Math.round(w * 0.1f)));
            prColOffY.set(Math.max(0f, Math.round(h * 0.05f)));
            prColW.set(Math.max(4f, Math.round(w * 0.8f)));
            prColH.set(Math.max(4f, Math.round(h * 0.45f)));
            prSortY.set(Math.max(1f, Math.round(h * 0.1f)));
        }
    }

    private void refreshTilesetPreviewIfNeeded() {
        String p = tsPath.get().trim();
        if (p.equals(tsPreviewLoadedPath)) return;
        disposeTilesetPreview();
        tsPreviewLoadedPath = p;
        FileHandle fh = resolvePreviewFile(p);
        if (fh != null && fh.exists() && !fh.isDirectory()) {
            try {
                tsPreviewTex = new Texture(fh);
                tsPreviewTex.setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
            } catch (Exception e) {
                Gdx.app.error("IMPORT_MODAL", "Impossibile caricare anteprima tileset: " + e.getMessage());
                disposeTilesetPreview();
            }
        }
    }

    private void refreshPropPreviewIfNeeded() {
        String p = prPath.get().trim();
        if (p.equals(prPreviewLoadedPath)) return;
        disposePropPreview();
        prPreviewLoadedPath = p;
        FileHandle fh = resolvePreviewFile(p);
        if (fh != null && fh.exists() && !fh.isDirectory()) {
            try {
                prPreviewTex = new Texture(fh);
                prPreviewTex.setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
            } catch (Exception e) {
                Gdx.app.error("IMPORT_MODAL", "Impossibile caricare anteprima prop: " + e.getMessage());
                disposePropPreview();
            }
        }
    }

    private FileHandle resolvePreviewFile(String path) {
        if (path == null || path.trim().isEmpty()) return null;
        return ProjectLoader.resolveAssetPath(callbacks.getProjectDir(), path.trim());
    }

    private boolean executeTilesetImport() {
        String rawPath = tsPath.get().trim();
        FileHandle fh = resolvePreviewFile(rawPath);
        if (fh == null || !fh.exists()) return false;

        String name = tsName.get().trim().isEmpty() ? fh.nameWithoutExtension() : tsName.get().trim();
        String id = AssetCatalog.sanitizeId(name);
        String savedPath = ProjectLoader.toProjectRelativePath(callbacks.getProjectDir(), fh.file().getAbsolutePath());

        ProjectConfig.TilesetSource src = new ProjectConfig.TilesetSource(
            id, name, savedPath, tsTileW.get(), tsTileH.get(), tsMargin.get(), tsSpacing.get(), tsSkipEmpty.get()
        );

        int beforeCount = callbacks.getCatalog().getTiles().size;
        int imported = callbacks.getCatalog().importTileset(src, fh);
        if (imported <= 0) return false;

        ProjectConfig cfg = callbacks.getProjectConfig();
        if (cfg != null) {
            cfg.ensureArrays();
            cfg.tilesets.add(src);
        }
        String firstId = callbacks.getCatalog().getTiles().size > beforeCount
            ? callbacks.getCatalog().getTiles().get(beforeCount).id
            : null;
        callbacks.onTilesetImported(firstId, imported, name);
        return true;
    }

    private boolean executePropImport() {
        String rawPath = prPath.get().trim();
        FileHandle fh = resolvePreviewFile(rawPath);
        if (fh == null || !fh.exists()) return false;

        String name = prName.get().trim().isEmpty() ? fh.nameWithoutExtension() : prName.get().trim();
        String id = AssetCatalog.sanitizeId(name);
        String savedPath = ProjectLoader.toProjectRelativePath(callbacks.getProjectDir(), fh.file().getAbsolutePath());

        ProjectConfig.PropSource src = new ProjectConfig.PropSource(
            id, name, savedPath, prSolid.get(),
            prColOffX.get(), prColOffY.get(), prColW.get(), prColH.get(), prSortY.get()
        );

        boolean ok = callbacks.getCatalog().importProp(src, fh);
        if (!ok) return false;

        ProjectConfig cfg = callbacks.getProjectConfig();
        if (cfg != null) {
            cfg.ensureArrays();
            cfg.props.add(src);
        }
        callbacks.onPropImported(id, name);
        return true;
    }

    private void disposeTilesetPreview() {
        if (tsPreviewTex != null) {
            tsPreviewTex.dispose();
            tsPreviewTex = null;
        }
        tsPreviewLoadedPath = "";
    }

    private void disposePropPreview() {
        if (prPreviewTex != null) {
            prPreviewTex.dispose();
            prPreviewTex = null;
        }
        prPreviewLoadedPath = "";
    }

    private static String extractFileName(String path) {
        if (path == null || path.trim().isEmpty()) return "";
        String norm = path.replace('\\', '/');
        int slash = norm.lastIndexOf('/');
        return slash >= 0 ? norm.substring(slash + 1) : norm;
    }

    private static String ellipsizeText(String text, float maxWidthPx) {
        if (text == null) return "";
        if (ImGui.calcTextSize(text).x <= maxWidthPx) return text;
        String suffix = "...";
        int lo = 0;
        int hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (ImGui.calcTextSize(text.substring(0, mid) + suffix).x <= maxWidthPx) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return text.substring(0, Math.max(0, lo)) + suffix;
    }

    public boolean isAnyModalOpen() {
        return tilesetPopupActive || propPopupActive || settingsPopupActive;
    }

    @Override
    public void dispose() {
        disposeTilesetPreview();
        disposePropPreview();
    }
}
