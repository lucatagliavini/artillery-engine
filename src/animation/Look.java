package animation;

/**
 * Quanto si piega il collo di chi segue un colpo con lo sguardo (personaggio.json, blocco sguardo), rispetto al busto.
 * @param up all'indietro, per guardare in alto (gradi)
 * @param down in avanti, per guardare in basso (gradi)
 */
public record Look(double up, double down) {

    /** Valori usati se il blocco manca. */
    public static final Look DEFAULT = new Look(35, 25);
}
