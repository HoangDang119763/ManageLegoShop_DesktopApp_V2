package com.legoshop.ui.dialog;

import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;

/**
 * Shared FileChooser helper for saving/opening Excel and PDF files.
 * Remembers the last chosen directory and guarantees the expected file extension.
 */
public final class FileDialogUtils {

    private static File lastDirectory;

    private FileDialogUtils() {
    }

    public static File chooseSaveExcel(Window owner, String title, String initialFileName) {
        return chooseSave(owner, title, initialFileName, "Excel Files (*.xlsx)", "*.xlsx", ".xlsx");
    }

    public static File chooseOpenExcel(Window owner, String title) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel Files (*.xlsx)", "*.xlsx"));
        File initialDir = resolveInitialDirectory();
        if (initialDir != null) {
            chooser.setInitialDirectory(initialDir);
        }
        File selected = chooser.showOpenDialog(owner);
        if (selected != null && selected.getParentFile() != null && selected.getParentFile().isDirectory()) {
            lastDirectory = selected.getParentFile();
        }
        return selected;
    }

    public static File chooseSavePdf(Window owner, String title, String initialFileName) {
        return chooseSave(owner, title, initialFileName, "PDF Files (*.pdf)", "*.pdf", ".pdf");
    }

    private static File chooseSave(Window owner, String title, String initialFileName,
                                   String filterDesc, String filterPattern, String requiredExt) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.setInitialFileName(initialFileName);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(filterDesc, filterPattern));

        File initialDir = resolveInitialDirectory();
        if (initialDir != null) {
            chooser.setInitialDirectory(initialDir);
        }

        File selected = chooser.showSaveDialog(owner);
        if (selected == null) {
            return null;
        }

        if (!selected.getName().toLowerCase().endsWith(requiredExt)) {
            selected = new File(selected.getParentFile(), selected.getName() + requiredExt);
        }
        if (selected.getParentFile() != null && selected.getParentFile().isDirectory()) {
            lastDirectory = selected.getParentFile();
        }
        return selected;
    }

    private static File resolveInitialDirectory() {
        if (lastDirectory != null && lastDirectory.isDirectory()) {
            return lastDirectory;
        }
        String userHome = System.getProperty("user.home");
        if (userHome != null) {
            File home = new File(userHome);
            if (home.isDirectory()) {
                return home;
            }
        }
        return null;
    }
}
