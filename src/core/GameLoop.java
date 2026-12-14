package core;

import javafx.animation.AnimationTimer;

/********************************************************************************
 * Implementazione GameLoop con FIXED time step, e configurabile physics update.
 * Inseriamo anche ALPHA per rendering smooth ignorabile in caso non sia applicabile.
 *
 */
public class GameLoop extends AnimationTimer {

    // Configurazione della classe con riferimento al GameContainer:
    protected GameContainer mGameContainer;

    // Variabili private per il LOOP:
    private double lastTime;
    private double mFrameTime         = 1.0 / 60.0;
    private double mUpdateTime        = 1.0 / Settings.get().ups();
    private final double NANO_TO_SECONDS    = 1.0 / 1e9d;

    // Max elapsed tra frames:
    private double mMaxElapsedTime    = mFrameTime * 2.0;
    private double mElapsedTime       = 0.0;
    private double mAccumulatedTime   = 0.0;
    private boolean bMustRender       = false;
    private double mAlpha             = 0.0;


    /** Costruttore. */
    public GameLoop(GameContainer gameContainer) {
        this.mGameContainer = gameContainer;
    }

    /** Metodo per far partire l'animation timer. */
    public void start() {
        this.mAccumulatedTime = 0.0;
        this.lastTime = System.nanoTime();
        this.bMustRender = false;
        // Faccio partire:
        super.start();
    }

    /** Override del metodo iniziale per gestire l'update capped a 60.0;
     * @param timeNow Rappresenta il tempo attuale misurato in nanosecondi.
     */
    @Override
    public void handle(long timeNow) {
        // Calcolo quanto sia passato:
        mElapsedTime = (timeNow - this.lastTime) * NANO_TO_SECONDS;
        this.lastTime = timeNow;

        // Accumulo e segno massimo:
        this.mAccumulatedTime += Math.min(mElapsedTime, this.mMaxElapsedTime);

        // Cicliamo sugli UPDATE:
        this.bMustRender = false;
        while (this.mAccumulatedTime >= mUpdateTime) {
            this.mGameContainer.onUpdate( mUpdateTime );
            this.mAccumulatedTime -= mUpdateTime;
            this.bMustRender = true;
        }

        // Qua dobbiamo eseguire il RENDER:
        if (this.bMustRender) {
            this.mAlpha = this.mAccumulatedTime / this.mUpdateTime;
            this.mGameContainer.onRender( this.mAlpha );
        }
    }
}
