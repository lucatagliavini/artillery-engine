package game.weapon;

/** Categorie delle armi: il tasto centrale passa da una all'altra, la rotella sceglie dentro la categoria. */
public enum WeaponCategory {
    ARMA("Arma"),
    ESPLOSIVO("Esplosivo"),
    INCURSIONE("Incursione");

    private final String mLabel;

    WeaponCategory(String mLabel) {
        this.mLabel = mLabel;
    }

    /** Nome mostrato in gioco. */
    public String label() {
        return this.mLabel;
    }
}
