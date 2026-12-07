package com.github.paolo9688.libgdxleveleditor.lwjgl3.editor;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.Disposable;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Esegue in background il comando esterno di Play Test ({@code runCommand}) configurato nel progetto,
 * catturando in modo thread-safe stdout/stderr per la console ImGui dell'editor.
 */
public class ExternalProcessRunner implements Disposable {
    private static final int MAX_LOG_LINES = 400;

    private final List<String> logLines = new ArrayList<>();
    private volatile Process currentProcess = null;
    private volatile boolean running = false;
    private volatile Integer lastExitCode = null;
    private volatile String lastExpandedCommand = "";

    public synchronized boolean launch(String commandTemplate, String workingDir,
                                       String mapPath, String mapName, String projectDir) {
        if (commandTemplate == null || commandTemplate.trim().isEmpty()) {
            return false;
        }
        stop();

        String expanded = commandTemplate.trim()
            .replace("{MAP_PATH}", mapPath != null ? mapPath : "")
            .replace("{MAP_NAME}", mapName != null ? mapName : "")
            .replace("{PROJECT_DIR}", projectDir != null ? projectDir : "");

        lastExpandedCommand = expanded;
        lastExitCode = null;
        logLines.clear();
        appendLine("$ " + expanded);

        boolean isWindows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        ProcessBuilder pb = isWindows
            ? new ProcessBuilder("cmd.exe", "/c", expanded)
            : new ProcessBuilder("/bin/sh", "-c", expanded);
        pb.redirectErrorStream(true);

        if (workingDir != null && !workingDir.trim().isEmpty()) {
            File dir = new File(workingDir.trim());
            if (dir.exists() && dir.isDirectory()) {
                pb.directory(dir);
                appendLine("[cwd] " + dir.getAbsolutePath());
            } else {
                appendLine("[warn] Working dir non trovata, uso directory corrente: " + workingDir);
            }
        }

        try {
            Process proc = pb.start();
            currentProcess = proc;
            running = true;

            Thread readerThread = new Thread(() -> {
                try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        appendLine(line);
                    }
                } catch (Exception e) {
                    appendLine("[error] Lettura output interrotta: " + e.getMessage());
                } finally {
                    int code = -1;
                    try {
                        code = proc.waitFor();
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                    lastExitCode = code;
                    running = false;
                    appendLine("[exit] Processo terminato con codice " + code);
                }
            }, "LevelEditor-ExternalRunner");
            readerThread.setDaemon(true);
            readerThread.start();

            Gdx.app.log("EXTERNAL_RUNNER", "Avviato comando esterno: " + expanded);
            return true;
        } catch (Exception e) {
            running = false;
            lastExitCode = -1;
            appendLine("[error] Impossibile avviare il comando: " + e.getMessage());
            Gdx.app.error("EXTERNAL_RUNNER", "Errore avvio comando: " + e.getMessage());
            return false;
        }
    }

    public synchronized void stop() {
        Process p = currentProcess;
        if (p != null && p.isAlive()) {
            p.destroyForcibly();
            appendLine("[stop] Processo interrotto dall'utente.");
        }
        currentProcess = null;
        running = false;
    }

    private synchronized void appendLine(String line) {
        if (logLines.size() >= MAX_LOG_LINES) {
            logLines.remove(0);
        }
        logLines.add(line);
    }

    public synchronized void clearLogs() {
        logLines.clear();
    }

    public synchronized List<String> snapshotLogs() {
        return new ArrayList<>(logLines);
    }

    public boolean isRunning() { return running; }
    public Integer getLastExitCode() { return lastExitCode; }
    public String getLastExpandedCommand() { return lastExpandedCommand; }

    @Override
    public void dispose() {
        stop();
    }
}
