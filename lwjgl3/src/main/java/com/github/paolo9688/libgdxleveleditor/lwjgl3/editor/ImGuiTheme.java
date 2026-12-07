package com.github.paolo9688.libgdxleveleditor.lwjgl3.editor;

import imgui.ImGui;
import imgui.ImGuiStyle;
import imgui.flag.ImGuiCol;

/**
 * Tema moderno "Warm Dark Charcoal + Amber Gold" per Dear ImGui.
 */
public final class ImGuiTheme {
    private ImGuiTheme() {}

    public static void apply() {
        ImGuiStyle style = ImGui.getStyle();

        style.setWindowPadding(10f, 10f);
        style.setFramePadding(8f, 5f);
        style.setItemSpacing(7f, 6f);
        style.setItemInnerSpacing(5f, 4f);
        style.setScrollbarSize(12f);

        style.setWindowRounding(6f);
        style.setChildRounding(5f);
        style.setFrameRounding(4f);
        style.setPopupRounding(6f);
        style.setScrollbarRounding(6f);
        style.setGrabRounding(4f);
        style.setTabRounding(4f);

        style.setWindowBorderSize(1f);
        style.setFrameBorderSize(0f);
        style.setPopupBorderSize(1f);

        style.setColor(ImGuiCol.Text,                 0.93f, 0.93f, 0.95f, 1.00f);
        style.setColor(ImGuiCol.TextDisabled,         0.52f, 0.52f, 0.57f, 1.00f);
        style.setColor(ImGuiCol.WindowBg,             0.11f, 0.11f, 0.13f, 0.96f);
        style.setColor(ImGuiCol.ChildBg,              0.13f, 0.13f, 0.15f, 0.90f);
        style.setColor(ImGuiCol.PopupBg,              0.12f, 0.12f, 0.14f, 0.98f);
        style.setColor(ImGuiCol.Border,               0.24f, 0.24f, 0.28f, 0.85f);
        style.setColor(ImGuiCol.BorderShadow,         0.00f, 0.00f, 0.00f, 0.00f);

        style.setColor(ImGuiCol.FrameBg,              0.18f, 0.18f, 0.21f, 1.00f);
        style.setColor(ImGuiCol.FrameBgHovered,       0.25f, 0.25f, 0.29f, 1.00f);
        style.setColor(ImGuiCol.FrameBgActive,        0.30f, 0.28f, 0.24f, 1.00f);

        style.setColor(ImGuiCol.TitleBg,              0.10f, 0.10f, 0.12f, 1.00f);
        style.setColor(ImGuiCol.TitleBgActive,        0.13f, 0.13f, 0.16f, 1.00f);
        style.setColor(ImGuiCol.TitleBgCollapsed,     0.10f, 0.10f, 0.12f, 0.75f);
        style.setColor(ImGuiCol.MenuBarBg,            0.10f, 0.10f, 0.12f, 1.00f);

        style.setColor(ImGuiCol.ScrollbarBg,          0.09f, 0.09f, 0.11f, 0.60f);
        style.setColor(ImGuiCol.ScrollbarGrab,        0.26f, 0.26f, 0.30f, 1.00f);
        style.setColor(ImGuiCol.ScrollbarGrabHovered, 0.36f, 0.36f, 0.42f, 1.00f);
        style.setColor(ImGuiCol.ScrollbarGrabActive,  0.90f, 0.66f, 0.24f, 1.00f);

        style.setColor(ImGuiCol.CheckMark,            0.90f, 0.66f, 0.24f, 1.00f);
        style.setColor(ImGuiCol.SliderGrab,           0.90f, 0.66f, 0.24f, 1.00f);
        style.setColor(ImGuiCol.SliderGrabActive,     0.98f, 0.74f, 0.32f, 1.00f);

        style.setColor(ImGuiCol.Button,               0.20f, 0.20f, 0.24f, 1.00f);
        style.setColor(ImGuiCol.ButtonHovered,        0.28f, 0.28f, 0.33f, 1.00f);
        style.setColor(ImGuiCol.ButtonActive,         0.90f, 0.66f, 0.24f, 1.00f);

        style.setColor(ImGuiCol.Header,               0.22f, 0.22f, 0.26f, 1.00f);
        style.setColor(ImGuiCol.HeaderHovered,        0.30f, 0.27f, 0.20f, 1.00f);
        style.setColor(ImGuiCol.HeaderActive,         0.90f, 0.66f, 0.24f, 0.85f);

        style.setColor(ImGuiCol.Separator,            0.24f, 0.24f, 0.28f, 0.80f);
        style.setColor(ImGuiCol.SeparatorHovered,     0.90f, 0.66f, 0.24f, 0.78f);
        style.setColor(ImGuiCol.SeparatorActive,      0.90f, 0.66f, 0.24f, 1.00f);

        style.setColor(ImGuiCol.Tab,                  0.17f, 0.17f, 0.20f, 1.00f);
        style.setColor(ImGuiCol.TabHovered,           0.78f, 0.56f, 0.18f, 0.90f);
        style.setColor(ImGuiCol.TabActive,            0.90f, 0.66f, 0.24f, 1.00f);
        style.setColor(ImGuiCol.TabUnfocused,         0.15f, 0.15f, 0.18f, 1.00f);
        style.setColor(ImGuiCol.TabUnfocusedActive,   0.25f, 0.23f, 0.19f, 1.00f);
    }

    public static void pushAccentButton() {
        ImGui.pushStyleColor(ImGuiCol.Button,        0.85f, 0.62f, 0.20f, 1.00f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.94f, 0.70f, 0.26f, 1.00f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive,  0.76f, 0.54f, 0.16f, 1.00f);
        ImGui.pushStyleColor(ImGuiCol.Text,          0.08f, 0.08f, 0.09f, 1.00f);
    }

    public static void popAccentButton() {
        ImGui.popStyleColor(4);
    }

    public static void pushDangerButton() {
        ImGui.pushStyleColor(ImGuiCol.Button,        0.52f, 0.16f, 0.16f, 1.00f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.68f, 0.20f, 0.20f, 1.00f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive,  0.42f, 0.12f, 0.12f, 1.00f);
        ImGui.pushStyleColor(ImGuiCol.Text,          0.98f, 0.92f, 0.92f, 1.00f);
    }

    public static void popDangerButton() {
        ImGui.popStyleColor(4);
    }
}
