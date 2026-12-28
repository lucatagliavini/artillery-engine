package game.weapon;

/** Categorie delle armi: i tasti 1, 2, 3 le scelgono in quest'ordine, la rotella scorre tutte le armi. */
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
