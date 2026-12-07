package com.github.paolo9688.libgdxleveleditor.model;

import com.badlogic.gdx.utils.Array;

/**
 * Modello dati standalone serializzabile in JSON per un livello 2D (v2: Layer Dinamici + Proprietà Custom Entità).
 * Retrocompatibile con i livelli v1 (migrazione automatica in {@link #ensureArrays()}).
 */
public class LevelData {
    public int version = 2;
    public String name = "level_1";
    public int width = 40;
    public int height = 30;
    public int tileSize = 16;

    /** Lista ordinata dal basso verso l'alto (painter's order) dei layer dinamici della mappa. */
    public Array<MapLayer> layers = new Array<>();

    // Campi legacy v1 mantenuti solo per migrazione retrocompatibile in caricamento JSON v1
    public String[] ground;
    public String[] paths;
    public Array<PropPlacement> props;
    public Array<CollisionBox> collisions;
    public Array<EntitySpawn> entities;

    public enum LayerType {
        TILE("Tile Layer"),
        PROP("Prop Layer"),
        COLLISION("Collision Layer"),
        ENTITY("Entity Layer");

        public final String displayName;
        LayerType(String displayName) { this.displayName = displayName; }
    }

    public static class CustomProperty {
        public String key = "";
        public String value = "";

        public CustomProperty() {}

        public CustomProperty(String key, String value) {
            this.key = key != null ? key : "";
            this.value = value != null ? value : "";
        }

        public CustomProperty copy() {
            return new CustomProperty(key, value);
        }
    }

    public static class PropPlacement {
        public String type;
        public float x;
        public float y;
        public boolean solid = true;

        public PropPlacement() {}

        public PropPlacement(String type, float x, float y, boolean solid) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.solid = solid;
        }

        public PropPlacement copy() {
            return new PropPlacement(type, x, y, solid);
        }
    }

    public static class CollisionBox {
        public float x;
        public float y;
        public float w;
        public float h;

        public CollisionBox() {}

        public CollisionBox(float x, float y, float w, float h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        public CollisionBox copy() {
            return new CollisionBox(x, y, w, h);
        }
    }

    public static class EntitySpawn {
        public String type;
        public float x;
        public float y;
        public Array<CustomProperty> properties = new Array<>();

        public EntitySpawn() {}

        public EntitySpawn(String type, float x, float y) {
            this.type = type;
            this.x = x;
            this.y = y;
        }

        public void ensureProperties() {
            if (properties == null) properties = new Array<>();
        }

        public String getProperty(String key) {
            ensureProperties();
            for (int i = 0; i < properties.size; i++) {
                if (properties.get(i).key.equals(key)) return properties.get(i).value;
            }
            return null;
        }

        public void setProperty(String key, String value) {
            if (key == null || key.trim().isEmpty()) return;
            ensureProperties();
            String k = key.trim();
            for (int i = 0; i < properties.size; i++) {
                if (properties.get(i).key.equals(k)) {
                    properties.get(i).value = value != null ? value : "";
                    return;
                }
            }
            properties.add(new CustomProperty(k, value != null ? value : ""));
        }

        public EntitySpawn copy() {
            EntitySpawn c = new EntitySpawn(type, x, y);
            ensureProperties();
            for (int i = 0; i < properties.size; i++) {
                c.properties.add(properties.get(i).copy());
            }
            return c;
        }
    }

    public static class MapLayer {
        public String id;
        public String name;
        public LayerType type = LayerType.TILE;
        public boolean visible = true;

        public String[] tiles;
        public Array<PropPlacement> props;
        public Array<CollisionBox> collisions;
        public Array<EntitySpawn> entities;

        public MapLayer() {}

        public MapLayer(String id, String name, LayerType type, int width, int height) {
            this.id = id;
            this.name = name;
            this.type = type != null ? type : LayerType.TILE;
            this.visible = true;
            ensureData(width, height);
        }

        public void ensureData(int width, int height) {
            if (type == null) type = LayerType.TILE;
            if (name == null || name.trim().isEmpty()) name = type.displayName;
            if (id == null || id.trim().isEmpty()) id = AssetCatalog.sanitizeId(name);

            int expected = Math.max(1, width * height);
            switch (type) {
                case TILE:
                    if (tiles == null || tiles.length != expected) tiles = new String[expected];
                    break;
                case PROP:
                    if (props == null) props = new Array<>();
                    break;
                case COLLISION:
                    if (collisions == null) collisions = new Array<>();
                    break;
                case ENTITY:
                    if (entities == null) entities = new Array<>();
                    for (int i = 0; i < entities.size; i++) entities.get(i).ensureProperties();
                    break;
            }
        }

        public String getTile(int tx, int ty, int width, int height) {
            if (type != LayerType.TILE || tiles == null || tx < 0 || ty < 0 || tx >= width || ty >= height) return null;
            return tiles[ty * width + tx];
        }

        public void setTile(int tx, int ty, int width, int height, String tileId) {
            if (type != LayerType.TILE || tiles == null || tx < 0 || ty < 0 || tx >= width || ty >= height) return;
            tiles[ty * width + tx] = tileId;
        }

        public void fillTiles(String tileId) {
            if (type != LayerType.TILE || tiles == null) return;
            for (int i = 0; i < tiles.length; i++) tiles[i] = tileId;
        }

        public void clear(int width, int height) {
            ensureData(width, height);
            switch (type) {
                case TILE:      fillTiles(null); break;
                case PROP:      props.clear(); break;
                case COLLISION: collisions.clear(); break;
                case ENTITY:    entities.clear(); break;
            }
        }

        public MapLayer copy(int width, int height) {
            ensureData(width, height);
            MapLayer c = new MapLayer(id, name, type, width, height);
            c.visible = this.visible;
            switch (type) {
                case TILE:
                    System.arraycopy(this.tiles, 0, c.tiles, 0, this.tiles.length);
                    break;
                case PROP:
                    for (int i = 0; i < this.props.size; i++) c.props.add(this.props.get(i).copy());
                    break;
                case COLLISION:
                    for (int i = 0; i < this.collisions.size; i++) c.collisions.add(this.collisions.get(i).copy());
                    break;
                case ENTITY:
                    for (int i = 0; i < this.entities.size; i++) c.entities.add(this.entities.get(i).copy());
                    break;
            }
            return c;
        }
    }

    public LevelData() {
        ensureArrays();
    }

    public LevelData(String name, int width, int height, int tileSize) {
        this.name = name;
        this.width = Math.max(8, width);
        this.height = Math.max(8, height);
        this.tileSize = Math.max(8, tileSize);
        initDefaultLayers();
    }

    private void initDefaultLayers() {
        layers = new Array<>();
        layers.add(new MapLayer("ground", "Ground", LayerType.TILE, width, height));
        layers.add(new MapLayer("paths", "Paths & Water", LayerType.TILE, width, height));
        layers.add(new MapLayer("props", "Props (Y-Sort)", LayerType.PROP, width, height));
        layers.add(new MapLayer("collisions", "Collisions", LayerType.COLLISION, width, height));
        layers.add(new MapLayer("entities", "Entities", LayerType.ENTITY, width, height));
    }

    public void ensureArrays() {
        width = Math.max(8, width);
        height = Math.max(8, height);
        tileSize = Math.max(8, tileSize);
        if (name == null || name.trim().isEmpty()) name = "level_1";

        if (layers == null || layers.size == 0) {
            initDefaultLayers();
            // Migrazione automatica da JSON v1
            int expected = width * height;
            if (ground != null && ground.length == expected) {
                System.arraycopy(ground, 0, layers.get(0).tiles, 0, expected);
            }
            if (paths != null && paths.length == expected) {
                System.arraycopy(paths, 0, layers.get(1).tiles, 0, expected);
            }
            if (props != null && props.size > 0) {
                layers.get(2).props.addAll(props);
            }
            if (collisions != null && collisions.size > 0) {
                layers.get(3).collisions.addAll(collisions);
            }
            if (entities != null && entities.size > 0) {
                layers.get(4).entities.addAll(entities);
            }
            // Azzera i campi legacy per non duplicarli nel JSON v2
            ground = null;
            paths = null;
            props = null;
            collisions = null;
            entities = null;
        }

        for (int i = 0; i < layers.size; i++) {
            layers.get(i).ensureData(width, height);
        }
        version = 2;
    }

    // =========================================================================
    // GESTIONE LAYER DINAMICI
    // =========================================================================

    public MapLayer addLayer(String layerName, LayerType type) {
        ensureArrays();
        String cleanName = (layerName == null || layerName.trim().isEmpty()) ? type.displayName : layerName.trim();
        String baseId = AssetCatalog.sanitizeId(cleanName);
        String uniqueId = baseId;
        int suffix = 2;
        while (getLayerById(uniqueId) != null) {
            uniqueId = baseId + "_" + suffix++;
        }
        MapLayer layer = new MapLayer(uniqueId, cleanName, type, width, height);
        layers.add(layer);
        return layer;
    }

    public MapLayer getLayerById(String id) {
        if (id == null || layers == null) return null;
        for (int i = 0; i < layers.size; i++) {
            if (id.equals(layers.get(i).id)) return layers.get(i);
        }
        return null;
    }

    public MapLayer getFirstLayerOfType(LayerType type) {
        ensureArrays();
        for (int i = 0; i < layers.size; i++) {
            if (layers.get(i).type == type) return layers.get(i);
        }
        return null;
    }

    public MapLayer getNthLayerOfType(LayerType type, int n) {
        ensureArrays();
        int count = 0;
        for (int i = 0; i < layers.size; i++) {
            if (layers.get(i).type == type) {
                if (count == n) return layers.get(i);
                count++;
            }
        }
        return null;
    }

    public boolean moveLayerUp(int index) {
        if (layers == null || index <= 0 || index >= layers.size) return false;
        layers.swap(index, index - 1);
        return true;
    }

    public boolean moveLayerDown(int index) {
        if (layers == null || index < 0 || index >= layers.size - 1) return false;
        layers.swap(index, index + 1);
        return true;
    }

    public boolean removeLayer(int index) {
        if (layers == null || layers.size <= 1 || index < 0 || index >= layers.size) return false;
        layers.removeIndex(index);
        return true;
    }

    public boolean hasAnyVisibleCollisionLayer() {
        ensureArrays();
        for (int i = 0; i < layers.size; i++) {
            if (layers.get(i).type == LayerType.COLLISION && layers.get(i).visible) return true;
        }
        return false;
    }

    public void toggleAllCollisionLayers() {
        boolean target = !hasAnyVisibleCollisionLayer();
        for (int i = 0; i < layers.size; i++) {
            if (layers.get(i).type == LayerType.COLLISION) {
                layers.get(i).visible = target;
            }
        }
    }

    // =========================================================================
    // HELPER DI COMODITÀ & RETROCOMPATIBILITÀ
    // =========================================================================

    public float getPixelWidth() { return width * tileSize; }
    public float getPixelHeight() { return height * tileSize; }
    public boolean inBounds(int tx, int ty) { return tx >= 0 && ty >= 0 && tx < width && ty < height; }

    public void fillGround(String tileId) {
        MapLayer groundLayer = getNthLayerOfType(LayerType.TILE, 0);
        if (groundLayer != null) groundLayer.fillTiles(tileId);
    }

    public void setGroundTile(int tx, int ty, String tileId) {
        MapLayer groundLayer = getNthLayerOfType(LayerType.TILE, 0);
        if (groundLayer != null) groundLayer.setTile(tx, ty, width, height, tileId);
    }

    public void setPathTile(int tx, int ty, String tileId) {
        MapLayer pathLayer = getNthLayerOfType(LayerType.TILE, 1);
        if (pathLayer != null) pathLayer.setTile(tx, ty, width, height, tileId);
    }

    public Array<PropPlacement> getPrimaryProps() {
        MapLayer l = getFirstLayerOfType(LayerType.PROP);
        return l != null ? l.props : new Array<>();
    }

    public Array<CollisionBox> getPrimaryCollisions() {
        MapLayer l = getFirstLayerOfType(LayerType.COLLISION);
        return l != null ? l.collisions : new Array<>();
    }

    public Array<EntitySpawn> getPrimaryEntities() {
        MapLayer l = getFirstLayerOfType(LayerType.ENTITY);
        return l != null ? l.entities : new Array<>();
    }

    /**
     * Ridimensiona tutti i Tile Layer della mappa preservando i dati nell'area in comune.
     */
    public void resize(int newWidth, int newHeight, String fillTileId) {
        ensureArrays();
        newWidth = Math.max(8, Math.min(256, newWidth));
        newHeight = Math.max(8, Math.min(256, newHeight));
        if (newWidth == this.width && newHeight == this.height) return;

        boolean firstTileLayer = true;
        for (int i = 0; i < layers.size; i++) {
            MapLayer layer = layers.get(i);
            if (layer.type == LayerType.TILE) {
                String[] next = new String[newWidth * newHeight];
                for (int y = 0; y < newHeight; y++) {
                    for (int x = 0; x < newWidth; x++) {
                        if (x < this.width && y < this.height) {
                            next[y * newWidth + x] = layer.tiles[y * this.width + x];
                        } else if (firstTileLayer) {
                            next[y * newWidth + x] = fillTileId;
                        }
                    }
                }
                layer.tiles = next;
                firstTileLayer = false;
            }
        }

        this.width = newWidth;
        this.height = newHeight;
    }

    /**
     * Crea una copia profonda del livello (usata per Undo/Redo).
     */
    public LevelData deepCopy() {
        ensureArrays();
        LevelData copy = new LevelData();
        copy.version = this.version;
        copy.name = this.name;
        copy.width = this.width;
        copy.height = this.height;
        copy.tileSize = this.tileSize;
        copy.layers = new Array<>(this.layers.size);
        for (int i = 0; i < this.layers.size; i++) {
            copy.layers.add(this.layers.get(i).copy(this.width, this.height));
        }
        return copy;
    }
}
