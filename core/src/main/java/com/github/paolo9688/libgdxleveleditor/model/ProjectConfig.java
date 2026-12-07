package com.github.paolo9688.libgdxleveleditor.model;

import com.badlogic.gdx.utils.Array;

/**
 * Configurazione di un Workspace di progetto salvata in {@code project.editor.json}.
 * Memorizza i tileset PNG importati, i prop PNG importati, gli Entity Templates custom,
 * le impostazioni predefinite e il comando esterno per il Play Test ({@code runWorkingDir} / {@code runCommand}).
 */
public class ProjectConfig {
    public int version = 2;
    public String projectName = "Untitled Project";
    public int defaultTileSize = 16;
    public boolean includeBuiltInStarter = true;

    /** Percorso opzionale dell'ultima mappa aperta (relativo al progetto o assoluto). */
    public String lastMapPath = "";

    /** Directory di lavoro per il comando Play (es. cartella root del gioco LibGDX). */
    public String runWorkingDir = "";

    /** Comando esterno da eseguire premendo Play/F5 (supporta {MAP_PATH}). */
    public String runCommand = "";

    public Array<TilesetSource> tilesets = new Array<>();
    public Array<PropSource> props = new Array<>();
    public Array<EntityTemplate> entityTemplates = new Array<>();

    public ProjectConfig() {}

    public ProjectConfig(String projectName) {
        this.projectName = projectName;
    }

    public void ensureArrays() {
        if (tilesets == null) tilesets = new Array<>();
        if (props == null) props = new Array<>();
        if (entityTemplates == null) entityTemplates = new Array<>();
        for (int i = 0; i < entityTemplates.size; i++) {
            entityTemplates.get(i).ensureArrays();
        }
        if (projectName == null || projectName.trim().isEmpty()) projectName = "Untitled Project";
        if (defaultTileSize <= 0) defaultTileSize = 16;
        if (lastMapPath == null) lastMapPath = "";
        if (runWorkingDir == null) runWorkingDir = "";
        if (runCommand == null) runCommand = "";
    }

    /**
     * Definizione di uno spritesheet/tileset PNG importato dinamicamente.
     */
    public static class TilesetSource {
        public String id;
        public String name;
        public String path;
        public int tileWidth = 16;
        public int tileHeight = 16;
        public int margin = 0;
        public int spacing = 0;
        public boolean skipTransparent = true;

        public TilesetSource() {}

        public TilesetSource(String id, String name, String path, int tileWidth, int tileHeight,
                             int margin, int spacing, boolean skipTransparent) {
            this.id = id;
            this.name = name;
            this.path = path;
            this.tileWidth = Math.max(1, tileWidth);
            this.tileHeight = Math.max(1, tileHeight);
            this.margin = Math.max(0, margin);
            this.spacing = Math.max(0, spacing);
            this.skipTransparent = skipTransparent;
        }
    }

    /**
     * Definizione di un Prop PNG importato dinamicamente con collider configurabile.
     */
    public static class PropSource {
        public String id;
        public String name;
        public String path;
        public boolean solid = true;
        public float colliderOffsetX = 0f;
        public float colliderOffsetY = 0f;
        public float colliderWidth = 16f;
        public float colliderHeight = 12f;
        public float sortYOffset = 2f;

        public PropSource() {}

        public PropSource(String id, String name, String path, boolean solid,
                          float colliderOffsetX, float colliderOffsetY,
                          float colliderWidth, float colliderHeight, float sortYOffset) {
            this.id = id;
            this.name = name;
            this.path = path;
            this.solid = solid;
            this.colliderOffsetX = colliderOffsetX;
            this.colliderOffsetY = colliderOffsetY;
            this.colliderWidth = Math.max(1f, colliderWidth);
            this.colliderHeight = Math.max(1f, colliderHeight);
            this.sortYOffset = sortYOffset;
        }
    }

    /**
     * Template di Entità definito dall'utente con badge colorato e proprietà custom di default.
     */
    public static class EntityTemplate {
        public String id;
        public String name;
        public String colorHex = "#38BDF8";
        public String shape = "CIRCLE"; // STAR, CIRCLE, DIAMOND, SQUARE
        public Array<LevelData.CustomProperty> defaultProperties = new Array<>();

        public EntityTemplate() {}

        public EntityTemplate(String id, String name, String colorHex, String shape) {
            this.id = id;
            this.name = name;
            this.colorHex = (colorHex != null && !colorHex.trim().isEmpty()) ? colorHex.trim() : "#38BDF8";
            this.shape = (shape != null && !shape.trim().isEmpty()) ? shape.trim().toUpperCase() : "CIRCLE";
        }

        public void ensureArrays() {
            if (defaultProperties == null) defaultProperties = new Array<>();
            if (colorHex == null || colorHex.trim().isEmpty()) colorHex = "#38BDF8";
            if (shape == null || shape.trim().isEmpty()) shape = "CIRCLE";
        }
    }
}
