package inputs;

public class GameAction {

    // Nome Azione (per debug)
    protected String mName;

    // Stati dell'azione:
    protected boolean isPressedThisFrame;
    protected boolean wasPressedLastFrame;


    /** Costruttore. */
    public GameAction(String mName) {
        this.mName = mName;
        // Gestiamo il cambio di stato:
        this.isPressedThisFrame = false;
        this.wasPressedLastFrame = false;
    }

    /** Notifica che un input è stato premuto. */
    public void onPressed() {
        this.isPressedThisFrame = true;
    }

    /** Notifica che un input e' stato rilasciato. */
    public void onReleased() {
        this.isPressedThisFrame = false;
    }

    /** Metodo di update per aggiornare lo stato. */
    public void onUpdate(double timeStep) {
        // Copio lo stato:
        this.wasPressedLastFrame = this.isPressedThisFrame;
    }

    /** Metodo per verificare il just pressed. */
    public boolean isJustPressed() {
        return this.isPressedThisFrame && !this.wasPressedLastFrame;
    }

    /** Metodo per verificare il just released. */
    public boolean isJustReleased() {
        return !this.isPressedThisFrame && this.wasPressedLastFrame;
    }

    /** Metodo per verificare se e' premuto. */
    public boolean isPressed() {
        return this.isPressedThisFrame;
    }

    /** Metodo per verificare se e' rilasciato. */
    public boolean isReleased() {
        return !this.isPressedThisFrame;
    }

    /** Restituisco il nome della action. */
    public String getName() {
        return this.mName;
    }
}
