package animation;

import java.util.List;

/** Valore di un angolo: una base piu' onde e grandezze del personaggio che si sommano. */
public record Value(double base, List<Wave> waves, List<Follow> follows) {

    /**
     * Oscillazione.
     * @param rate radianti per unita' di fase
     * @param half solo la parte positiva
     * @param scale intensita' legata a una grandezza; null = sempre piena
     */
    public record Wave(double amplitude, double rate, double phaseDeg, boolean half, Scale scale) {}

    /** Da low a high, in modo morbido, mentre la grandezza va da from a to. */
    public record Scale(Quantity quantity, double from, double to, double low, double high) {

        double at(Moment m) {
            double u = Math.max(0, Math.min(1, (this.quantity.of(m) - this.from) / (this.to - this.from)));
            return this.low + (this.high - this.low) * Easing.morbida.apply(u);
        }
    }

    /** Proporzionale a una grandezza, entro due limiti. */
    public record Follow(Quantity quantity, double factor, double min, double max) {

        double at(Moment m) {
            return Math.max(this.min, Math.min(this.max, this.quantity.of(m) * this.factor));
        }
    }

    public Value {
        waves = List.copyOf(waves);
        follows = List.copyOf(follows);
    }

    /** @param fPhase fase delle onde: secondi, o radianti di cammino */
    public double at(double fPhase, Moment m) {
        double v = this.base;
        for (Wave w : this.waves) {
            double s = Math.sin(w.rate * fPhase + Math.toRadians(w.phaseDeg));
            v += w.amplitude * (w.half ? Math.max(0, s) : s) * (w.scale == null ? 1 : w.scale.at(m));
        }
        for (Follow f : this.follows) v += f.at(m);
        return v;
    }
}
