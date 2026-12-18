package game.weapon;

/**
 * Comandi delle armi in uno step, da giocatore o script.
 * @param fireHeld sparo tenuto (spazio o click sinistro): carica finche' e' tenuto, il rilascio spara
 * @param nextCategory categoria successiva (click del tasto centrale)
 * @param cycle arma successiva (1) o precedente (-1) nella categoria; 0 = nessun cambio
 */
public record WeaponCommand(boolean fireHeld, boolean nextCategory, int cycle) {

    public static final WeaponCommand NONE = new WeaponCommand(false, false, 0);
}
