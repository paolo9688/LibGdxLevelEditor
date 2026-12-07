package com.github.paolo9688.libgdxleveleditor.lwjgl3.editor;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.github.paolo9688.libgdxleveleditor.model.AssetCatalog;
import com.github.paolo9688.libgdxleveleditor.model.LevelData;
import com.github.paolo9688.libgdxleveleditor.model.ProjectConfig;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImInt;
import imgui.type.ImString;

/**
 * Modal Dear ImGui per gestire gli {@link ProjectConfig.EntityTemplate} (Fase 3):
 * creazione, modifica, anteprima badge colorato, proprietà custom di default e rimozione.
 */
public class EntityTemplateModal {

    public interface Callbacks {
        ProjectConfig getProjectConfig();
        AssetCatalog getCatalog();
        void onTemplatesChanged(String selectEntityId, String toastMessage);
    }

    private static final String[] SHAPES = { "CIRCLE", "STAR", "DIAMOND", "SQUARE" };

    private final Callbacks callbacks;

    private boolean requestOpen = false;
    private boolean requestClose = false;
    private boolean popupActive = false;

    private final ImString nameInput = new ImString("Boss Spawn", 64);
    private final float[] colorRgb = { 0.92f, 0.35f, 0.72f };
    private final ImInt shapeIdx = new ImInt(2); // DIAMOND
    private final Array<LevelData.CustomProperty> draftProps = new Array<>();
    private final ImString newPropKey = new ImString("", 48);
    private final ImString newPropVal = new ImString("", 96);

    public EntityTemplateModal(Callbacks callbacks) {
        this.callbacks = callbacks;
        resetDraft();
    }

    private void resetDraft() {
        nameInput.set("Boss Spawn");
        colorRgb[0] = 0.92f;
        colorRgb[1] = 0.35f;
        colorRgb[2] = 0.72f;
        shapeIdx.set(2);
        draftProps.clear();
        draftProps.add(new LevelData.CustomProperty("hp", "100"));
        newPropKey.set("");
        newPropVal.set("");
    }

    public void open() {
        requestOpen = true;
    }

    public void close() {
        requestClose = true;
    }

    public boolean isOpen() {
        return popupActive;
    }

    /**
     * Aggiunge un EntityTemplate programmaticamente (usato anche dal protocollo QA).
     */
    public boolean addTemplateProgrammatic(String name, String hexColor, String shape, String propsSpec) {
        ProjectConfig cfg = callbacks.getProjectConfig();
        if (cfg == null) return false;
        cfg.ensureArrays();

        String cleanName = (name == null || name.trim().isEmpty()) ? "Custom Entity" : name.trim();
        String id = AssetCatalog.sanitizeId(cleanName);
        ProjectConfig.EntityTemplate tpl = new ProjectConfig.EntityTemplate(id, cleanName, hexColor, shape);
        if (propsSpec != null && !propsSpec.trim().isEmpty()) {
            for (String pair : propsSpec.split(";")) {
                int eq = pair.indexOf('=');
                if (eq > 0) {
                    String k = pair.substring(0, eq).trim();
                    String v = pair.substring(eq + 1).trim();
                    if (!k.isEmpty()) tpl.defaultProperties.add(new LevelData.CustomProperty(k, v));
                }
            }
        }
        upsertTemplate(cfg, tpl);
        callbacks.getCatalog().importEntityTemplate(tpl);
        callbacks.onTemplatesChanged(tpl.id, "Creato Entity Template: " + tpl.name);
        return true;
    }

    private void upsertTemplate(ProjectConfig cfg, ProjectConfig.EntityTemplate tpl) {
        for (int i = 0; i < cfg.entityTemplates.size; i++) {
            if (tpl.id.equals(cfg.entityTemplates.get(i).id)) {
                cfg.entityTemplates.set(i, tpl);
                return;
            }
        }
        cfg.entityTemplates.add(tpl);
    }

    public void render() {
        if (requestOpen) {
            ImGui.openPopup("Entity Templates");
            requestOpen = false;
        }
        popupActive = false;
        if (ImGui.beginPopupModal("Entity Templates", ImGuiWindowFlags.AlwaysAutoResize)) {
            popupActive = true;
            if (requestClose) {
                requestClose = false;
                ImGui.closeCurrentPopup();
                ImGui.endPopup();
                return;
            }

            ProjectConfig cfg = callbacks.getProjectConfig();
            if (cfg != null) cfg.ensureArrays();

            ImGui.textColored(0.95f, 0.72f, 0.25f, 1f, "Nuovo / Modifica Entity Template");
            ImGui.separator();

            ImGui.setNextItemWidth(220f);
            ImGui.inputText("Nome##etName", nameInput);
            ImGui.sameLine();
            renderLiveBadgePreview();

            ImGui.setNextItemWidth(220f);
            ImGui.colorEdit3("Colore Badge##etCol", colorRgb);

            ImGui.setNextItemWidth(220f);
            ImGui.combo("Forma##etShape", shapeIdx, SHAPES);

            ImGui.spacing();
            ImGui.text("Proprieta Default (chiave = valore):");
            if (ImGui.beginChild("##DraftProps", 430f, 92f, true)) {
                for (int i = 0; i < draftProps.size; i++) {
                    LevelData.CustomProperty cp = draftProps.get(i);
                    ImString kBuf = new ImString(cp.key, 48);
                    ImString vBuf = new ImString(cp.value, 96);
                    ImGui.setNextItemWidth(135f);
                    if (ImGui.inputText("##dpk" + i, kBuf)) cp.key = kBuf.get();
                    ImGui.sameLine();
                    ImGui.text("=");
                    ImGui.sameLine();
                    ImGui.setNextItemWidth(180f);
                    if (ImGui.inputText("##dpv" + i, vBuf)) cp.value = vBuf.get();
                    ImGui.sameLine();
                    if (ImGui.button("X##dpDel" + i, 24f, 0f)) {
                        draftProps.removeIndex(i);
                        break;
                    }
                }
                ImGui.setNextItemWidth(135f);
                ImGui.inputTextWithHint("##newDpK", "chiave...", newPropKey);
                ImGui.sameLine();
                ImGui.text("=");
                ImGui.sameLine();
                ImGui.setNextItemWidth(180f);
                ImGui.inputTextWithHint("##newDpV", "valore...", newPropVal);
                ImGui.sameLine();
                if (ImGui.button("+##addDp", 24f, 0f)) {
                    String k = newPropKey.get().trim();
                    if (!k.isEmpty()) {
                        draftProps.add(new LevelData.CustomProperty(k, newPropVal.get().trim()));
                        newPropKey.set("");
                        newPropVal.set("");
                    }
                }
            }
            ImGui.endChild();

            ImGui.spacing();
            ImGuiTheme.pushAccentButton();
            if (ImGui.button("Salva Template", 150f, 26f)) {
                saveDraftTemplate();
            }
            ImGuiTheme.popAccentButton();
            ImGui.sameLine();
            if (ImGui.button("Reset Campi", 110f, 26f)) {
                resetDraft();
            }

            ImGui.spacing();
            ImGui.separator();
            ImGui.textColored(0.95f, 0.72f, 0.25f, 1f, "Template Salvati nel Progetto (" + (cfg != null ? cfg.entityTemplates.size : 0) + ")");

            if (cfg != null) {
                if (ImGui.beginChild("##SavedTemplatesList", 430f, 110f, true)) {
                    float availW = ImGui.getContentRegionAvailX();
                    float btnW = 70f;
                    if (cfg.entityTemplates.size == 0) {
                        ImGui.textDisabled("  (nessun template custom: sono attivi i 3 starter)");
                    }
                    for (int i = 0; i < cfg.entityTemplates.size; i++) {
                        ProjectConfig.EntityTemplate t = cfg.entityTemplates.get(i);
                        ImGui.alignTextToFramePadding();
                        ImGui.bullet();
                        ImGui.sameLine();
                        ImGui.text(t.name + " [" + t.shape + "] (" + t.defaultProperties.size + " prop)");
                        ImGui.sameLine(availW - btnW);
                        if (ImGui.button("Rimuovi##rmEt" + i, btnW, 22f)) {
                            cfg.entityTemplates.removeIndex(i);
                            callbacks.onTemplatesChanged(null, "Template rimosso: " + t.name);
                            break;
                        }
                    }
                }
                ImGui.endChild();
            }

            ImGui.spacing();
            if (ImGui.button("Chiudi##etClose", 100f, 26f)) {
                ImGui.closeCurrentPopup();
            }
            ImGui.endPopup();
        }
        requestClose = false;
    }

    private void renderLiveBadgePreview() {
        ImVec2 pos = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();
        float cx = pos.x + 16f;
        float cy = pos.y + 11f;
        int fill = ImGui.getColorU32(colorRgb[0], colorRgb[1], colorRgb[2], 1f);
        int border = ImGui.getColorU32(0.08f, 0.06f, 0.10f, 1f);
        int accent = ImGui.getColorU32(0.96f, 0.96f, 0.99f, 1f);
        String shape = SHAPES[Math.max(0, Math.min(SHAPES.length - 1, shapeIdx.get()))];

        if ("SQUARE".equals(shape)) {
            dl.addRectFilled(cx - 10f, cy - 10f, cx + 10f, cy + 10f, border);
            dl.addRectFilled(cx - 8f, cy - 8f, cx + 8f, cy + 8f, fill);
            dl.addRectFilled(cx - 3f, cy - 3f, cx + 3f, cy + 3f, accent);
        } else if ("DIAMOND".equals(shape)) {
            dl.addQuadFilled(cx, cy - 10f, cx + 10f, cy, cx, cy + 10f, cx - 10f, cy, border);
            dl.addQuadFilled(cx, cy - 8f, cx + 8f, cy, cx, cy + 8f, cx - 8f, cy, fill);
            dl.addCircleFilled(cx, cy, 3f, accent);
        } else {
            dl.addCircleFilled(cx, cy, 10f, border);
            dl.addCircleFilled(cx, cy, 8f, fill);
            if ("STAR".equals(shape)) {
                dl.addRectFilled(cx - 2f, cy - 5f, cx + 2f, cy + 5f, accent);
                dl.addRectFilled(cx - 5f, cy - 2f, cx + 5f, cy + 2f, accent);
            } else {
                dl.addCircleFilled(cx, cy, 3.5f, accent);
            }
        }
        ImGui.dummy(32f, 22f);
    }

    private void saveDraftTemplate() {
        ProjectConfig cfg = callbacks.getProjectConfig();
        if (cfg == null) return;
        cfg.ensureArrays();

        String cleanName = nameInput.get().trim();
        if (cleanName.isEmpty()) cleanName = "Custom Entity";
        String id = AssetCatalog.sanitizeId(cleanName);
        String hex = toHex(colorRgb[0], colorRgb[1], colorRgb[2]);
        String shape = SHAPES[Math.max(0, Math.min(SHAPES.length - 1, shapeIdx.get()))];

        ProjectConfig.EntityTemplate tpl = new ProjectConfig.EntityTemplate(id, cleanName, hex, shape);
        for (int i = 0; i < draftProps.size; i++) {
            LevelData.CustomProperty cp = draftProps.get(i);
            if (cp.key != null && !cp.key.trim().isEmpty()) {
                tpl.defaultProperties.add(new LevelData.CustomProperty(cp.key.trim(), cp.value != null ? cp.value : ""));
            }
        }
        upsertTemplate(cfg, tpl);
        callbacks.getCatalog().importEntityTemplate(tpl);
        callbacks.onTemplatesChanged(tpl.id, "Salvato template: " + tpl.name);
    }

    private static String toHex(float r, float g, float b) {
        Color c = new Color(r, g, b, 1f);
        return "#" + c.toString().substring(0, 6).toUpperCase();
    }
}
