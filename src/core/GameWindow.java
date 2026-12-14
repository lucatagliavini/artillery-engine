package core;

import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;

public class GameWindow {

    // Salviamo l'istanza:
    protected GameCanvas mGameCanvas;
    protected Scene mGameScene;


    /** Creiamo la GameWindow. */
    public GameWindow(GameCanvas mGameCanvas) {
        this.mGameCanvas = mGameCanvas;
        this.initWindow();
    }

    /** Inserisco lo start dello stage. */
    public void initWindow() {
        // Creazione Graphics:

        // Aggiunto il ROOT:
        BorderPane mBorderPane = new BorderPane();
        mBorderPane.setCenter( this.mGameCanvas );

        // Creo la SCENA (WINDOW)
        this.mGameScene = new Scene(mBorderPane, Settings.get().windowWidth(), Settings.get().windowHeight());
        this.mGameCanvas.setWidth( this.mGameScene.getWidth() );
        this.mGameCanvas.setHeight( this.mGameScene.getHeight() );

        // Listener per il ridimensionamento della larghezza:
        mGameScene.widthProperty().addListener((obs, oldWidth, newWidth) -> {
            this.onResizeCanvas();
        });

        // Listener per il ridimensionamento dell'altezza:
        mGameScene.heightProperty().addListener((obs, oldHeight, newHeight) -> {
            this.onResizeCanvas();
        });
    }

    /** Metodo dedicato per gestire il ridimensionamento del Canvas mantenendo l'aspect ratio. */
    public void onResizeCanvas() {
        double sceneWidth = this.mGameScene.getWidth();
        double sceneHeight = this.mGameScene.getHeight();

        double canvasWidth, canvasHeight;
        double fAspect = (double) Settings.get().virtualWidth() / Settings.get().virtualHeight();

        // Calcolo dell'aspect ratio per mantenere le proporzioni:
        if ((sceneWidth / sceneHeight) > fAspect) {
            // Finestra più larga: limita l'altezza
            canvasHeight = sceneHeight;
            canvasWidth = canvasHeight * fAspect;
        }
        else {
            // Finestra più alta: limita la larghezza
            canvasWidth = sceneWidth;
            canvasHeight = canvasWidth / fAspect;
        }

        // Applica le nuove dimensioni al canvas:
        this.mGameCanvas.setWidth(canvasWidth);
        this.mGameCanvas.setHeight(canvasHeight);
    }


    /** Metodo per recuperare il GameCanvas. */
    public GameCanvas getGameCanvas() {
        return this.mGameCanvas;
    }

    /** Metodo per recuperare lo stage. */
    public Scene getGameScene() {
        return this.mGameScene;
    }
}
