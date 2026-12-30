package core;

/**********************************************************************************************
 * Quanti passi di simulazione fare a ogni fotogramma. Con la sincronia verticale lo schermo mostra un fotogramma ogni 1/60 s,
 * ma JavaFX ci chiama a intervalli irregolari (circa 15.6 ms, e ogni tanto 31): contare i passi su quegli intervalli fa
 * avanzare il gioco ora di 1, ora di 3 o 4 passi, e il movimento trema. Qui il ritmo e' fisso, e si corregge solo quando il
 * tempo di gioco si allontana da quello vero piu' della tolleranza: a FPS bassi, o su schermi di altra frequenza.
 */
public final class FramePacer {

    /** Durata di un fotogramma sullo schermo (s). */
    private static final double FRAME = 1.0 / 60.0;
    /** Distanza ammessa tra tempo vero e tempo di gioco (s): l'irregolarita' di JavaFX oscilla di circa un fotogramma. */
    private static final double TOLERANCE = FRAME;
    /** Oltre questa durata un fotogramma non si recupera: dopo un blocco il gioco riprende da dov'era (s). */
    private static final double MAX_ELAPSED = 2.0 * FRAME;

    private final double fStep;
    private final int nUsual;
    /** Tempo vero meno tempo di gioco (s). */
    private double fBehind = 0.0;


    /** @param fStep durata di un passo di simulazione (s) */
    public FramePacer(double fStep) {
        this.fStep = fStep;
        this.nUsual = Math.max(1, (int) Math.round(FRAME / fStep));
    }

    /**
     * Passi da fare in questo fotogramma.
     * @param fElapsed tempo dal fotogramma precedente (s)
     */
    public int steps(double fElapsed) {
        this.fBehind += Math.min(fElapsed, MAX_ELAPSED) - this.nUsual * this.fStep;
        int nExtra = 0;
        if (this.fBehind > TOLERANCE) nExtra = (int) Math.ceil((this.fBehind - TOLERANCE) / this.fStep);
        else if (this.fBehind < -TOLERANCE) nExtra = Math.max(-this.nUsual, -(int) Math.ceil((-TOLERANCE - this.fBehind) / this.fStep));
        this.fBehind -= nExtra * this.fStep;
        return this.nUsual + nExtra;
    }
}
