package inputs;

/**************************************************************************
 * Azione di gioco legata a uno o piu' input.
 *
 * Gli eventi di pressione/rilascio vengono "agganciati" fino al prossimo
 * onUpdate(): cosi' un tap piu' breve di un tick (pressione e rilascio
 * arrivati tra due update) viene comunque visto come justPressed e
 * justReleased. L'auto-repeat del sistema operativo (pressioni ripetute
 * mentre il tasto e' gia' giu') viene ignorato.
 */
public class GameAction {

    // Nome Azione (per debug)
    protected String mName;

    // Stato fisico corrente e eventi accaduti dall'ultimo update:
    protected boolean isDown;
    protected boolean hasPressEvent;
    protected boolean hasReleaseEvent;


    /** Costruttore. */
    public GameAction(String mName) {
        this.mName = mName;
        this.isDown = false;
        this.hasPressEvent = false;
        this.hasReleaseEvent = false;
    }

    /** Notifica che un input e' stato premuto (ignorato se gia' premuto: auto-repeat). */
    public void onPressed() {
        if (this.isDown) return;
        this.isDown = true;
        this.hasPressEvent = true;
    }

    /** Notifica che un input e' stato rilasciato. */
    public void onReleased() {
        if (!this.isDown) return;
        this.isDown = false;
        this.hasReleaseEvent = true;
    }

    /** Azzera lo stato (tasto considerato rilasciato, nessun evento pendente):
     * usato quando la finestra perde il focus e il rilascio non arrivera'. */
    public void reset() {
        this.isDown = false;
        this.hasPressEvent = false;
        this.hasReleaseEvent = false;
    }

    /** Fine tick: gli eventi agganciati sono stati consumati. */
    public void onUpdate(double timeStep) {
        this.hasPressEvent = false;
        this.hasReleaseEvent = false;
    }

    /** Premuto dall'ultimo update (anche se gia' rilasciato). */
    public boolean isJustPressed() {
        return this.hasPressEvent;
    }

    /** Rilasciato dall'ultimo update. */
    public boolean isJustReleased() {
        return this.hasReleaseEvent;
    }

    /** Premuto ora, oppure tap avvenuto dall'ultimo update. */
    public boolean isPressed() {
        return this.isDown || this.hasPressEvent;
    }

    /** Non premuto. */
    public boolean isReleased() {
        return !this.isPressed();
    }

    /** Restituisco il nome della action. */
    public String getName() {
        return this.mName;
    }
}
