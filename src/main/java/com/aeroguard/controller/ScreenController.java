package com.aeroguard.controller;

import javafx.scene.Node;

/**
 * Common polymorphic contract implemented by all AeroGuard desktop screen controllers.
 */
public interface ScreenController {

    Node getViewNode();

    void refresh();
}
