package com.aeroguard;

import com.aeroguard.controller.LoginController;
import com.aeroguard.controller.MainLayoutController;
import com.aeroguard.model.User;
import com.aeroguard.service.AppContext;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.net.URL;

/**
 * Primary JavaFX Application class for AeroGuard Desktop.
 */
public class AeroGuardApp extends Application {

    private AppContext appContext;
    private Stage primaryStage;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        this.appContext = new AppContext();

        stage.setTitle("AeroGuard — Air Quality Monitoring, Analytics & Pollution Alert System");
        stage.setMinWidth(1120);
        stage.setMinHeight(720);

        showLoginScreen();
        stage.show();
    }

    private void showLoginScreen() {
        LoginController loginController = new LoginController(appContext, this::showMainWorkspace);
        Scene scene = new Scene(loginController.getRoot(), 1180, 760);
        applyStylesheet(scene);
        primaryStage.setScene(scene);
    }

    private void showMainWorkspace(User authenticatedUser) {
        MainLayoutController mainController = new MainLayoutController(
                appContext, authenticatedUser, this::showLoginScreen);
        Scene scene = new Scene(mainController.getRoot(), 1360, 840);
        applyStylesheet(scene);
        primaryStage.setScene(scene);
    }

    private void applyStylesheet(Scene scene) {
        URL cssUrl = getClass().getResource("/css/aeroguard.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        }
    }

    @Override
    public void stop() {
        if (appContext != null) {
            appContext.shutdown();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
