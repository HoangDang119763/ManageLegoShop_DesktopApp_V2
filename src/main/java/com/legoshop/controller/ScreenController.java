package com.legoshop.controller;

public interface ScreenController {
    void loadTable();
    void setupListeners();
    void applyFilters();
    void resetFilters();
    void hideButtonWithoutPermission();
}
