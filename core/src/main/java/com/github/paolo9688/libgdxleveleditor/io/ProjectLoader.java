package com.github.paolo9688.libgdxleveleditor.io;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonWriter;
import com.github.paolo9688.libgdxleveleditor.model.ProjectConfig;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Carica e salva i file workspace {@code project.editor.json} usando JSON nativo LibGDX
 * e gestisce la risoluzione di percorsi relativi/assoluti rispetto alla directory del progetto.
 */
public class ProjectLoader {
    public static final String DEFAULT_PROJECT_FILENAME = "project.editor.json";

    private static Json createJson() {
        Json json = new Json();
        json.setOutputType(JsonWriter.OutputType.json);
        json.setUsePrototypes(false);
        json.setIgnoreUnknownFields(true);
        return json;
    }

    public static void save(ProjectConfig config, FileHandle file) {
        if (config == null || file == null) return;
        config.ensureArrays();
        if (file.parent() != null && !file.parent().exists()) {
            file.parent().mkdirs();
        }
        Json json = createJson();
        file.writeString(json.prettyPrint(config), false, "UTF-8");
        Gdx.app.log("PROJECT_LOADER", "Progetto salvato in: " + file.path());
    }

    public static ProjectConfig load(FileHandle file) {
        if (file == null || !file.exists()) {
            Gdx.app.log("PROJECT_LOADER", "File progetto non trovato, creo configurazione predefinita.");
            return new ProjectConfig("Starter Workspace");
        }
        try {
            Json json = createJson();
            ProjectConfig config = json.fromJson(ProjectConfig.class, file);
            if (config == null) {
                return new ProjectConfig("Starter Workspace");
            }
            config.ensureArrays();
            Gdx.app.log("PROJECT_LOADER", "Progetto caricato: " + config.projectName
                + " (tilesets=" + config.tilesets.size + ", props=" + config.props.size + ")");
            return config;
        } catch (Exception e) {
            Gdx.app.error("PROJECT_LOADER", "Errore caricamento progetto " + file.path() + ": " + e.getMessage());
            return new ProjectConfig("Starter Workspace");
        }
    }

    /**
     * Risolve un percorso salvato in ProjectConfig (relativo alla cartella progetto o assoluto).
     */
    public static FileHandle resolveAssetPath(FileHandle projectDir, String savedPath) {
        if (savedPath == null || savedPath.trim().isEmpty()) return null;
        String clean = savedPath.trim();
        try {
            Path p = Paths.get(clean);
            if (p.isAbsolute()) {
                return Gdx.files.absolute(p.normalize().toString());
            }
            if (projectDir != null) {
                Path resolved = projectDir.file().toPath().resolve(p).normalize();
                return Gdx.files.absolute(resolved.toString());
            }
            return Gdx.files.local(clean);
        } catch (Exception e) {
            return Gdx.files.absolute(clean);
        }
    }

    /**
     * Converte un percorso assoluto in percorso relativo alla cartella progetto se possibile
     * (es. stesso disco/sotto-cartella), altrimenti mantiene il percorso assoluto normalizzato.
     */
    public static String toProjectRelativePath(FileHandle projectDir, String absolutePath) {
        if (absolutePath == null || absolutePath.trim().isEmpty()) return "";
        if (projectDir == null) return absolutePath.replace('\\', '/');
        try {
            Path base = projectDir.file().toPath().toAbsolutePath().normalize();
            Path target = Paths.get(absolutePath).toAbsolutePath().normalize();
            if (base.getRoot() != null && base.getRoot().equals(target.getRoot())) {
                Path rel = base.relativize(target);
                return rel.toString().replace('\\', '/');
            }
            return target.toString().replace('\\', '/');
        } catch (Exception e) {
            return absolutePath.replace('\\', '/');
        }
    }
}
