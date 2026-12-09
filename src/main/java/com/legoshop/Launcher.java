package com.legoshop;

/**
 * Non-Application entry point required for launching JavaFX from an executable fat JAR
 * without passing --module-path / --add-modules on the command line.
 */
public final class Launcher {
    private Launcher() {
    }

    public static void main(String[] args) {
        App.main(args);
    }
}
