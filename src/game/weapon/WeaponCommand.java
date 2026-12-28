package game.weapon;

/**
 * Comandi delle armi in uno step, da giocatore o script.
 * @param fireHeld sparo tenuto (spazio o click sinistro): carica finche' e' tenuto, il rilascio spara
 * @param firePressed sparo appena premuto: una carica o un colpo partono solo da qui, mai da un tasto gia' tenuto
 *                    (es. dal turno prima)
 * @param clickPressed click sinistro appena premuto (scelta del punto dell'incursione; lo spazio non conta)
 * @param category categoria da impugnare (tasti 1, 2, 3); null = nessun cambio
 * @param cycle arma successiva (1) o precedente (-1) fra tutte quelle disponibili (rotella); 0 = nessun cambio
 */
public record WeaponCommand(boolean fireHeld, boolean firePressed, boolean clickPressed, WeaponCategory category, int cycle) {

    public static final WeaponCommand NONE = new WeaponCommand(false, false, false, null, 0);

    /** Questo comando con anche gli eventi ancora non usati di mPending (es. arrivati durante il fermo immagine). */
    public WeaponCommand keepEvents(WeaponCommand mPending) {
        return new WeaponCommand(this.fireHeld, this.firePressed || mPending.firePressed, this.clickPressed || mPending.clickPressed,
                this.category != null ? this.category : mPending.category, this.cycle != 0 ? this.cycle : mPending.cycle);
    }

    /** Dopo uno step usato: restano solo i tasti tenuti, gli eventi sono consumati. */
    public WeaponCommand held() {
        return new WeaponCommand(this.fireHeld, false, false, null, 0);
    }
}
