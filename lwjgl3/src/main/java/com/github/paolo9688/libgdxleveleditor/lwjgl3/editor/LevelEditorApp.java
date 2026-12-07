package com.github.paolo9688.libgdxleveleditor.lwjgl3.editor;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import imgui.ImGui;
import imgui.ImGuiIO;
import imgui.gl3.ImGuiImplGl3;
import imgui.glfw.ImGuiImplGlfw;

/**
 * Applicazione Desktop standalone di LibGdxLevelEditor (LibGDX + Dear ImGui).
 */
public class LevelEditorApp extends Game {
    private final ImGuiImplGlfw imGuiGlfw = new ImGuiImplGlfw();
    private final ImGuiImplGl3 imGuiGl3 = new ImGuiImplGl3();
    private boolean imGuiInitialized = false;

    private QaCaptureHelper qaHelper;
    private LevelEditorScreen editorScreen;

    @Override
    public void create() {
        initImGui();
        qaHelper = new QaCaptureHelper();
        editorScreen = new LevelEditorScreen(this);
        setScreen(editorScreen);
    }

    private void initImGui() {
        if (imGuiInitialized) return;
        ImGui.createContext();
        ImGuiIO io = ImGui.getIO();
        io.setIniFilename(null);
        ImGuiTheme.apply();

        long windowHandle = ((Lwjgl3Graphics) Gdx.graphics).getWindow().getWindowHandle();
        imGuiGlfw.init(windowHandle, true);
        imGuiGl3.init("#version 150");
        imGuiInitialized = true;
    }

    public void beginImGuiFrame() {
        if (!imGuiInitialized) return;
        imGuiGlfw.newFrame();
        imGuiGl3.newFrame();
        ImGui.newFrame();
    }

    public void endImGuiFrame() {
        if (!imGuiInitialized) return;
        ImGui.render();
        imGuiGl3.renderDrawData(ImGui.getDrawData());
    }

    public void stepQaAfterFrame() {
        if (qaHelper != null && editorScreen != null) {
            qaHelper.afterFrameRendered(editorScreen);
        }
    }

    @Override
    public void dispose() {
        if (editorScreen != null) {
            editorScreen.dispose();
            editorScreen = null;
        }
        if (imGuiInitialized) {
            imGuiGl3.shutdown();
            imGuiGlfw.shutdown();
            ImGui.destroyContext();
            imGuiInitialized = false;
        }
        super.dispose();
    }
}
