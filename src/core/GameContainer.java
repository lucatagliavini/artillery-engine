package core;

import inputs.GameAction;
import inputs.InputManager;
import javafx.scene.input.KeyCode;
import core.log.Log;
import core.log.LogCategory;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;
import states.GameStateManager;
import states.PlayState;

public class GameContainer extends Application {

    // Variabili per la creazione del GameContainer:
    protected GameCanvas mGameCanvas;
    protected GameWindow mGameWindow;
    protected GameLoop mGameLoop;

    // Gestione inputs:
    protected InputManager mInputManager;

    // Gestione del gioco:
    protected GameStateManager mGameStateManager;

    // Stage JavaFX e azione di fullscreen (F11):
    protected Stage mStage;
    protected GameAction mToggleFullscreen;


    /** Creiamo istanza GameContainer. */
    public GameContainer() {
        // No initialization here.

    }


    /** Facciamo partire il gioco. */
    public void start(Stage mStage) {
        this.mStage = mStage;
        this.onInitialize();
        Scene mScene = this.mGameWindow.getGameScene();
        // Avvio:
        mStage.setScene( mScene );
        mStage.setTitle(Settings.get().windowTitle());
        mStage.setResizable(Settings.get().windowResizable());
        mStage.setFullScreenExitHint("");
        mStage.setFullScreen(Settings.get().windowFullscreen());
        mStage.show();
        Log.info(LogCategory.RENDER, "Finestra aperta: virtuale " + Settings.get().virtualWidth() + "x"
                + Settings.get().virtualHeight() + ", fullscreen=" + mStage.isFullScreen());

        // Parte il GameLoop:
        this.mGameLoop.start();
    }


    /** Metodo per inizializzare il tutto a runtime. */
    public void onInitialize() {
        // Aggiungiamo questo Container:
        this.mGameLoop = new GameLoop(this);
        Log.setGameTimeSupplier(this.mGameLoop::getGameTime);
        this.mGameCanvas = new GameCanvas();
        this.mGameWindow = new GameWindow(this.mGameCanvas);
        // Dopo la window posso inizializzare gli inputs:
        this.mInputManager = new InputManager(this.mGameWindow);
        this.mToggleFullscreen = this.mInputManager.getKeyInput().createKeyBinding("TOGGLE_FULLSCREEN", KeyCode.F11);
        // Inizializziamo lo STATE MANAGER:
        this.mGameStateManager = new GameStateManager(this);
        this.mGameStateManager.addGameState(new PlayState("PLAY_STATE"));
        this.mGameStateManager.onChangeState("PLAY_STATE");
    }


    /** Gestione della fisica e logica del gioco, con step decisi
     * dal game loop.
     * @param mUpdateTime update fisico.
     */
    public void onUpdate(double fUpdateTime) {
        // Fullscreen (F11):
        if (this.mToggleFullscreen.isJustPressed() && this.mStage != null) {
            this.mStage.setFullScreen(!this.mStage.isFullScreen());
            Log.info(LogCategory.RENDER, "Fullscreen " + (this.mStage.isFullScreen() ? "attivato" : "disattivato"));
        }
        // Aggiorno il current state:
        this.mGameStateManager.onUpdate(fUpdateTime);
        // Aggiorno gli inputs: [ALLA FINE DEL FRAME!]
        this.mInputManager.onUpdate(fUpdateTime);
    }


    /** Passiamo il parametro alpha che serve per gestire i semi
     * step del rendering.
     * @param mAlpha parametro compreso tra 0.0, e 1.0 per le gestione dei semi-step.
     */
    public void onRender(double fAlpha) {
        // Disegno sul current state — Renderer2D.begin()/end() gestisce clear e draw:
        this.mGameStateManager.onRender(fAlpha);
    }

    /** Chiusura dell'applicazione: chiudiamo il file di log. */
    @Override
    public void stop() {
        Log.info(LogCategory.CORE, "Chiusura applicazione");
        Log.shutdown();
    }

    /** Recuperiamo la window. */
    public GameWindow getGameWindow() {
        return this.mGameWindow;
    }

    /** Recuperiamo il GameLoop per farlo partire. */
    public GameLoop getGameLoop() {
        return this.mGameLoop;
    }

    /** Prelevo l'input manager. */
    public InputManager getInputManager() {
        return this.mInputManager;
    }

    /** Restituisco il GameStateManager: */
    public GameStateManager getGameStateManager() {
        return this.mGameStateManager;
    }
}
