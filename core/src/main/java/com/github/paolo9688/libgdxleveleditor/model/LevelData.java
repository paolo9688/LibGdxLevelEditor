package com.github.paolo9688.libgdxleveleditor.model;

import com.badlogic.gdx.utils.Array;

/**
 * Modello dati standalone serializzabile in JSON per un livello 2D.
 * Progettato per essere leggero, leggibile e facilmente importabile in qualsiasi progetto LibGDX.
 */
public class LevelData {
    public String name = "level_1";
    public int width = 40;
    public int height = 30;
    public int tileSize = 16;

    // Layer tile (dimensione width * height, indice = y * width + x)
    public String[] ground;
    public String[] paths;

    // Decorazioni / strutture (alberi, case, casse, rocce) con Y-sorting
    public Array<PropPlacement> props = new Array<>();

    // Rettangoli di collisione espliciti (in coordinate pixel mondo)
    public Array<CollisionBox> collisions = new Array<>();

    // Punti di spawn delle entità (player_spawn, enemy_spawn, trigger, ecc.)
    public Array<EntitySpawn> entities = new Array<>();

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

        public EntitySpawn() {}

        public EntitySpawn(String type, float x, float y) {
            this.type = type;
            this.x = x;
            this.y = y;
        }

        public EntitySpawn copy() {
            return new EntitySpawn(type, x, y);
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
        this.ground = new String[this.width * this.height];
        this.paths = new String[this.width * this.height];
    }

    public void ensureArrays() {
        int expected = Math.max(1, width * height);
        if (ground == null || ground.length != expected) {
            ground = new String[expected];
        }
        if (paths == null || paths.length != expected) {
            paths = new String[expected];
        }
        if (props == null) props = new Array<>();
        if (collisions == null) collisions = new Array<>();
        if (entities == null) entities = new Array<>();
    }

    public float getPixelWidth() {
        return width * tileSize;
    }

    public float getPixelHeight() {
        return height * tileSize;
    }

    public boolean inBounds(int tx, int ty) {
        return tx >= 0 && ty >= 0 && tx < width && ty < height;
    }

    public String getGroundTile(int tx, int ty) {
        if (!inBounds(tx, ty)) return null;
        return ground[ty * width + tx];
    }

    public void setGroundTile(int tx, int ty, String tileId) {
        if (!inBounds(tx, ty)) return;
        ground[ty * width + tx] = tileId;
    }

    public String getPathTile(int tx, int ty) {
        if (!inBounds(tx, ty)) return null;
        return paths[ty * width + tx];
    }

    public void setPathTile(int tx, int ty, String tileId) {
        if (!inBounds(tx, ty)) return;
        paths[ty * width + tx] = tileId;
    }

    public void fillGround(String tileId) {
        ensureArrays();
        for (int i = 0; i < ground.length; i++) {
            ground[i] = tileId;
        }
    }

    /**
     * Ridimensiona la mappa preservando i tile e gli oggetti esistenti nell'area in comune.
     */
    public void resize(int newWidth, int newHeight, String fillTileId) {
        newWidth = Math.max(8, Math.min(256, newWidth));
        newHeight = Math.max(8, Math.min(256, newHeight));
        if (newWidth == this.width && newHeight == this.height) return;

        String[] newGround = new String[newWidth * newHeight];
        String[] newPaths = new String[newWidth * newHeight];

        for (int y = 0; y < newHeight; y++) {
            for (int x = 0; x < newWidth; x++) {
                if (x < this.width && y < this.height) {
                    newGround[y * newWidth + x] = this.ground[y * this.width + x];
                    newPaths[y * newWidth + x] = this.paths[y * this.width + x];
                } else {
                    newGround[y * newWidth + x] = fillTileId;
                }
            }
        }

        this.width = newWidth;
        this.height = newHeight;
        this.ground = newGround;
        this.paths = newPaths;
    }

    /**
     * Crea una copia profonda del livello (usata per Undo/Redo).
     */
    public LevelData deepCopy() {
        ensureArrays();
        LevelData copy = new LevelData(name, width, height, tileSize);
        System.arraycopy(ground, 0, copy.ground, 0, ground.length);
        System.arraycopy(paths, 0, copy.paths, 0, paths.length);
        for (int i = 0; i < props.size; i++) {
            copy.props.add(props.get(i).copy());
        }
        for (int i = 0; i < collisions.size; i++) {
            copy.collisions.add(collisions.get(i).copy());
        }
        for (int i = 0; i < entities.size; i++) {
            copy.entities.add(entities.get(i).copy());
        }
        return copy;
    }
}
