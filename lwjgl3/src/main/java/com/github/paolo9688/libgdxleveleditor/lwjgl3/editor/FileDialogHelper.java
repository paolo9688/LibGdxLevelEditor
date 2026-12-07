package com.github.paolo9688.libgdxleveleditor.lwjgl3.editor;

import com.badlogic.gdx.Gdx;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/**
 * Wrapper leggero su LWJGL3 {@link TinyFileDialogs} per aprire le finestre native del sistema operativo
 * (apri file, salva file, seleziona cartella) senza bloccare o dipendere da AWT/Swing.
 */
public final class FileDialogHelper {
    private FileDialogHelper() {}

    public static String openFile(String title, String defaultPath, String filterDescription, String... patterns) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filterBuf = buildFilterBuffer(stack, patterns);
            String path = TinyFileDialogs.tinyfd_openFileDialog(
                title != null ? title : "Open File",
                defaultPath != null ? defaultPath : "",
                filterBuf,
                filterDescription,
                false
            );
            return (path != null && !path.trim().isEmpty()) ? path.trim() : null;
        } catch (Throwable t) {
            Gdx.app.error("FILE_DIALOG", "Errore openFile: " + t.getMessage());
            return null;
        }
    }

    public static String saveFile(String title, String defaultPath, String filterDescription, String... patterns) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filterBuf = buildFilterBuffer(stack, patterns);
            String path = TinyFileDialogs.tinyfd_saveFileDialog(
                title != null ? title : "Save File",
                defaultPath != null ? defaultPath : "",
                filterBuf,
                filterDescription
            );
            return (path != null && !path.trim().isEmpty()) ? path.trim() : null;
        } catch (Throwable t) {
            Gdx.app.error("FILE_DIALOG", "Errore saveFile: " + t.getMessage());
            return null;
        }
    }

    public static String selectFolder(String title, String defaultPath) {
        try {
            String path = TinyFileDialogs.tinyfd_selectFolderDialog(
                title != null ? title : "Select Folder",
                defaultPath != null ? defaultPath : ""
            );
            return (path != null && !path.trim().isEmpty()) ? path.trim() : null;
        } catch (Throwable t) {
            Gdx.app.error("FILE_DIALOG", "Errore selectFolder: " + t.getMessage());
            return null;
        }
    }

    private static PointerBuffer buildFilterBuffer(MemoryStack stack, String... patterns) {
        if (patterns == null || patterns.length == 0) return null;
        PointerBuffer buf = stack.mallocPointer(patterns.length);
        for (String p : patterns) {
            buf.put(stack.UTF8(p));
        }
        buf.flip();
        return buf;
    }
}
