package com.github.paolo9688.libgdxleveleditor.runtime;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.github.paolo9688.libgdxleveleditor.io.LevelLoader;
import com.github.paolo9688.libgdxleveleditor.io.ProjectLoader;
import com.github.paolo9688.libgdxleveleditor.model.AssetCatalog;
import com.github.paolo9688.libgdxleveleditor.model.LevelData;
import com.github.paolo9688.libgdxleveleditor.model.ProjectConfig;
import com.github.paolo9688.libgdxleveleditor.render.LevelRenderer;

/**
 * Runtime Helper leggero (zero dipendenze da Dear ImGui o LWJGL3) pensato per essere importato
 * o copiato in qualsiasi gioco LibGDX (es. NewRPG) per caricare, renderizzare e interrogare
 * mappe create con LibGdxLevelEditor.
 */
public final class LevelRuntimeHelper {
    private LevelRuntimeHelper() {}

    /**
     * Bundle pronto all'uso contenente progetto, catalogo texture, dati livello e renderer.
     * Ricordarsi di chiamare {@link #dispose()} nel {@code dispose()} dello Screen di gioco.
     */
    public static class LevelBundle implements Disposable {
        public final ProjectConfig project;
        public final AssetCatalog catalog;
        public final LevelData level;
        public final LevelRenderer renderer;

        public LevelBundle(ProjectConfig project, AssetCatalog catalog, LevelData level) {
            this.project = project;
            this.catalog = catalog;
            this.level = level;
            this.renderer = new LevelRenderer(catalog);
        }

        /**
         * Disegna tutti i layer visibili (TILE e PROP con Y-Sorting) nell'ordine configurato nell'editor.
         */
        public void render(SpriteBatch batch, OrthographicCamera camera) {
            renderer.renderAllVisibleLayers(batch, level, camera);
        }

        /**
         * Raccoglie tutti i rettangoli di collisione del livello (sia dai Collision Layer
         * sia dai Prop con {@code solid == true}), pronti per creare corpi Box2D o AABB.
         */
        public Array<Rectangle> collectAllCollisions() {
            Array<Rectangle> out = new Array<>();
            level.ensureArrays();
            for (int li = 0; li < level.layers.size; li++) {
                LevelData.MapLayer layer = level.layers.get(li);
                if (layer.type == LevelData.LayerType.COLLISION && layer.collisions != null) {
                    for (int i = 0; i < layer.collisions.size; i++) {
                        LevelData.CollisionBox c = layer.collisions.get(i);
                        out.add(new Rectangle(c.x, c.y, c.w, c.h));
                    }
                } else if (layer.type == LevelData.LayerType.PROP && layer.props != null) {
                    for (int i = 0; i < layer.props.size; i++) {
                        LevelData.PropPlacement p = layer.props.get(i);
                        if (!p.solid) continue;
                        AssetCatalog.PropDef def = catalog.getProp(p.type);
                        if (def != null && def.colliderWidth > 0f && def.colliderHeight > 0f) {
                            out.add(new Rectangle(
                                p.x + def.colliderOffsetX,
                                p.y + def.colliderOffsetY,
                                def.colliderWidth,
                                def.colliderHeight
                            ));
                        }
                    }
                }
            }
            return out;
        }

        /**
         * Restituisce tutte le entità di un determinato tipo presenti in tutti gli Entity Layer.
         */
        public Array<LevelData.EntitySpawn> findEntitiesByType(String entityType) {
            Array<LevelData.EntitySpawn> result = new Array<>();
            if (entityType == null) return result;
            level.ensureArrays();
            for (int li = 0; li < level.layers.size; li++) {
                LevelData.MapLayer layer = level.layers.get(li);
                if (layer.type == LevelData.LayerType.ENTITY && layer.entities != null) {
                    for (int i = 0; i < layer.entities.size; i++) {
                        LevelData.EntitySpawn e = layer.entities.get(i);
                        if (entityType.equals(e.type)) result.add(e);
                    }
                }
            }
            return result;
        }

        /**
         * Restituisce la prima entità di un determinato tipo (es. {@code "player_spawn"}), oppure {@code null}.
         */
        public LevelData.EntitySpawn findFirstEntity(String entityType) {
            Array<LevelData.EntitySpawn> list = findEntitiesByType(entityType);
            return list.size > 0 ? list.first() : null;
        }

        @Override
        public void dispose() {
            if (catalog != null) catalog.dispose();
        }
    }

    /**
     * Carica un progetto ({@code project.editor.json}) e una mappa JSON insieme,
     * ricostruendo automaticamente tileset, prop ed entity templates nel catalogo.
     */
    public static LevelBundle loadBundle(FileHandle projectFile, FileHandle mapFile) {
        ProjectConfig config = (projectFile != null && projectFile.exists())
            ? ProjectLoader.load(projectFile)
            : new ProjectConfig("Runtime Workspace");
        FileHandle projectDir = (projectFile != null && projectFile.parent() != null)
            ? projectFile.parent()
            : (mapFile != null ? mapFile.parent() : null);

        AssetCatalog catalog = new AssetCatalog();
        catalog.reloadFromProject(config, projectDir);

        LevelData level = LevelLoader.load(mapFile);
        return new LevelBundle(config, catalog, level);
    }

    /**
     * Carica una mappa JSON standalone usando lo starter pack integrato.
     */
    public static LevelBundle loadMapOnly(FileHandle mapFile) {
        return loadBundle(null, mapFile);
    }

    public static String getProperty(LevelData.EntitySpawn entity, String key, String defaultValue) {
        if (entity == null || key == null) return defaultValue;
        String val = entity.getProperty(key);
        return val != null ? val : defaultValue;
    }

    public static int getIntProperty(LevelData.EntitySpawn entity, String key, int defaultValue) {
        String val = getProperty(entity, key, null);
        if (val == null) return defaultValue;
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static float getFloatProperty(LevelData.EntitySpawn entity, String key, float defaultValue) {
        String val = getProperty(entity, key, null);
        if (val == null) return defaultValue;
        try {
            return Float.parseFloat(val.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
