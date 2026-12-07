package com.github.paolo9688.libgdxleveleditor.io;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonWriter;
import com.github.paolo9688.libgdxleveleditor.model.LevelData;

/**
 * Carica e salva i livelli in formato JSON nativo LibGDX (zero dipendenze esterne).
 */
public class LevelLoader {
    public static final String DEFAULT_MAPS_DIR = "Maps";
    public static final String DEFAULT_LEVEL_PATH = "Maps/level_1.json";

    private static Json createJson() {
        Json json = new Json();
        json.setOutputType(JsonWriter.OutputType.json);
        json.setIgnoreUnknownFields(true);
        return json;
    }

    public static void save(LevelData data, FileHandle file) {
        data.ensureArrays();
        if (file.parent() != null && !file.parent().exists()) {
            file.parent().mkdirs();
        }
        Json json = createJson();
        file.writeString(json.prettyPrint(data), false, "UTF-8");
        Gdx.app.log("LEVEL_LOADER", "Livello salvato in: " + file.path());
    }

    public static LevelData load(FileHandle file) {
        if (file == null || !file.exists()) {
            Gdx.app.log("LEVEL_LOADER", "File mappa non trovato, genero livello starter.");
            return createStarterLevel();
        }
        try {
            Json json = createJson();
            LevelData data = json.fromJson(LevelData.class, file);
            if (data == null) return createStarterLevel();
            data.ensureArrays();
            Gdx.app.log("LEVEL_LOADER", "Livello caricato: " + data.name + " (" + data.width + "x" + data.height + ")");
            return data;
        } catch (Exception e) {
            Gdx.app.error("LEVEL_LOADER", "Errore caricamento livello " + file.path() + ": " + e.getMessage());
            return createStarterLevel();
        }
    }

    public static LevelData loadDefaultOrCreate() {
        FileHandle local = Gdx.files.local(DEFAULT_LEVEL_PATH);
        if (local.exists()) return load(local);
        FileHandle internal = Gdx.files.internal(DEFAULT_LEVEL_PATH);
        if (internal.exists()) return load(internal);
        return createStarterLevel();
    }

    /**
     * Genera una mappa starter 40x30 dimostrativa usando lo starter pack procedurale.
     */
    public static LevelData createStarterLevel() {
        LevelData level = new LevelData("level_1", 40, 30, 16);
        level.fillGround("grass");

        // Fiori sparsi
        level.setGroundTile(8, 22, "grass_flowers");
        level.setGroundTile(26, 12, "grass_flowers");
        level.setGroundTile(32, 20, "grass_flowers");
        level.setGroundTile(15, 7, "grass_flowers");

        // Sentiero principale
        for (int y = 3; y < 27; y++) {
            level.setPathTile(19, y, "dirt_path");
            level.setPathTile(20, y, "dirt_path");
        }
        for (int x = 20; x < 28; x++) {
            level.setPathTile(x, 16, "dirt_path");
            level.setPathTile(x, 17, "dirt_path");
        }

        // Laghetto con collisione
        for (int y = 9; y <= 15; y++) {
            for (int x = 9; x <= 15; x++) {
                level.setPathTile(x, y, "water");
            }
        }
        level.getPrimaryCollisions().add(new LevelData.CollisionBox(9 * 16f, 9 * 16f, 7 * 16f, 7 * 16f));

        // Prop dimostrativi
        level.getPrimaryProps().add(new LevelData.PropPlacement("house", 26 * 16f, 18 * 16f, true));
        level.getPrimaryProps().add(new LevelData.PropPlacement("crate", 24 * 16f, 18 * 16f, true));
        level.getPrimaryProps().add(new LevelData.PropPlacement("tree", 11 * 16f, 19 * 16f, true));
        level.getPrimaryProps().add(new LevelData.PropPlacement("tree", 31 * 16f, 11 * 16f, true));
        level.getPrimaryProps().add(new LevelData.PropPlacement("rock", 16 * 16f, 22 * 16f, true));

        // Entità starter con proprietà custom esemplificative
        LevelData.EntitySpawn player = new LevelData.EntitySpawn("player_spawn", 20 * 16f, 14 * 16f);
        player.setProperty("facing", "down");
        level.getPrimaryEntities().add(player);

        LevelData.EntitySpawn enemy = new LevelData.EntitySpawn("enemy_spawn", 29 * 16f, 10 * 16f);
        enemy.setProperty("hp", "30");
        enemy.setProperty("ai", "patrol");
        level.getPrimaryEntities().add(enemy);

        LevelData.EntitySpawn npc = new LevelData.EntitySpawn("npc_spawn", 23 * 16f, 16 * 16f);
        npc.setProperty("dialogId", "intro_01");
        level.getPrimaryEntities().add(npc);

        return level;
    }
}
