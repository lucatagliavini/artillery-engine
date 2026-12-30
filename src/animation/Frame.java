package animation;

/** Angoli di una figura in un istante, uno per Channel, con espressione e verso della testa. */
public record Frame(double[] angles, Face face, boolean mirrorHead) {

    public double get(Channel c) {
        return this.angles[c.ordinal()];
    }

    /** Figura intermedia: u = 0 questa, u = 1 l'altra, di cui prende la faccia. */
    public Frame mix(Frame o, double u) {
        double[] m = new double[this.angles.length];
        for (int i = 0; i < m.length; i++) m[i] = this.angles[i] + (o.angles[i] - this.angles[i]) * u;
        return new Frame(m, o.face, o.mirrorHead);
    }
}
