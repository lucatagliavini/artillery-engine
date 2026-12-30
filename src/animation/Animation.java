package animation;

import java.util.List;
import java.util.function.Function;

/**********************************************************************************************
 * Animazione descritta da un file (resources/animations): pose chiave e cio' che la fa avanzare. Solo dati e calcolo.
 * @param id nome del file
 * @param duration durata (s), solo con Support.punti; altrimenti 0
 * @param keys pose, in ordine
 */
public record Animation(String id, Advance advance, Support support, double duration, List<Key> keys) {

    /** Tratto tra due pose: indici e quanto si e' vicini alla seconda (passaggio gia' applicato). */
    public record Span(int from, int to, double u) {}

    public Animation {
        keys = List.copyOf(keys);
    }

    /** @param mOthers animazione per id, per le pose prese da altre */
    public Frame sample(Moment m, Function<String, Animation> mOthers) {
        Span s = this.span(switch (this.advance) {
            case tempo -> m.time();
            case strada -> m.cycles() - Math.floor(m.cycles());
            case velocita_verticale -> m.verticalSpeed();
            case stato -> m.progress();
        });
        Frame a = this.pose(s.to(), m, mOthers);
        return s.from() == s.to() ? a : this.pose(s.from(), m, mOthers).mix(a, s.u());
    }

    /** Tratto in cui cade x; prima della prima posa e dopo l'ultima vale la piu' vicina, col cammino si ricomincia. */
    public Span span(double x) {
        int n = this.keys.size(), i = 0;
        while (i < n && this.keys.get(i).at() < x) i++;
        if (i < n && this.keys.get(i).at() == x) return new Span(i, i, 0);
        if (i > 0 && i < n) return this.between(i - 1, i, (x - this.keys.get(i - 1).at()) / (this.keys.get(i).at() - this.keys.get(i - 1).at()));
        if (this.advance != Advance.strada || n == 1) return i == 0 ? new Span(0, 0, 0) : new Span(n - 1, n - 1, 0);
        double fLast = this.keys.getLast().at(), fGap = this.keys.getFirst().at() + 1 - fLast;
        return this.between(n - 1, 0, (i == 0 ? x + 1 - fLast : x - fLast) / fGap);
    }

    /** Inclinazione di tutto il corpo all'avanzamento u (gradi), su terreno in piano. */
    public double turnAt(double u) {
        return this.turnAt(u, 0);
    }

    /** @param fSlope pendenza del terreno (gradi), positiva se scende nel verso in cui guarda */
    public double turnAt(double u, double fSlope) {
        Span s = this.span(u);
        Key a = this.keys.get(s.from()), b = this.keys.get(s.to());
        double fFrom = a.turn() + a.slope() * fSlope, fTo = b.turn() + b.slope() * fSlope;
        return fFrom + (fTo - fFrom) * s.u();
    }

    /** Avanzamento a cui si volta verso chi lo ha colpito; 1 = alla fine. */
    public double turnAroundAt() {
        for (Key k : this.keys) if (k.turnAround()) return k.at();
        return 1;
    }

    private Span between(int nFrom, int nTo, double u) {
        return new Span(nFrom, nTo, this.keys.get(nTo).easing().apply(u));
    }

    private Frame pose(int i, Moment m, Function<String, Animation> mOthers) {
        Key k = this.keys.get(i);
        if (k.like() != null) {
            Frame f = mOthers.apply(k.like()).sample(m, mOthers);
            return new Frame(f.angles(), k.face() == null ? f.face() : k.face(), k.mirrorHead() || f.mirrorHead());
        }
        double fPhase = this.advance == Advance.strada ? 2 * Math.PI * m.cycles()
                : this.support == Support.punti ? m.progress() * this.duration : m.time();
        double[] a = new double[Channel.values().length];
        for (Channel c : Channel.values()) a[c.ordinal()] = k.angles().get(c).at(fPhase, m);
        return new Frame(a, k.face(), k.mirrorHead());
    }
}
