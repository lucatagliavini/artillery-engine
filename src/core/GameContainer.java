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
import states.MatchState;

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
    protected double fLastFullscreenToggle = -1.0;

    // Intervallo minimo tra due toggle (durante la transizione JavaFX possono arrivare eventi F11 duplicati):
    protected static final double FULLSCREEN_TOGGLE_DEBOUNCE = 0.3;


    /** Creiamo istanza GameContainer. */
    public GameContainer() {
        // No initialization here.

    }


    /** Facciamo partire il gioco. */
    public void start(Stage mStage) {
        this.mStage = mStage;
        // Le eccezioni del thread JavaFX (game loop incluso) finiscono nel log:
        Thread.currentThread().setUncaughtExceptionHandler((mThread, mError) ->
                Log.error(LogCategory.CORE, "Eccezione non gestita nel thread " + mThread.getName(), mError));
        this.onInitialize();
        Scene mScene = this.mGameWindow.getGameScene();
        // Avvio:
        mStage.setScene( mScene );
        mStage.setTitle(Settings.get().windowTitle());
        mStage.setResizable(Settings.get().windowResizable());
        mStage.setFullScreenExitHint("");
        mStage.setFullScreen(Settings.get().windowFullscreen());
        mStage.focusedProperty().addListener((obs, bOld, bFocused) -> {
            if (!bFocused) {
                this.mInputManager.releaseAll();
                Log.debug(LogCategory.INPUT, "Focus perso: rilasciati tutti i tasti e pulsanti");
            }
        });
        mStage.fullScreenProperty().addListener((obs, bOld, bNew) ->
                Log.info(LogCategory.RENDER, "Fullscreen " + (bNew ? "attivato" : "disattivato")));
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
        this.mGameStateManager.addGameState(new MatchState());
        this.mGameStateManager.onChangeState(MatchState.STATE_NAME);
    }


    /** Gestione della fisica e logica del gioco, con step decisi
     * dal game loop.
     * @param mUpdateTime update fisico.
     */
    public void onUpdate(double fUpdateTime) {
        // Fullscreen (F11):
        if (this.mToggleFullscreen.isJustPressed() && this.mStage != null) {
            double fNow = this.mGameLoop.getGameTime();
            if (this.fLastFullscreenToggle < 0 || fNow - this.fLastFullscreenToggle >= FULLSCREEN_TOGGLE_DEBOUNCE) {
                this.fLastFullscreenToggle = fNow;
                boolean bTarget = !this.mStage.isFullScreen();
                Log.debug(LogCategory.INPUT, "F11: richiesta fullscreen=" + bTarget);
                // Fuori dall'update: setFullScreen puo' far rientrare il game loop.
                javafx.application.Platform.runLater(() -> this.mStage.setFullScreen(bTarget));
            } else {
                Log.debug(LogCategory.INPUT, "F11 ignorato (ripetuto entro " + FULLSCREEN_TOGGLE_DEBOUNCE + "s)");
            }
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
