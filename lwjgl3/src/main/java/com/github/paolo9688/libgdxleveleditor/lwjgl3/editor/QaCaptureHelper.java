package com.github.paolo9688.libgdxleveleditor.lwjgl3.editor;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;

import java.io.File;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;

/**
 * Helper per il protocollo di collaudo visivo (Agentic Visual QA) di LibGdxLevelEditor.
 */
public class QaCaptureHelper {
    public static final String DEFAULT_AGENT_SCREENSHOT_DIR = "C:\\Users\\Paolo\\Pictures\\Agent";

    public interface EditorActions {
        void selectTool(String toolName);
        void selectLayer(String layerName);
        void toggleLayerVisibility(String layerName);
        void toggleGrid();
        void selectFirstProp();

        // Fase 2 — Importatore Dinamico Asset & Project Workspace
        default void openImportTilesetModal(String pngPath) {}
        default void confirmImportTileset() {}
        default void openImportPropModal(String pngPath) {}
        default void confirmImportProp() {}
        default void openProjectSettingsModal() {}
        default void closeModals() {}
        default void saveProjectTo(String path) {}

        // Fase 3 — Layer Dinamici & Entity Templates
        default void addDynamicLayer(String name, String type) {}
        default void moveLayerUp(int index) {}
        default void moveLayerDown(int index) {}
        default void renameLayer(int index, String newName) {}
        default void openEntityTemplatesModal() {}
        default void addEntityTemplate(String name, String hexColor, String shape, String propsSpec) {}
        default void selectFirstEntity() {}
        default void setSelectedEntityProperty(String key, String value) {}

        // Fase 4 — External Play / Run Command
        default void setRunCommand(String command) {}
        default void triggerRunCommand() {}
        default void closeRunConsole() {}
    }

    private final Deque<String> actionQueue = new ArrayDeque<>();
    private int waitFramesRemaining = 0;
    private boolean qaModeActive = false;

    public QaCaptureHelper() {
        String rawActions = System.getProperty("qa.actions", "").trim();
        if (!rawActions.isEmpty()) {
            qaModeActive = true;
            for (String p : rawActions.split(",")) {
                String trimmed = p.trim();
                if (!trimmed.isEmpty()) actionQueue.addLast(trimmed);
            }
            Gdx.app.log("QA_CAPTURE", "Modalita QA attiva con " + actionQueue.size() + " azioni: " + rawActions);
        }
    }

    public void afterFrameRendered(EditorActions actions) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.F12)) {
            String ts = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
            captureFramebuffer("leveleditor_" + ts + ".png");
        }
        if (!qaModeActive) return;

        if (waitFramesRemaining > 0) {
            waitFramesRemaining--;
            return;
        }
        if (actionQueue.isEmpty()) return;

        String cmd = actionQueue.pollFirst();
        if (cmd == null) return;

        Gdx.app.log("QA_CAPTURE", "Eseguo azione QA: " + cmd);
        String upper = cmd.toUpperCase();

        if (upper.startsWith("WAIT:")) {
            try {
                waitFramesRemaining = Math.max(1, Integer.parseInt(cmd.substring(5).trim()));
            } catch (NumberFormatException e) {
                waitFramesRemaining = 10;
            }
        } else if (upper.startsWith("CAPTURE:")) {
            captureFramebuffer(cmd.substring(8).trim());
        } else if (upper.startsWith("TOOL:")) {
            actions.selectTool(cmd.substring(5).trim());
        } else if (upper.startsWith("LAYER:")) {
            actions.selectLayer(cmd.substring(6).trim());
        } else if (upper.startsWith("TOGGLE_LAYER:")) {
            actions.toggleLayerVisibility(cmd.substring(13).trim());
        } else if ("TOGGLE_GRID".equals(upper)) {
            actions.toggleGrid();
        } else if ("SELECT_FIRST_PROP".equals(upper)) {
            actions.selectFirstProp();
        } else if (upper.startsWith("OPEN_IMPORT_TILESET:")) {
            actions.openImportTilesetModal(cmd.substring(20).trim());
        } else if ("CONFIRM_IMPORT_TILESET".equals(upper)) {
            actions.confirmImportTileset();
        } else if (upper.startsWith("OPEN_IMPORT_PROP:")) {
            actions.openImportPropModal(cmd.substring(17).trim());
        } else if ("CONFIRM_IMPORT_PROP".equals(upper)) {
            actions.confirmImportProp();
        } else if ("OPEN_PROJECT_SETTINGS".equals(upper)) {
            actions.openProjectSettingsModal();
        } else if ("CLOSE_MODALS".equals(upper)) {
            actions.closeModals();
        } else if (upper.startsWith("SAVE_PROJECT:")) {
            actions.saveProjectTo(cmd.substring(13).trim());
        } else if (upper.startsWith("ADD_LAYER:")) {
            String[] parts = cmd.substring(10).split("\\|");
            if (parts.length >= 2) actions.addDynamicLayer(parts[0].trim(), parts[1].trim());
        } else if (upper.startsWith("MOVE_LAYER_UP:")) {
            try { actions.moveLayerUp(Integer.parseInt(cmd.substring(14).trim())); } catch (NumberFormatException ignored) {}
        } else if (upper.startsWith("MOVE_LAYER_DOWN:")) {
            try { actions.moveLayerDown(Integer.parseInt(cmd.substring(16).trim())); } catch (NumberFormatException ignored) {}
        } else if (upper.startsWith("RENAME_LAYER:")) {
            String[] parts = cmd.substring(13).split("\\|");
            if (parts.length >= 2) {
                try { actions.renameLayer(Integer.parseInt(parts[0].trim()), parts[1].trim()); } catch (NumberFormatException ignored) {}
            }
        } else if ("OPEN_ENTITY_TEMPLATES".equals(upper)) {
            actions.openEntityTemplatesModal();
        } else if (upper.startsWith("ADD_ENTITY_TEMPLATE:")) {
            String[] parts = cmd.substring(20).split("\\|");
            if (parts.length >= 3) {
                String propsSpec = parts.length >= 4 ? parts[3].trim() : "";
                actions.addEntityTemplate(parts[0].trim(), parts[1].trim(), parts[2].trim(), propsSpec);
            }
        } else if ("SELECT_FIRST_ENTITY".equals(upper)) {
            actions.selectFirstEntity();
        } else if (upper.startsWith("SET_ENTITY_PROP:")) {
            String kv = cmd.substring(16).trim();
            int eq = kv.indexOf('=');
            if (eq > 0) {
                actions.setSelectedEntityProperty(kv.substring(0, eq).trim(), kv.substring(eq + 1).trim());
            }
        } else if (upper.startsWith("SET_RUN_CMD:")) {
            actions.setRunCommand(cmd.substring(12).trim());
        } else if ("TRIGGER_RUN".equals(upper)) {
            actions.triggerRunCommand();
        } else if ("CLOSE_RUN_CONSOLE".equals(upper)) {
            actions.closeRunConsole();
        } else if ("QUIT".equals(upper)) {
            Gdx.app.log("QA_CAPTURE", "Sequenza QA completata. Chiusura pulita.");
            Gdx.app.exit();
        }
    }

    public static File captureFramebuffer(String filenameOrPath) {
        int w = Gdx.graphics.getBackBufferWidth();
        int h = Gdx.graphics.getBackBufferHeight();
        if (w <= 0 || h <= 0) return null;

        File candidate = new File(filenameOrPath);
        File outFile = candidate.isAbsolute() ? candidate : new File(DEFAULT_AGENT_SCREENSHOT_DIR, filenameOrPath);
        if (outFile.getParentFile() != null && !outFile.getParentFile().exists()) {
            outFile.getParentFile().mkdirs();
        }

        Pixmap pixmap = Pixmap.createFromFrameBuffer(0, 0, w, h);
        try {
            ByteBuffer pixels = pixmap.getPixels();
            int numBytes = w * h * 4;
            byte[] flipped = new byte[numBytes];
            int bytesPerLine = w * 4;
            for (int y = 0; y < h; y++) {
                pixels.position((h - 1 - y) * bytesPerLine);
                pixels.get(flipped, y * bytesPerLine, bytesPerLine);
            }
            for (int i = 3; i < numBytes; i += 4) {
                flipped[i] = (byte) 255;
            }
            pixels.clear();
            pixels.put(flipped);
            pixels.flip();

            PixmapIO.writePNG(new FileHandle(outFile), pixmap);
            Gdx.app.log("QA_CAPTURE", "Screenshot framebuffer salvato in: " + outFile.getAbsolutePath() + " (" + w + "x" + h + ")");
            return outFile;
        } finally {
            pixmap.dispose();
        }
    }
}
