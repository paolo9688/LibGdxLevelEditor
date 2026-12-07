package com.github.paolo9688.libgdxleveleditor.lwjgl3.editor;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;

/**
 * Libreria di pulsanti icona vettoriali nitidi disegnati tramite Dear ImGui ImDrawList.
 */
public final class EditorIcons {
    public enum Icon {
        BRUSH, FILL, ERASER, SELECT, COLLISION, GRID, SAVE
    }

    public static final float ICON_BTN_SIZE = 38f;
    private static final float BTN_ROUNDING = 6f;

    private static final ImVec2 TMP_MIN = new ImVec2();
    private static final ImVec2 TMP_MAX = new ImVec2();
    private static final ImVec2 TMP_TEXT = new ImVec2();

    private EditorIcons() {}

    public static boolean iconButton(String id, Icon icon, boolean active, String tooltip) {
        boolean clicked = ImGui.invisibleButton(id, ICON_BTN_SIZE, ICON_BTN_SIZE);
        boolean hovered = ImGui.isItemHovered();
        boolean held = ImGui.isItemActive();

        ImGui.getItemRectMin(TMP_MIN);
        ImGui.getItemRectMax(TMP_MAX);
        float x0 = TMP_MIN.x, y0 = TMP_MIN.y, x1 = TMP_MAX.x, y1 = TMP_MAX.y;
        float cx = (x0 + x1) * 0.5f;
        float cy = (y0 + y1) * 0.5f;

        ImDrawList dl = ImGui.getWindowDrawList();

        int bgCol;
        if (active) {
            bgCol = hovered ? col(0.32f, 0.24f, 0.10f, 1.0f) : col(0.25f, 0.19f, 0.08f, 1.0f);
        } else if (held) {
            bgCol = col(0.26f, 0.26f, 0.31f, 1.0f);
        } else if (hovered) {
            bgCol = col(0.22f, 0.22f, 0.27f, 1.0f);
        } else {
            bgCol = col(0.15f, 0.15f, 0.18f, 1.0f);
        }
        dl.addRectFilled(x0, y0, x1, y1, bgCol, BTN_ROUNDING);

        if (active) {
            dl.addRect(x0 + 0.5f, y0 + 0.5f, x1 - 0.5f, y1 - 0.5f, col(0.92f, 0.68f, 0.24f, 1.0f), BTN_ROUNDING, 0, 2.0f);
        } else {
            int borderCol = hovered ? col(0.45f, 0.45f, 0.52f, 1.0f) : col(0.26f, 0.26f, 0.31f, 0.85f);
            dl.addRect(x0 + 0.5f, y0 + 0.5f, x1 - 0.5f, y1 - 0.5f, borderCol, BTN_ROUNDING, 0, 1.0f);
        }

        int fgCol;
        if (active) {
            fgCol = col(0.98f, 0.80f, 0.34f, 1.0f);
        } else if (icon == Icon.COLLISION) {
            fgCol = hovered ? col(1.0f, 0.48f, 0.44f, 1.0f) : col(0.90f, 0.36f, 0.32f, 1.0f);
        } else {
            fgCol = hovered ? col(0.98f, 0.98f, 1.0f, 1.0f) : col(0.84f, 0.85f, 0.90f, 1.0f);
        }

        switch (icon) {
            case BRUSH:     drawBrushIcon(dl, cx, cy, fgCol); break;
            case FILL:      drawFillIcon(dl, cx, cy, fgCol); break;
            case ERASER:    drawEraserIcon(dl, cx, cy, fgCol); break;
            case SELECT:    drawSelectIcon(dl, cx, cy, fgCol); break;
            case COLLISION: drawCollisionCubeIcon(dl, cx, cy, fgCol); break;
            case GRID:      drawGridIcon(dl, cx, cy, fgCol); break;
            case SAVE:      drawSaveIcon(dl, cx, cy, fgCol); break;
        }

        if (hovered && tooltip != null && !tooltip.isEmpty()) {
            ImGui.setTooltip(tooltip);
        }
        return clicked;
    }

    public static void toolbarSeparator() {
        ImGui.invisibleButton("##tbSep", 6f, ICON_BTN_SIZE);
        ImGui.getItemRectMin(TMP_MIN);
        ImGui.getItemRectMax(TMP_MAX);
        float mx = (TMP_MIN.x + TMP_MAX.x) * 0.5f;
        ImGui.getWindowDrawList().addLine(mx, TMP_MIN.y + 6f, mx, TMP_MAX.y - 6f, col(0.32f, 0.32f, 0.38f, 0.9f), 1.5f);
    }

    public static boolean playButton(String id, String label, String tooltip) {
        ImGui.calcTextSize(TMP_TEXT, label);
        float w = Math.max(88f, TMP_TEXT.x + 42f);
        boolean clicked = ImGui.invisibleButton(id, w, ICON_BTN_SIZE);
        boolean hovered = ImGui.isItemHovered();
        boolean held = ImGui.isItemActive();

        ImGui.getItemRectMin(TMP_MIN);
        ImGui.getItemRectMax(TMP_MAX);
        float x0 = TMP_MIN.x, y0 = TMP_MIN.y, x1 = TMP_MAX.x, y1 = TMP_MAX.y;
        float cy = (y0 + y1) * 0.5f;

        ImDrawList dl = ImGui.getWindowDrawList();
        int bgCol = held ? col(0.09f, 0.52f, 0.30f, 1f)
            : (hovered ? col(0.16f, 0.78f, 0.47f, 1f) : col(0.12f, 0.66f, 0.39f, 1f));
        dl.addRectFilled(x0, y0, x1, y1, bgCol, BTN_ROUNDING);
        dl.addRect(x0 + 0.5f, y0 + 0.5f, x1 - 0.5f, y1 - 0.5f, col(0.28f, 0.88f, 0.56f, 0.7f), BTN_ROUNDING, 0, 1.0f);

        int white = col(1f, 1f, 1f, 1f);
        float contentW = 12f + 7f + TMP_TEXT.x;
        float startX = x0 + (w - contentW) * 0.5f;

        dl.addTriangleFilled(startX, cy - 6.5f, startX, cy + 6.5f, startX + 11f, cy, white);
        dl.addText(startX + 18f, cy - TMP_TEXT.y * 0.5f, white, label);

        if (hovered && tooltip != null) ImGui.setTooltip(tooltip);
        return clicked;
    }

    private static void drawBrushIcon(ImDrawList dl, float cx, float cy, int c) {
        dl.addLine(cx + 8.5f, cy - 8.5f, cx - 1.0f, cy + 1.0f, c, 3.2f);
        dl.addTriangleFilled(cx - 0.5f, cy + 0.5f, cx - 4.5f, cy + 6.5f, cx - 8.5f, cy + 8.5f, c);
        dl.addCircleFilled(cx - 4.2f, cy + 4.2f, 3.3f, c, 12);
    }

    private static void drawFillIcon(ImDrawList dl, float cx, float cy, int c) {
        dl.addQuad(cx - 7.5f, cy - 1.0f, cx - 0.5f, cy - 8.0f, cx + 6.5f, cy - 1.0f, cx - 0.5f, cy + 6.0f, c, 2.0f);
        dl.addTriangleFilled(cx - 6.0f, cy + 0.5f, cx + 5.0f, cy + 0.5f, cx - 0.5f, cy + 5.5f, c);
        dl.addTriangleFilled(cx + 7.5f, cy + 1.0f, cx + 5.2f, cy + 6.5f, cx + 9.8f, cy + 6.5f, c);
        dl.addCircleFilled(cx + 7.5f, cy + 6.8f, 2.3f, c, 10);
    }

    private static void drawEraserIcon(ImDrawList dl, float cx, float cy, int c) {
        dl.addQuad(cx - 2.0f, cy - 7.5f, cx + 8.0f, cy - 1.5f, cx + 2.0f, cy + 7.5f, cx - 8.0f, cy + 1.5f, c, 2.0f);
        dl.addQuadFilled(cx - 2.0f, cy - 7.5f, cx + 8.0f, cy - 1.5f, cx + 5.0f, cy + 3.0f, cx - 5.0f, cy - 3.0f, c);
        dl.addLine(cx - 8.5f, cy + 8.5f, cx + 8.5f, cy + 8.5f, c, 1.6f);
    }

    private static void drawSelectIcon(ImDrawList dl, float cx, float cy, int c) {
        dl.addTriangleFilled(cx - 5.5f, cy - 8.5f, cx - 5.5f, cy + 6.5f, cx + 6.5f, cy + 1.5f, c);
        dl.addLine(cx - 1.0f, cy + 2.0f, cx + 3.5f, cy + 8.5f, c, 2.6f);
    }

    private static void drawCollisionCubeIcon(ImDrawList dl, float cx, float cy, int c) {
        float s = 6.0f, ox = 3.2f, oy = -3.2f;
        float fx0 = cx - s - ox * 0.5f, fy0 = cy - s - oy * 0.5f;
        float fx1 = cx + s - ox * 0.5f, fy1 = cy + s - oy * 0.5f;
        float bx0 = fx0 + ox, by0 = fy0 + oy;
        float bx1 = fx1 + ox, by1 = fy1 + oy;

        dl.addRect(bx0, by0, bx1, by1, c, 0f, 0, 1.4f);
        dl.addRect(fx0, fy0, fx1, fy1, c, 0f, 0, 1.6f);
        dl.addLine(fx0, fy0, bx0, by0, c, 1.4f);
        dl.addLine(fx1, fy0, bx1, by0, c, 1.4f);
        dl.addLine(fx0, fy1, bx0, by1, c, 1.4f);
        dl.addLine(fx1, fy1, bx1, by1, c, 1.4f);
    }

    private static void drawGridIcon(ImDrawList dl, float cx, float cy, int c) {
        float r = 8.5f;
        dl.addRect(cx - r, cy - r, cx + r, cy + r, c, 1.5f, 0, 1.6f);
        float step = (r * 2f) / 3f;
        dl.addLine(cx - r + step, cy - r, cx - r + step, cy + r, c, 1.3f);
        dl.addLine(cx - r + step * 2f, cy - r, cx - r + step * 2f, cy + r, c, 1.3f);
        dl.addLine(cx - r, cy - r + step, cx + r, cy - r + step, c, 1.3f);
        dl.addLine(cx - r, cy - r + step * 2f, cx + r, cy - r + step * 2f, c, 1.3f);
    }

    private static void drawSaveIcon(ImDrawList dl, float cx, float cy, int c) {
        float r = 8.5f;
        dl.addRect(cx - r, cy - r, cx + r, cy + r, c, 1.5f, 0, 1.7f);
        dl.addRectFilled(cx - 4.5f, cy - r, cx + 4.5f, cy - 2.0f, c, 0.5f);
        dl.addRect(cx - 5.2f, cy + 1.5f, cx + 5.2f, cy + r, c, 0.5f, 0, 1.4f);
    }

    private static int col(float r, float g, float b, float a) {
        return ImGui.colorConvertFloat4ToU32(r, g, b, a);
    }
}
