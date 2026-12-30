package animation;

/**
 * Come braccia e gambe di chi e' sbalzato inseguono la posa (personaggio.json, blocco inerzia).
 * @param limbs braccia e cosce
 * @param joints gomiti e ginocchia
 * @param trunk busto e testa
 * @param ground tutto il corpo, da disteso
 * @param push quanto contano spinte e rimbalzi (0 = niente, 1 = come un pendolo)
 * @param maxKick velocita' massima che un colpo da' a un arto (gradi/s)
 * @param spin quanto gli arti restano indietro quando il corpo gira (0-1)
 */
public record Inertia(Spring limbs, Spring joints, Spring trunk, Spring ground, double push, double maxKick, double spin) {

    /** Molla smorzata: prontezza (rad/s) e smorzamento (1 = nessuna oscillazione). */
    public record Spring(double stiffness, double damping) {}

    /** Valori usati se il blocco manca. */
    public static final Inertia DEFAULT = new Inertia(new Spring(13, 0.45), new Spring(11, 0.4), new Spring(16, 0.7), new Spring(22, 1), 0.8, 900, 0.5);
}
