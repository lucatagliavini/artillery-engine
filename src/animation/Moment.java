package animation;

/**
 * Situazione di un personaggio in un istante: cio' da cui dipende la sua posa.
 * @param time tempo di gioco (s)
 * @param cycles cicli del passo percorsi
 * @param progress avanzamento di cio' che sta facendo, da 0 a 1
 * @param speed velocita' (px/s)
 * @param verticalSpeed velocita' verticale (px/s), positiva verso il basso
 * @param spin velocita' con cui gira tutto il corpo (gradi/s)
 * @param slope pendenza del terreno (gradi), positiva se scende nel verso in cui guarda
 */
public record Moment(double time, double cycles, double progress, double speed, double verticalSpeed, double spin, double slope) {}
