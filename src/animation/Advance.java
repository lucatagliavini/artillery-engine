package animation;

/** Cosa fa avanzare un'animazione, coi nomi usati nei file. */
public enum Advance {
    /** Tempo di gioco (s). */
    tempo,
    /** Strada percorsa (cicli del passo): dopo l'ultima posa si torna alla prima. */
    strada,
    /** Velocita' verticale (px/s, positiva verso il basso). */
    velocita_verticale,
    /** Avanzamento da 0 a 1 deciso dal gioco. */
    stato
}
