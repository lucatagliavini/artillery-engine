package animation;

/** Passaggio da una posa alla successiva, coi nomi usati nei file. */
public enum Easing {
    lineare, morbida, seno;

    /** @param u strada fatta, da 0 a 1 */
    public double apply(double u) {
        return switch (this) {
            case lineare -> u;
            case morbida -> u * u * (3 - 2 * u);
            case seno -> Math.sin(u * Math.PI / 2);
        };
    }
}
