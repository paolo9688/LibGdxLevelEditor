package com.github.paolo9688.libgdxleveleditor.model;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ObjectMap;
import com.github.paolo9688.libgdxleveleditor.io.ProjectLoader;

/**
 * Catalogo standalone di Tile, Prop ed Entità.
 * Include uno starter pack pixel-art procedurale integrato (zero dipendenze da asset esterni),
 * predisposto per essere esteso in Fase 2 dall'importatore dinamico PNG.
 */
public class AssetCatalog implements Disposable {

    public static class TileDef {
        public final String id;
        public final String displayName;
        public final String category;
        public final TextureRegion region;

        public TileDef(String id, String displayName, String category, TextureRegion region) {
            this.id = id;
            this.displayName = displayName;
            this.category = category;
            this.region = region;
        }
    }

    public static class PropDef {
        public final String id;
        public final String displayName;
        public final TextureRegion region;
        public final float width;
        public final float height;
        public final float colliderOffsetX;
        public final float colliderOffsetY;
        public final float colliderWidth;
        public final float colliderHeight;
        public final float sortYOffset;

        public PropDef(String id, String displayName, TextureRegion region,
                       float colliderOffsetX, float colliderOffsetY,
                       float colliderWidth, float colliderHeight,
                       float sortYOffset) {
            this.id = id;
            this.displayName = displayName;
            this.region = region;
            this.width = region.getRegionWidth();
            this.height = region.getRegionHeight();
            this.colliderOffsetX = colliderOffsetX;
            this.colliderOffsetY = colliderOffsetY;
            this.colliderWidth = colliderWidth;
            this.colliderHeight = colliderHeight;
            this.sortYOffset = sortYOffset;
        }
    }

    public static class EntityDef {
        public final String id;
        public final String displayName;
        public final TextureRegion icon;
        public final float drawWidth;
        public final float drawHeight;
        public final Array<LevelData.CustomProperty> defaultProperties;

        public EntityDef(String id, String displayName, TextureRegion icon, float drawWidth, float drawHeight) {
            this(id, displayName, icon, drawWidth, drawHeight, null);
        }

        public EntityDef(String id, String displayName, TextureRegion icon, float drawWidth, float drawHeight,
                         Array<LevelData.CustomProperty> defaultProperties) {
            this.id = id;
            this.displayName = displayName;
            this.icon = icon;
            this.drawWidth = drawWidth;
            this.drawHeight = drawHeight;
            this.defaultProperties = new Array<>();
            if (defaultProperties != null) {
                for (int i = 0; i < defaultProperties.size; i++) {
                    this.defaultProperties.add(defaultProperties.get(i).copy());
                }
            }
        }
    }

    private final Array<Texture> ownedTextures = new Array<>();
    private final Array<TileDef> tiles = new Array<>();
    private final ObjectMap<String, TileDef> tileMap = new ObjectMap<>();

    private final Array<PropDef> props = new Array<>();
    private final ObjectMap<String, PropDef> propMap = new ObjectMap<>();

    private final Array<EntityDef> entities = new Array<>();
    private final ObjectMap<String, EntityDef> entityMap = new ObjectMap<>();

    public AssetCatalog() {
        buildBuiltInStarterTiles();
        buildBuiltInStarterProps();
        buildBuiltInStarterEntities();
    }

    /**
     * Ricostruisce completamente il catalogo a partire da un {@link ProjectConfig},
     * liberando le texture precedenti in modo sicuro.
     */
    public void reloadFromProject(ProjectConfig config, FileHandle projectDir) {
        dispose();
        boolean includeStarter = (config == null || config.includeBuiltInStarter);
        if (includeStarter) {
            buildBuiltInStarterTiles();
            buildBuiltInStarterProps();
        }
        buildBuiltInStarterEntities();

        if (config == null) return;
        config.ensureArrays();

        for (int i = 0; i < config.tilesets.size; i++) {
            ProjectConfig.TilesetSource ts = config.tilesets.get(i);
            FileHandle fh = ProjectLoader.resolveAssetPath(projectDir, ts.path);
            importTileset(ts, fh);
        }
        for (int i = 0; i < config.props.size; i++) {
            ProjectConfig.PropSource ps = config.props.get(i);
            FileHandle fh = ProjectLoader.resolveAssetPath(projectDir, ps.path);
            importProp(ps, fh);
        }
        for (int i = 0; i < config.entityTemplates.size; i++) {
            importEntityTemplate(config.entityTemplates.get(i));
        }
    }

    /**
     * Registra un EntityTemplate definito dall'utente generando un badge pixel-art nitido.
     */
    public boolean importEntityTemplate(ProjectConfig.EntityTemplate tpl) {
        if (tpl == null) return false;
        tpl.ensureArrays();
        String id = sanitizeId(tpl.id != null && !tpl.id.trim().isEmpty() ? tpl.id : tpl.name);
        String name = (tpl.name != null && !tpl.name.trim().isEmpty()) ? tpl.name.trim() : id;
        Color fill = parseHexColor(tpl.colorHex, new Color(0.22f, 0.74f, 0.97f, 1f));
        Color accent = new Color(0.96f, 0.96f, 0.99f, 1f);
        Texture tex = makeEntityBadgeShape(fill, accent, tpl.shape);
        registerEntity(new EntityDef(id, name, new TextureRegion(tex), 20f, 20f, tpl.defaultProperties));
        return true;
    }

    public static Color parseHexColor(String hex, Color fallback) {
        if (hex == null) return new Color(fallback);
        String s = hex.trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (s.length() == 6 || s.length() == 8) {
            try {
                return Color.valueOf(s);
            } catch (Exception ignored) {}
        }
        return new Color(fallback);
    }

    /**
     * Importa dinamicamente uno spritesheet PNG tagliandolo in tile secondo la griglia configurata.
     *
     * @return numero di tile importati (0 se file mancante o non valido)
     */
    public int importTileset(ProjectConfig.TilesetSource src, FileHandle file) {
        if (src == null || file == null || !file.exists()) {
            Gdx.app.error("ASSET_CATALOG", "Tileset PNG non trovato: " + (file != null ? file.path() : "null"));
            return 0;
        }
        Pixmap pm = null;
        try {
            pm = new Pixmap(file);
            int imgW = pm.getWidth();
            int imgH = pm.getHeight();
            int tw = Math.max(1, src.tileWidth);
            int th = Math.max(1, src.tileHeight);
            int margin = Math.max(0, src.margin);
            int spacing = Math.max(0, src.spacing);

            Texture tex = new Texture(pm);
            tex.setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
            ownedTextures.add(tex);

            String baseId = sanitizeId(src.id != null && !src.id.trim().isEmpty() ? src.id : src.name);
            String category = (src.name != null && !src.name.trim().isEmpty()) ? src.name.trim() : baseId;

            int imported = 0;
            int row = 0;
            for (int y = margin; y + th <= imgH; y += th + spacing) {
                int col = 0;
                for (int x = margin; x + tw <= imgW; x += tw + spacing) {
                    if (!src.skipTransparent || !isRegionFullyTransparent(pm, x, y, tw, th)) {
                        String tileId = baseId + "_" + col + "_" + row;
                        String displayName = category + " [" + col + "," + row + "]";
                        TextureRegion region = new TextureRegion(tex, x, y, tw, th);
                        registerTile(tileId, displayName, category, region);
                        imported++;
                    }
                    col++;
                }
                row++;
            }
            Gdx.app.log("ASSET_CATALOG", "Importati " + imported + " tile da " + file.name() + " (" + tw + "x" + th + ")");
            return imported;
        } catch (Exception e) {
            Gdx.app.error("ASSET_CATALOG", "Errore import tileset " + file.path() + ": " + e.getMessage());
            return 0;
        } finally {
            if (pm != null) pm.dispose();
        }
    }

    /**
     * Importa dinamicamente un singolo sprite PNG come Prop con collider configurabile.
     *
     * @return true se l'importazione è riuscita
     */
    public boolean importProp(ProjectConfig.PropSource src, FileHandle file) {
        if (src == null || file == null || !file.exists()) {
            Gdx.app.error("ASSET_CATALOG", "Prop PNG non trovato: " + (file != null ? file.path() : "null"));
            return false;
        }
        try {
            Texture tex = new Texture(file);
            tex.setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
            ownedTextures.add(tex);

            String propId = sanitizeId(src.id != null && !src.id.trim().isEmpty() ? src.id : src.name);
            String displayName = (src.name != null && !src.name.trim().isEmpty()) ? src.name.trim() : propId;
            float cw = src.colliderWidth > 0f ? src.colliderWidth : tex.getWidth();
            float ch = src.colliderHeight > 0f ? src.colliderHeight : Math.max(8f, tex.getHeight() * 0.4f);

            registerProp(new PropDef(
                propId, displayName, new TextureRegion(tex),
                src.colliderOffsetX, src.colliderOffsetY,
                cw, ch, src.sortYOffset
            ));
            Gdx.app.log("ASSET_CATALOG", "Importato prop '" + displayName + "' (" + tex.getWidth() + "x" + tex.getHeight() + ")");
            return true;
        } catch (Exception e) {
            Gdx.app.error("ASSET_CATALOG", "Errore import prop " + file.path() + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * Verifica se un sotto-rettangolo di un Pixmap ha tutti i pixel con alpha == 0.
     */
    public static boolean isRegionFullyTransparent(Pixmap pm, int rx, int ry, int rw, int rh) {
        for (int y = ry; y < ry + rh; y++) {
            for (int x = rx; x < rx + rw; x++) {
                int pixel = pm.getPixel(x, y);
                if ((pixel & 0x000000FF) != 0) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Normalizza un nome libero in un identificatore sicuro per JSON/ID.
     */
    public static String sanitizeId(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "asset";
        String s = raw.trim().toLowerCase().replaceAll("[^a-z0-9_]+", "_");
        s = s.replaceAll("^_+|_+$", "");
        return s.isEmpty() ? "asset" : s;
    }

    private Texture createTextureFromPixmap(Pixmap pm) {
        Texture tex = new Texture(pm);
        tex.setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
        pm.dispose();
        ownedTextures.add(tex);
        return tex;
    }

    public void registerTile(String id, String displayName, String category, TextureRegion region) {
        TileDef def = new TileDef(id, displayName, category, region);
        TileDef existing = tileMap.put(id, def);
        if (existing != null) {
            int idx = tiles.indexOf(existing, true);
            if (idx >= 0) {
                tiles.set(idx, def);
                return;
            }
        }
        tiles.add(def);
    }

    public void registerProp(PropDef def) {
        PropDef existing = propMap.put(def.id, def);
        if (existing != null) {
            int idx = props.indexOf(existing, true);
            if (idx >= 0) {
                props.set(idx, def);
                return;
            }
        }
        props.add(def);
    }

    public void registerEntity(EntityDef def) {
        EntityDef existing = entityMap.put(def.id, def);
        if (existing != null) {
            int idx = entities.indexOf(existing, true);
            if (idx >= 0) {
                entities.set(idx, def);
                return;
            }
        }
        entities.add(def);
    }

    // =========================================================================
    // STARTER PACK PROCEDURALE PIXEL-ART (100% AUTOCONTENUTO)
    // =========================================================================

    private void buildBuiltInStarterTiles() {
        registerTile("grass", "Grass", "Terrain", new TextureRegion(makeNoiseTile(
            new Color(0.24f, 0.56f, 0.25f, 1f),
            new Color(0.29f, 0.64f, 0.28f, 1f),
            new Color(0.19f, 0.48f, 0.21f, 1f), 11
        )));
        registerTile("grass_flowers", "Grass Flowers", "Terrain", new TextureRegion(makeFlowerGrassTile()));
        registerTile("dirt_path", "Dirt Path", "Paths", new TextureRegion(makeNoiseTile(
            new Color(0.76f, 0.59f, 0.39f, 1f),
            new Color(0.83f, 0.67f, 0.46f, 1f),
            new Color(0.65f, 0.49f, 0.31f, 1f), 23
        )));
        registerTile("cobble", "Cobblestone", "Paths", new TextureRegion(makeBrickTile(
            new Color(0.52f, 0.54f, 0.58f, 1f),
            new Color(0.41f, 0.43f, 0.48f, 1f),
            new Color(0.28f, 0.30f, 0.34f, 1f)
        )));
        registerTile("water", "Water", "Water", new TextureRegion(makeWaterTile()));
        registerTile("sand", "Sand", "Terrain", new TextureRegion(makeNoiseTile(
            new Color(0.89f, 0.80f, 0.55f, 1f),
            new Color(0.95f, 0.87f, 0.63f, 1f),
            new Color(0.79f, 0.70f, 0.46f, 1f), 37
        )));
        registerTile("stone_wall", "Stone Wall", "Walls", new TextureRegion(makeBrickTile(
            new Color(0.36f, 0.38f, 0.44f, 1f),
            new Color(0.26f, 0.28f, 0.33f, 1f),
            new Color(0.15f, 0.16f, 0.20f, 1f)
        )));
        registerTile("wood_floor", "Wood Planks", "Interior", new TextureRegion(makeWoodFloorTile()));
    }

    private Texture makeNoiseTile(Color base, Color light, Color dark, int seed) {
        Pixmap pm = new Pixmap(16, 16, Pixmap.Format.RGBA8888);
        pm.setColor(base);
        pm.fill();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int h = (x * 37 + y * 17 + seed * 13) & 31;
                if (h == 3 || h == 19) {
                    pm.setColor(light);
                    pm.drawPixel(x, y);
                } else if (h == 7 || h == 29) {
                    pm.setColor(dark);
                    pm.drawPixel(x, y);
                }
            }
        }
        return createTextureFromPixmap(pm);
    }

    private Texture makeFlowerGrassTile() {
        Pixmap pm = new Pixmap(16, 16, Pixmap.Format.RGBA8888);
        pm.setColor(0.24f, 0.56f, 0.25f, 1f);
        pm.fill();
        pm.setColor(0.29f, 0.64f, 0.28f, 1f);
        pm.drawPixel(3, 4); pm.drawPixel(11, 10); pm.drawPixel(6, 13);
        // Piccoli fiori gialli e bianchi
        pm.setColor(0.98f, 0.85f, 0.25f, 1f);
        pm.fillRectangle(4, 5, 2, 2);
        pm.setColor(0.95f, 0.95f, 0.98f, 1f);
        pm.fillRectangle(11, 3, 2, 2);
        pm.setColor(0.92f, 0.45f, 0.48f, 1f);
        pm.fillRectangle(9, 11, 2, 2);
        return createTextureFromPixmap(pm);
    }

    private Texture makeWaterTile() {
        Pixmap pm = new Pixmap(16, 16, Pixmap.Format.RGBA8888);
        pm.setColor(0.16f, 0.52f, 0.82f, 1f);
        pm.fill();
        pm.setColor(0.28f, 0.66f, 0.92f, 1f);
        pm.fillRectangle(2, 4, 5, 1);
        pm.fillRectangle(9, 10, 5, 1);
        pm.setColor(0.12f, 0.42f, 0.70f, 1f);
        pm.fillRectangle(3, 5, 4, 1);
        pm.fillRectangle(10, 11, 4, 1);
        return createTextureFromPixmap(pm);
    }

    private Texture makeBrickTile(Color light, Color mid, Color grout) {
        Pixmap pm = new Pixmap(16, 16, Pixmap.Format.RGBA8888);
        pm.setColor(grout);
        pm.fill();
        for (int row = 0; row < 4; row++) {
            int offset = (row % 2) * 4;
            for (int col = -1; col < 3; col++) {
                int bx = col * 8 + offset + 1;
                int by = row * 4 + 1;
                pm.setColor(mid);
                pm.fillRectangle(bx, by, 7, 3);
                pm.setColor(light);
                pm.fillRectangle(bx, by, 7, 1);
            }
        }
        return createTextureFromPixmap(pm);
    }

    private Texture makeWoodFloorTile() {
        Pixmap pm = new Pixmap(16, 16, Pixmap.Format.RGBA8888);
        pm.setColor(0.56f, 0.36f, 0.21f, 1f);
        pm.fill();
        pm.setColor(0.42f, 0.25f, 0.14f, 1f);
        for (int y = 0; y < 16; y += 4) {
            pm.drawLine(0, y, 15, y);
        }
        pm.drawLine(7, 0, 7, 3);
        pm.drawLine(12, 4, 12, 7);
        pm.drawLine(4, 8, 4, 11);
        pm.drawLine(10, 12, 10, 15);
        return createTextureFromPixmap(pm);
    }

    private void buildBuiltInStarterProps() {
        registerProp(new PropDef("tree", "Oak Tree", new TextureRegion(makeTreeProp()), 10f, 4f, 12f, 10f, 6f));
        registerProp(new PropDef("crate", "Wooden Crate", new TextureRegion(makeCrateProp()), 1f, 1f, 14f, 12f, 2f));
        registerProp(new PropDef("rock", "Boulder", new TextureRegion(makeRockProp()), 2f, 2f, 12f, 10f, 2f));
        registerProp(new PropDef("house", "Cottage", new TextureRegion(makeHouseProp()), 6f, 4f, 52f, 34f, 6f));
    }

    private Texture makeTreeProp() {
        Pixmap pm = new Pixmap(32, 48, Pixmap.Format.RGBA8888);
        // Ombra a terra
        pm.setColor(0f, 0f, 0f, 0.35f);
        pm.fillCircle(16, 42, 8);
        // Tronco
        pm.setColor(0.08f, 0.05f, 0.10f, 1f);
        pm.fillRectangle(12, 28, 8, 15);
        pm.setColor(0.48f, 0.28f, 0.16f, 1f);
        pm.fillRectangle(13, 29, 6, 13);
        // Chioma
        pm.setColor(0.08f, 0.05f, 0.10f, 1f);
        pm.fillCircle(16, 17, 13);
        pm.setColor(0.14f, 0.44f, 0.22f, 1f);
        pm.fillCircle(16, 18, 11);
        pm.setColor(0.22f, 0.62f, 0.26f, 1f);
        pm.fillCircle(15, 14, 9);
        pm.setColor(0.36f, 0.76f, 0.32f, 1f);
        pm.fillCircle(13, 11, 5);
        return createTextureFromPixmap(pm);
    }

    private Texture makeCrateProp() {
        Pixmap pm = new Pixmap(16, 16, Pixmap.Format.RGBA8888);
        pm.setColor(0.08f, 0.05f, 0.10f, 1f);
        pm.fillRectangle(1, 2, 14, 12);
        pm.setColor(0.68f, 0.42f, 0.22f, 1f);
        pm.fillRectangle(2, 3, 12, 10);
        pm.setColor(0.22f, 0.24f, 0.29f, 1f);
        pm.fillRectangle(2, 3, 2, 10);
        pm.fillRectangle(12, 3, 2, 10);
        pm.fillRectangle(6, 6, 4, 3);
        pm.setColor(0.38f, 0.20f, 0.11f, 1f);
        pm.drawLine(4, 7, 11, 7);
        return createTextureFromPixmap(pm);
    }

    private Texture makeRockProp() {
        Pixmap pm = new Pixmap(16, 16, Pixmap.Format.RGBA8888);
        pm.setColor(0.08f, 0.05f, 0.10f, 1f);
        pm.fillCircle(8, 9, 6);
        pm.setColor(0.42f, 0.45f, 0.50f, 1f);
        pm.fillCircle(8, 9, 5);
        pm.setColor(0.60f, 0.64f, 0.70f, 1f);
        pm.fillCircle(7, 7, 3);
        return createTextureFromPixmap(pm);
    }

    private Texture makeHouseProp() {
        Pixmap pm = new Pixmap(64, 64, Pixmap.Format.RGBA8888);
        // Pareti legno
        pm.setColor(0.08f, 0.05f, 0.10f, 1f);
        pm.fillRectangle(6, 28, 52, 32);
        pm.setColor(0.66f, 0.44f, 0.27f, 1f);
        pm.fillRectangle(8, 30, 48, 28);
        // Porta
        pm.setColor(0.38f, 0.22f, 0.12f, 1f);
        pm.fillRectangle(26, 42, 12, 16);
        // Finestre
        pm.setColor(0.25f, 0.62f, 0.90f, 1f);
        pm.fillRectangle(13, 38, 8, 8);
        pm.fillRectangle(43, 38, 8, 8);
        // Tetto blu
        pm.setColor(0.08f, 0.05f, 0.10f, 1f);
        pm.fillTriangle(2, 32, 32, 4, 62, 32);
        pm.setColor(0.18f, 0.42f, 0.72f, 1f);
        pm.fillTriangle(5, 30, 32, 7, 59, 30);
        return createTextureFromPixmap(pm);
    }

    private void buildBuiltInStarterEntities() {
        registerEntity(new EntityDef("player_spawn", "Player Spawn", new TextureRegion(makeEntityBadge(
            new Color(0.18f, 0.72f, 0.45f, 1f), new Color(0.95f, 0.95f, 0.98f, 1f), true
        )), 20f, 20f));
        registerEntity(new EntityDef("enemy_spawn", "Enemy Spawn", new TextureRegion(makeEntityBadge(
            new Color(0.84f, 0.26f, 0.26f, 1f), new Color(0.98f, 0.85f, 0.30f, 1f), false
        )), 20f, 20f));
        registerEntity(new EntityDef("npc_spawn", "NPC / Trigger", new TextureRegion(makeEntityBadge(
            new Color(0.26f, 0.56f, 0.90f, 1f), new Color(0.96f, 0.96f, 1.00f, 1f), false
        )), 20f, 20f));
    }

    private Texture makeEntityBadge(Color fill, Color accent, boolean star) {
        return makeEntityBadgeShape(fill, accent, star ? "STAR" : "CIRCLE");
    }

    private Texture makeEntityBadgeShape(Color fill, Color accent, String shape) {
        String s = shape != null ? shape.trim().toUpperCase() : "CIRCLE";
        Pixmap pm = new Pixmap(24, 24, Pixmap.Format.RGBA8888);
        pm.setColor(0.08f, 0.06f, 0.10f, 1f);
        if ("SQUARE".equals(s)) {
            pm.fillRectangle(3, 3, 18, 18);
            pm.setColor(fill);
            pm.fillRectangle(5, 5, 14, 14);
            pm.setColor(accent);
            pm.fillRectangle(9, 9, 6, 6);
        } else if ("DIAMOND".equals(s)) {
            pm.fillTriangle(12, 2, 22, 12, 12, 22);
            pm.fillTriangle(12, 2, 2, 12, 12, 22);
            pm.setColor(fill);
            pm.fillTriangle(12, 4, 20, 12, 12, 20);
            pm.fillTriangle(12, 4, 4, 12, 12, 20);
            pm.setColor(accent);
            pm.fillCircle(12, 12, 3);
        } else {
            pm.fillCircle(12, 12, 10);
            pm.setColor(fill);
            pm.fillCircle(12, 12, 8);
            pm.setColor(accent);
            if ("STAR".equals(s)) {
                pm.fillRectangle(10, 6, 4, 12);
                pm.fillRectangle(6, 10, 12, 4);
            } else {
                pm.fillCircle(12, 12, 4);
            }
        }
        return createTextureFromPixmap(pm);
    }

    public Array<TileDef> getTiles() { return tiles; }
    public TileDef getTile(String id) { return id != null ? tileMap.get(id) : null; }
    public Array<PropDef> getProps() { return props; }
    public PropDef getProp(String id) { return id != null ? propMap.get(id) : null; }
    public Array<EntityDef> getEntities() { return entities; }
    public EntityDef getEntity(String id) { return id != null ? entityMap.get(id) : null; }

    @Override
    public void dispose() {
        for (int i = 0; i < ownedTextures.size; i++) {
            ownedTextures.get(i).dispose();
        }
        ownedTextures.clear();
        tiles.clear();
        tileMap.clear();
        props.clear();
        propMap.clear();
        entities.clear();
        entityMap.clear();
    }
}
