package core.config;

/**********************************************************************************************
 * Impostazioni delle esplosioni (game.properties), vedi design sez. 5.13.
 * @param push spinta: velocita' (px/s) data a un corpo di massa 1 a ridosso del centro
 * @param blastFactor raggio dell'urto come multiplo del raggio del cratere
 * @param lift quota verso l'alto sommata alla direzione della spinta
 * @param maxSpeed velocita' massima di un corpo spinto (px/s)
 * @param debrisCount detriti per esplosione che scava
 * @param shake tremolio massimo della camera (px)
 * @param hitStop fermo immagine (s)
 * @param smolderPoints punti di brace massimi per cratere
 * @param smolderTime durata delle braci (s)
 */
public record ExplosionSettings(
        double push,
        double blastFactor,
        double lift,
        double maxSpeed,
        int debrisCount,
        double shake,
        double hitStop,
        int smolderPoints,
        double smolderTime) {

    public static ExplosionSettings from(ConfigLoader c) {
        return new ExplosionSettings(
                c.getDouble("explosion.push", 2800.0, 0.0, 100000.0),
                c.getDouble("explosion.blastFactor", 2.5, 1.0, 10.0),
                c.getDouble("explosion.lift", 0.35, 0.0, 3.0),
                c.getDouble("explosion.maxSpeed", 1500.0, 100.0, 10000.0),
                c.getInt("explosion.debrisCount", 14, 0, 200),
                c.getDouble("explosion.shake", 12.0, 0.0, 100.0),
                c.getDouble("explosion.hitStop", 0.05, 0.0, 0.5),
                c.getInt("explosion.smolderPoints", 2, 0, 8),
                c.getDouble("explosion.smolderTime", 5.0, 0.0, 60.0));
    }

    /** Valori di default (gli stessi di from() su un file vuoto). */
    public static ExplosionSettings defaults() {
        return new ExplosionSettings(2800.0, 2.5, 0.35, 1500.0, 14, 12.0, 0.05, 2, 5.0);
    }
}
