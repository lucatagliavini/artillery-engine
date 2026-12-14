package core;

import core.log.Log;
import core.log.LogCategory;
import graphics.renderer2d.Viewport;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;

/**************************************************************************
 * Finestra di gioco: il canvas occupa l'intera scena e il Viewport calcola
 * scala e bande nere (scaling FIT) verso la risoluzione virtuale.
 */
public class GameWindow {

    protected GameCanvas mGameCanvas;
    protected Scene mGameScene;
    protected final Viewport mViewport;


    /** Creiamo la GameWindow. */
    public GameWindow(GameCanvas mGameCanvas) {
        this.mGameCanvas = mGameCanvas;
        this.mViewport = new Viewport(Settings.get().virtualWidth(), Settings.get().virtualHeight());
        this.initWindow();
    }

    /** Scena con il canvas legato alle dimensioni della finestra. */
    public void initWindow() {
        Pane mRoot = new Pane(this.mGameCanvas);
        mRoot.setStyle("-fx-background-color: black;");
        this.mGameScene = new Scene(mRoot, Settings.get().windowWidth(), Settings.get().windowHeight());

        this.mGameCanvas.widthProperty().bind(this.mGameScene.widthProperty());
        this.mGameCanvas.heightProperty().bind(this.mGameScene.heightProperty());

        this.mGameCanvas.widthProperty().addListener((obs, oldValue, newValue) -> this.onResizeCanvas());
        this.mGameCanvas.heightProperty().addListener((obs, oldValue, newValue) -> this.onResizeCanvas());
        this.onResizeCanvas();
    }

    /** Aggiorna il viewport alle dimensioni correnti del canvas. */
    public void onResizeCanvas() {
        double fWidth = this.mGameCanvas.getWidth();
        double fHeight = this.mGameCanvas.getHeight();
        this.mViewport.resize(fWidth, fHeight);
        Log.debug(LogCategory.RENDER, String.format(java.util.Locale.ROOT,
                "Resize finestra %.0fx%.0f -> scala %.4f, offset (%.1f, %.1f)",
                fWidth, fHeight, this.mViewport.getScale(), this.mViewport.getOffsetX(), this.mViewport.getOffsetY()));
    }

    /** Metodo per recuperare il GameCanvas. */
    public GameCanvas getGameCanvas() {
        return this.mGameCanvas;
    }

    /** Metodo per recuperare la scena. */
    public Scene getGameScene() {
        return this.mGameScene;
    }

    /** Viewport FIT della finestra. */
    public Viewport getViewport() {
        return this.mViewport;
    }
}
