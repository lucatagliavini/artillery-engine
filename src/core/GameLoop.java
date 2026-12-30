package core;

import javafx.animation.AnimationTimer;

/********************************************************************************
 * Implementazione GameLoop con FIXED time step, e configurabile physics update.
 * Quanti passi fare a ogni fotogramma lo decide FramePacer: il disegno mostra sempre l'ultimo passo, quindi ALPHA vale 0.
 *
 */
public class GameLoop extends AnimationTimer {

    // Configurazione della classe con riferimento al GameContainer:
    protected GameContainer mGameContainer;

    // Variabili private per il LOOP:
    private double lastTime;
    private double mUpdateTime        = 1.0 / Settings.get().ups();
    private final double NANO_TO_SECONDS    = 1.0 / 1e9d;

    private final FramePacer mPacer   = new FramePacer(mUpdateTime);
    private double mElapsedTime       = 0.0;

    // Misure (aggiornate ogni secondo) e tempo di gioco:
    private long nUpdates             = 0;
    private int nFramesThisSecond     = 0;
    private int nUpdatesThisSecond    = 0;
    private int nMeasuredFps          = 0;
    private int nMeasuredUps          = 0;
    private double fMeasureTimer      = 0.0;


    /** Costruttore. */
    public GameLoop(GameContainer gameContainer) {
        this.mGameContainer = gameContainer;
    }

    /** Metodo per far partire l'animation timer. */
    public void start() {
        this.lastTime = System.nanoTime();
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

        // Cicliamo sugli UPDATE:
        int nSteps = this.mPacer.steps(mElapsedTime);
        for (int i = 0; i < nSteps; i++) {
            this.mGameContainer.onUpdate( mUpdateTime );
            this.nUpdates++;
            this.nUpdatesThisSecond++;
        }

        // Qua dobbiamo eseguire il RENDER, se qualcosa e' cambiato:
        if (nSteps > 0) {
            this.mGameContainer.onRender( 0.0 );
            this.nFramesThisSecond++;
        }

        // Misure FPS/UPS su finestre di 1 secondo:
        this.fMeasureTimer += mElapsedTime;
        if (this.fMeasureTimer >= 1.0) {
            this.nMeasuredFps = this.nFramesThisSecond;
            this.nMeasuredUps = this.nUpdatesThisSecond;
            this.nFramesThisSecond = 0;
            this.nUpdatesThisSecond = 0;
            this.fMeasureTimer -= Math.floor(this.fMeasureTimer);
        }
    }

    /** Frame renderizzati nell'ultimo secondo. */
    public int getMeasuredFps() {
        return this.nMeasuredFps;
    }

    /** Update logici nell'ultimo secondo. */
    public int getMeasuredUps() {
        return this.nMeasuredUps;
    }

    /** Tempo di gioco in secondi: numero di update * dt fisso. */
    public double getGameTime() {
        return this.nUpdates * this.mUpdateTime;
    }
}
