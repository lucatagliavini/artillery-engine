package game.character;

import animation.Animation;
import animation.AnimationLibrary;
import animation.Channel;
import animation.Inertia;
import animation.Inertia.Spring;
import animation.Moment;
import ecs.components.CharacterComponent;

/**********************************************************************************************
 * Braccia, gambe, busto e testa di chi e' sbalzato: inseguono la posa scritta nei file come molle smorzate, e restano
 * indietro quando il corpo cambia velocita' (spinta, rimbalzo) o gira. Solo aspetto; a passo fisso, quindi ripetibile.
 */
public final class LimbInertia {

    /** Piega massima di gomiti e ginocchia (gradi). */
    public static final double MAX_BEND = 150.0;
    /** Lontananza massima dalla posa (gradi): per busto e testa, e per braccia e cosce. */
    private static final double TRUNK_REACH = 35.0, LIMB_REACH = 100.0;
    /** Lunghezza del pendolo equivalente a un arto (px). */
    private static final double LENGTH = 40.0;
    /** Cambio di velocita' in uno step sotto cui non c'e' urto: lo da' gia' la gravita' (px/s). */
    private static final double MIN_SHOCK = 30.0;
    /** Velocita' massima di un arto (gradi/s): oltre, tra un fotogramma e l'altro si vedrebbe uno scatto. */
    private static final double MAX_SPEED = 1400.0;
    /** Quanto un urto muove busto e testa rispetto agli arti. */
    private static final double TRUNK_SHARE = 0.35;

    private LimbInertia() {
    }

    /**
     * Inizio di un volo: gli arti partono da come si vedevano.
     * @param bInFlight era gia' sbalzato: continuano da dove sono
     */
    static void start(CharacterComponent c, boolean bInFlight, AnimationLibrary a) {
        if (bInFlight && c.mLimbs != null) return;
        c.mLimbs = c.mShown != null ? c.mShown.clone() : a.of("fermo").sample(still(), a::get).angles().clone();
        c.mLimbSpeeds = new double[c.mLimbs.length];
        // Il disegno puo' dare lo stesso angolo con un giro in piu'.
        for (Channel h : Channel.values()) if (h != Channel.respiro && !joint(h)) c.mLimbs[h.ordinal()] = Math.IEEEremainder(c.mLimbs[h.ordinal()] - 45, 360) + 45;
    }

    /** Uno step, dopo che Tumble ha aggiornato il corpo. */
    static void update(CharacterComponent c, double vx, double vy, AnimationLibrary a, double fDt) {
        double dvx = vx - c.fLastVx, dvy = vy - c.fLastVy;
        c.fLastVx = vx;
        c.fLastVy = vy;
        if (c.state != CharacterComponent.State.BLOWN || c.mLimbs == null) return;
        Inertia k = a.cast().inertia();
        double[] mTarget = target(c, vx, vy, a);
        if (Math.hypot(dvx, dvy) > MIN_SHOCK) shock(c, dvx * c.nFacing, dvy, k);
        double fLag = (c.fTiltSpeed - c.fLastSpin) * k.spin();
        c.fLastSpin = c.fTiltSpeed;
        double fLying = smooth(c.fLying);
        for (Channel h : Channel.values()) {
            int i = h.ordinal();
            if (h == Channel.respiro) {
                c.mLimbs[i] += (mTarget[i] - c.mLimbs[i]) * Math.min(1, 10 * fDt);
                continue;
            }
            Spring s = trunk(h) ? k.trunk() : joint(h) ? k.joints() : k.limbs();
            double w = s.stiffness() + (k.ground().stiffness() - s.stiffness()) * fLying;
            double fDamping = s.damping() + (k.ground().damping() - s.damping()) * fLying;
            if (!trunk(h) && !joint(h)) c.mLimbSpeeds[i] += fLag;
            c.mLimbSpeeds[i] += (w * w * (mTarget[i] - c.mLimbs[i]) - 2 * fDamping * w * c.mLimbSpeeds[i]) * fDt;
            c.mLimbSpeeds[i] = Math.max(-MAX_SPEED, Math.min(MAX_SPEED, c.mLimbSpeeds[i]));
            c.mLimbs[i] += c.mLimbSpeeds[i] * fDt;
            limit(c, h, mTarget[i]);
        }
    }

    /** Posa da inseguire: colpo, volo, disteso. */
    private static double[] target(CharacterComponent c, double vx, double vy, AnimationLibrary a) {
        double fHit = a.cast().hitTime();
        Moment m = new Moment(0, 0, fHit > 0 ? Math.min(1, c.fStateTime / fHit) : 1, Math.hypot(vx, vy), vy, c.fTiltSpeed, c.bTouched ? c.fLieSlope : 0);
        // Toccato il suolo resta disteso anche nei rimbalzi: con la posa di volo le braccia finirebbero nel terreno.
        if (c.bTouched && !c.bBackward) return a.of("disteso").sample(m, a::get).angles();
        Animation f = a.of(c.fStateTime < fHit ? "colpito" : c.bBackward ? "volo_indietro" : "volo");
        return f.sample(m, a::get).angles();
    }

    /**
     * Il corpo cambia velocita' di (dx, dy), dx positiva in avanti: ogni arto, come un pendolo appeso, resta indietro.
     */
    private static void shock(CharacterComponent c, double dx, double dy, Inertia k) {
        kick(c, Channel.braccio_vicino, Channel.gomito_vicino, 1, dx, dy, k);
        kick(c, Channel.braccio_lontano, Channel.gomito_lontano, 1, dx, dy, k);
        kick(c, Channel.coscia_vicina, Channel.ginocchio_vicino, -1, dx, dy, k);
        kick(c, Channel.coscia_lontana, Channel.ginocchio_lontano, -1, dx, dy, k);
        // Busto e testa stanno sopra il perno: il verso e' opposto a quello di un arto appeso.
        double f = -swing(-c.fTilt, dx, dy, k) * TRUNK_SHARE;
        c.mLimbSpeeds[Channel.testa.ordinal()] += f;
        c.mLimbSpeeds[Channel.busto.ordinal()] -= f;
    }

    /** nBend = +1 se la piega porta avanti il pezzo sotto (gomito), -1 se indietro (ginocchio). */
    private static void kick(CharacterComponent c, Channel mUpper, Channel mLower, int nBend, double dx, double dy, Inertia k) {
        double fUpper = c.mLimbs[mUpper.ordinal()] - c.fTilt, fLower = fUpper + nBend * c.mLimbs[mLower.ordinal()];
        double u = swing(fUpper, dx, dy, k);
        c.mLimbSpeeds[mUpper.ordinal()] += u;
        c.mLimbSpeeds[mLower.ordinal()] += nBend * (swing(fLower, dx, dy, k) - u / 2);
    }

    /** Velocita' (gradi/s) data a un pendolo che punta a fAngle (gradi dal basso verso avanti). */
    private static double swing(double fAngle, double dx, double dy, Inertia k) {
        double r = Math.toRadians(fAngle);
        double f = -Math.toDegrees((dx * Math.cos(r) - dy * Math.sin(r)) / LENGTH) * k.push();
        return Math.max(-k.maxKick(), Math.min(k.maxKick(), f));
    }

    private static void limit(CharacterComponent c, Channel h, double fTarget) {
        int i = h.ordinal();
        double fReach = trunk(h) ? TRUNK_REACH : LIMB_REACH;
        // Chi parte lontano dalla posa ci si avvicina: il limite vale solo per allontanarsi.
        double fLow = joint(h) ? 0 : fTarget - fReach, fHigh = joint(h) ? MAX_BEND : fTarget + fReach;
        if (c.mLimbs[i] < fLow) {
            if (joint(h)) c.mLimbs[i] = fLow;
            c.mLimbSpeeds[i] = Math.max(0, c.mLimbSpeeds[i]);
        } else if (c.mLimbs[i] > fHigh) {
            if (joint(h)) c.mLimbs[i] = fHigh;
            c.mLimbSpeeds[i] = Math.min(0, c.mLimbSpeeds[i]);
        }
    }

    /**
     * Figura specchiata (rotola sul fianco): l'arto vicino diventa il lontano. Ogni arto prende l'angolo del suo pezzo di
     * sotto e viceversa: i due pezzi sono lunghi quasi uguale, quindi mani e piedi restano dov'erano e cambia lato solo la piega.
     */
    static void mirror(CharacterComponent c) {
        if (c.mLimbs == null) return;
        c.mLimbs[Channel.busto.ordinal()] *= -1;
        c.mLimbs[Channel.testa.ordinal()] *= -1;
        c.mLimbSpeeds[Channel.busto.ordinal()] *= -1;
        c.mLimbSpeeds[Channel.testa.ordinal()] *= -1;
        for (double[] m : new double[][] {c.mLimbs, c.mLimbSpeeds}) {
            swap(m, Channel.braccio_vicino, Channel.gomito_vicino, Channel.braccio_lontano, Channel.gomito_lontano, 1);
            swap(m, Channel.coscia_vicina, Channel.ginocchio_vicino, Channel.coscia_lontana, Channel.ginocchio_lontano, -1);
        }
        // Stesso angolo, scritto in modo che il braccio vada a "disteso" passando sopra la testa e non dentro il terreno.
        for (Channel h : new Channel[] {Channel.braccio_vicino, Channel.braccio_lontano}) {
            if (c.mLimbs[h.ordinal()] < 0) c.mLimbs[h.ordinal()] += 360;
        }
    }

    private static void swap(double[] m, Channel mNear, Channel mNearBend, Channel mFar, Channel mFarBend, int nBend) {
        double fNear = -(m[mNear.ordinal()] + nBend * m[mNearBend.ordinal()]), fFar = -(m[mFar.ordinal()] + nBend * m[mFarBend.ordinal()]);
        double fBend = m[mNearBend.ordinal()];
        m[mNear.ordinal()] = fFar;
        m[mFar.ordinal()] = fNear;
        m[mNearBend.ordinal()] = m[mFarBend.ordinal()];
        m[mFarBend.ordinal()] = fBend;
    }

    private static boolean trunk(Channel h) {
        return h == Channel.busto || h == Channel.testa;
    }

    private static boolean joint(Channel h) {
        return h == Channel.gomito_vicino || h == Channel.gomito_lontano || h == Channel.ginocchio_vicino || h == Channel.ginocchio_lontano;
    }

    private static Moment still() {
        return new Moment(0, 0, 0, 0, 0, 0, 0);
    }

    private static double smooth(double u) {
        double k = Math.max(0, Math.min(1, u));
        return k * k * (3 - 2 * k);
    }
}
