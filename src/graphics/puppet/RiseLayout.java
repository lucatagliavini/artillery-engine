package graphics.puppet;

import animation.Animation;
import animation.Channel;
import animation.Contact;
import animation.Easing;
import animation.Frame;
import animation.Key;
import animation.Moment;
import core.Settings;
import core.config.CharacterSheet;
import ecs.components.CharacterComponent;
import game.character.Tumble;
import graphics.puppet.Puppet.Ground;
import graphics.puppet.Puppet.Joint;
import graphics.puppet.Puppet.Placed;
import graphics.puppet.PuppetParts.Layer;
import graphics.puppet.PuppetParts.Part;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**********************************************************************************************
 * Figura di un'animazione con appoggi (Support.punti): mani, ginocchia e piedi restano dove hanno preso terra e gli arti
 * si piegano di conseguenza. Dipende solo da avanzamento, file, corporatura e terreno.
 */
public final class RiseLayout {

    /** Distanza dai piedi a cui si misura la pendenza sotto tutto il corpo, e pendenza massima (gradi). */
    private static final double SLOPE_REACH = 300, MAX_SLOPE = 60;
    /** Ingombro di ginocchio e pancia (centro della pancia rispetto al bacino); la pancia si allarga con la corporatura. */
    private static final double KNEE_RADIUS = 60, ELBOW_RADIUS = 40, BELLY_Y = -150, BELLY_RADIUS = 140;
    /** Quanto il bacino puo' spostarsi, in avanti o in basso, per arrivare agli appoggi lontani (0,1 figure). */
    private static final double MAX_PULL = 0.1 * PuppetParts.FIGURE_HEIGHT;
    /** Quanto il busto puo' chinarsi in piu' per arrivare a terra con le mani (gradi), e distanza tra bacino e spalle. */
    private static final double MAX_LEAN = 10, SHOULDER_HEIGHT = 250;
    /** Figure calcolate da warmUp per ogni animazione. */
    private static final int WARM_UP = 200;
    /** All'inizio gli arti finiti nel terreno ne escono tante volte piu' in fretta del passaggio alla prima posa. */
    private static final double LIFT_RATE = 6;
    private static final int PASSES = 5, PULL_PASSES = 6, SOLE_PASSES = 4;

    private static final Set<Contact> HANDS = EnumSet.of(Contact.mano_vicina, Contact.mano_lontana);
    private static final Set<Contact> FEET = EnumSet.of(Contact.piede_vicino, Contact.piede_lontano);

    /** Parti che, se finiscono sotto terra, alzano tutto il corpo (con la testa). */
    private static final Set<Contact> BODY = EnumSet.of(Contact.ginocchio_vicino, Contact.ginocchio_lontano, Contact.sedere, Contact.pancia);
    private static final Set<Contact> KNEES = EnumSet.of(Contact.ginocchio_vicino, Contact.ginocchio_lontano);

    /** Bacino e inclinazione di tutto il corpo (gradi in avanti). */
    private record Body(double x, double y, double turn) {
        Body moved(double dx, double dy) {
            return new Body(this.x + dx, this.y + dy, this.turn);
        }
    }

    /** Appoggio di un arto: punto a terra e quanto conta, da 0 a 1. */
    private record Grip(double x, double weight) {}

    private final Animation mAnimation;
    private final Function<String, Animation> mOthers;
    private final double fBuild, fSlope;
    private final Ground mGround;
    /** Risultato di solve: angoli con gli arti sulle prese, e bacino. */
    private Frame solved;
    private Body body;


    private RiseLayout(Animation a, Function<String, Animation> mOthers, double fBuild, Ground g) {
        this.mAnimation = a;
        this.mOthers = mOthers;
        this.fBuild = fBuild;
        double fBack = g.at(-SLOPE_REACH), fFront = g.at(SLOPE_REACH);
        double fAngle = Math.toDegrees(Math.atan2(fFront - fBack, 2 * SLOPE_REACH));
        this.fSlope = Double.isNaN(fAngle) ? 0 : Math.max(-MAX_SLOPE, Math.min(MAX_SLOPE, fAngle));
        this.mGround = g;
    }

    /**
     * Pezzi in ordine di disegno, come Puppet.layout.
     * @param u avanzamento, da 0 a 1
     * @param mOthers animazione per id, per le pose prese da altre
     */
    public static List<Placed> layout(Animation a, double u, Function<String, Animation> mOthers, double fBuild, Ground g) {
        return new RiseLayout(a, mOthers, fBuild, g).at(u, null, 1);
    }

    /**
     * Personaggio che si rialza da terra: parte dalla posa in cui si e' fermato e arriva a quella in piedi.
     * @param bActive e' di turno: finisce mirando
     * @param fTime tempo di gioco (s)
     * @param mNear terreno vicino ai piedi, per la figura in piedi
     * @param mFar terreno fino a un'altezza di figura
     */
    public static List<Placed> layout(CharacterComponent c, boolean bActive, double fTime, Ground mNear, Ground mFar) {
        Animation a = c.mRise;
        double fBuild = c.mSheet.build(), fEntry = Tumble.entry(c);
        PuppetPose mStart = fEntry < 1 ? PuppetPose.fallen(c, fTime) : null;
        RiseLayout r = new RiseLayout(a, Settings.animations()::get, fBuild, mFar);
        List<Placed> l = r.at(c.fRise, mStart, fEntry);
        c.mShown = r.solved.angles().clone();
        // Nell'ultimo tratto passa alla figura in piedi, coi piedi che si adattano come da fermo.
        double fFrom = a.keys().size() < 2 ? 0 : a.keys().get(a.keys().size() - 2).at();
        double w = Easing.morbida.apply(Math.max(0, (c.fRise - fFrom) / (1 - fFrom)));
        if (w <= 0) return l;
        return Puppet.blend(l, Puppet.layout(PuppetPose.risen(c, bActive, fTime, mNear.slope()), fBuild, mNear, true), w);
    }

    /**
     * Da chiamare al caricamento: il primo rialzo costa circa 25 ms (classi da caricare, codice non ancora compilato) e in
     * partita farebbe perdere un fotogramma. Dopo, meno di 0,2 ms.
     */
    public static void warmUp(CharacterSheet mSheet) {
        CharacterComponent c = new CharacterComponent(mSheet, 0);
        c.bRising = true;
        for (String mId : Settings.animations().cast().rises().values()) {
            if (!Settings.animations().rises(mId)) continue;
            c.mRise = Settings.animations().get(mId);
            for (int i = 0; i < WARM_UP; i++) {
                c.fRise = (double) i / WARM_UP;
                layout(c, false, 0, x -> 0, x -> 0);
            }
        }
    }

    /** @param mStart posa da cui si parte, null se e' gia' lasciata; e = quanto la si e' lasciata, da 0 a 1 */
    private List<Placed> at(double u, PuppetPose mStart, double e) {
        Animation.Span s = this.mAnimation.span(u);
        Frame f = this.frame(u);
        if (mStart == null) return this.solve(s, f);
        List<Placed> l = this.solve(s, f), lStart = Puppet.layout(mStart, this.fBuild);
        // Si mescolano gli angoli e il bacino, non i pezzi: cosi' gli arti restano attaccati.
        double[] a = this.solved.angles().clone(), b = mStart.frame().angles();
        for (int i = 0; i < a.length; i++) a[i] = b[i] + (near(a[i], b[i]) - b[i]) * e;
        Joint p = joint(lStart, Part.TORSO, false);
        Body q = this.body;
        Body mBody = new Body(p.x() + (q.x - p.x()) * e, p.y() + (q.y - p.y()) * e, mStart.turn() + (q.turn - mStart.turn()) * e);
        Ground g = this.solidGround(mBody.x);
        // Anche gli arti tolti dal terreno arrivano poco alla volta: chi e' disteso puo' averli un po' dentro.
        Frame m = new Frame(a, f.face(), f.mirrorHead());
        double[] r = this.grip(m, mBody, Map.of(), g).angles();
        for (int i = 0; i < r.length; i++) r[i] = a[i] + (near(r[i], a[i]) - a[i]) * Math.min(1, e * LIFT_RATE);
        this.solved = new Frame(r, f.face(), f.mirrorHead());
        return this.pieces(this.solved, mBody);
    }

    private List<Placed> solve(Animation.Span s, Frame f) {
        Body a = this.figure(s.from()), b = this.figure(s.to());
        double e = s.u();
        Body mBody = new Body(a.x + (b.x - a.x) * e, a.y + (b.y - a.y) * e, a.turn + (b.turn - a.turn) * e);
        Map<Contact, Grip> mGrips = this.grips(s);
        Ground g = this.solidGround(mBody.x);
        // Il bacino va verso le prese lontane, poi sale se qualcosa e' finito sotto terra.
        double[] mPull = new double[2];
        double fRaise = 0;
        Body mStart = mBody;
        Frame mWritten = f;
        for (int i = 0; i < PASSES; i++) {
            this.pull(mPull, mStart.moved(0, fRaise), mWritten, mGrips, g);
            mBody = mStart.moved(mPull[0], mPull[1] + fRaise);
            f = this.leaned(mWritten, f, mStart, mStart.moved(mPull[0], mPull[1]), mGrips, g);
            fRaise += Math.min(0, this.clearance(this.pieces(this.grip(f, mBody, mGrips, g), mBody), g));
            mBody = mStart.moved(mPull[0], mPull[1] + fRaise);
        }
        this.body = mBody;
        this.solved = this.grip(f, mBody, mGrips, g);
        return this.pieces(this.solved, mBody);
    }

    // ---- pose chiave ----

    private Frame frame(double u) {
        return this.mAnimation.sample(new Moment(0, 0, u, 0, 0, 0, this.fSlope), this.mOthers);
    }

    /** Bacino della posa k: i suoi appoggi, con gli angoli scritti, toccano terra. Le mani contano solo se sono i soli: le braccia si adattano. */
    private Body figure(int k) {
        Key mKey = this.mAnimation.keys().get(k);
        double x = mKey.shift() * PuppetParts.FIGURE_HEIGHT;
        Body mBody = new Body(x, 0, mKey.turn() + mKey.slope() * this.fSlope);
        List<Placed> l = this.pieces(this.frame(mKey.at()), mBody);
        Ground g = this.solidGround(x);
        double fGap = Double.POSITIVE_INFINITY;
        if (mKey.contacts().isEmpty()) {
            for (Contact c : Contact.values()) fGap = Math.min(fGap, this.gap(l, c, g));
            return mBody.moved(0, Math.min(fGap, this.clearance(l, g)) - mKey.height() * PuppetParts.FIGURE_HEIGHT);
        }
        boolean bHandsOnly = HANDS.containsAll(mKey.contacts());
        for (Contact c : mKey.contacts()) if (bHandsOnly || !HANDS.contains(c)) fGap = Math.min(fGap, this.gap(l, c, g));
        return mBody.moved(0, fGap);
    }

    private Map<Contact, Grip> grips(Animation.Span s) {
        Map<Contact, Grip> m = new EnumMap<>(Contact.class);
        for (Contact c : Contact.values()) {
            if (c == Contact.sedere || c == Contact.pancia) continue;
            boolean bFrom = this.touches(s.from(), c), bTo = this.touches(s.to(), c);
            if (!bFrom && !bTo) continue;
            // La presa e' quella della posa in cui l'appoggio e' cominciato. I piedi che restano a terra fino alla fine si posano
            // invece subito dove staranno in piedi: cosi' alla fine non scivolano, nemmeno sui pendii.
            int k = bFrom ? s.from() : s.to(), nLast = this.mAnimation.keys().size() - 1, n = s.to();
            while (bTo && n < nLast && this.touches(n + 1, c)) n++;
            if (FEET.contains(c) && bTo && n == nLast) k = nLast;
            else while (bFrom && k > 0 && this.touches(k - 1, c)) k--;
            Body mBody = this.figure(k);
            m.put(c, new Grip(this.point(this.pieces(this.frame(this.mAnimation.keys().get(k).at()), mBody), c).x(),
                    (bFrom ? 1 - s.u() : 0) + (bTo ? s.u() : 0)));
        }
        return m;
    }

    private boolean touches(int k, Contact c) {
        return this.mAnimation.keys().get(k).contacts().contains(c);
    }

    // ---- arti ----

    /** Angoli scritti, coi quattro arti portati verso le prese; mani e piedi non entrano mai nel terreno. */
    private Frame grip(Frame f, Body b, Map<Contact, Grip> mGrips, Ground g) {
        double[] a = f.angles().clone();
        List<Placed> l = this.pieces(f, b);
        this.arm(a, l, b, Contact.mano_vicina, mGrips, g);
        this.arm(a, l, b, Contact.mano_lontana, mGrips, g);
        this.leg(a, l, b, false, mGrips.get(Contact.piede_vicino), mGrips.get(Contact.ginocchio_vicino), g);
        this.leg(a, l, b, true, mGrips.get(Contact.piede_lontano), mGrips.get(Contact.ginocchio_lontano), g);
        return new Frame(a, f.face(), f.mirrorHead());
    }

    private void arm(double[] a, List<Placed> l, Body b, Contact c, Map<Contact, Grip> mGrips, Ground g) {
        boolean bFar = c == Contact.mano_lontana;
        Grip mHand = mGrips.get(c);
        Joint p = this.point(l, c), mShoulder = joint(l, Part.UPPER_ARM, bFar);
        double w = mHand == null ? 0 : mHand.weight, x = p.x(), y = p.y();
        if (w > 0) {
            x += (mHand.x - x) * w;
            y += (g.at(mHand.x) - this.rest(Puppet.FIST_RADIUS) - y) * w;
        }
        double fFloor = g.at(x) - this.rest(Puppet.FIST_RADIUS);
        if (w == 0 && y <= fFloor) return;
        LimbSolver.Bend m = LimbSolver.arm(x - mShoulder.x(), Math.min(y, fFloor) - mShoulder.y());
        mix(a, (bFar ? Channel.braccio_lontano : Channel.braccio_vicino).ordinal(), (bFar ? Channel.gomito_lontano : Channel.gomito_vicino).ordinal(),
                m.upper() + b.turn, m.lower(), 1);
    }

    private void leg(double[] a, List<Placed> l, Body b, boolean bFar, Grip mFoot, Grip mKnee, Ground g) {
        int nUpper = (bFar ? Channel.coscia_lontana : Channel.coscia_vicina).ordinal();
        int nLower = (bFar ? Channel.ginocchio_lontano : Channel.ginocchio_vicino).ordinal();
        Joint mHip = joint(l, Part.THIGH, bFar);
        if (mKnee != null) {
            // Il ginocchio va sulla presa; lo stinco conserva la sua direzione.
            double fThigh = near(LimbSolver.thigh(mKnee.x - mHip.x(), g.at(mKnee.x) - this.rest(KNEE_RADIUS) - mHip.y()) + b.turn, a[nUpper]);
            mix(a, nUpper, nLower, fThigh, Math.max(0, fThigh - (a[nUpper] - a[nLower])), mKnee.weight);
        }
        Joint mShin = new Joint(mHip.x(), mHip.y(), a[nUpper] - b.turn).child(Puppet.KNEE_X, Puppet.KNEE_Y, -a[nLower]);
        if (mFoot == null && this.soleGap(mShin, g) >= 0) return;
        Joint p = this.sole(mShin);
        double w = mFoot == null ? 0 : mFoot.weight, x = p.x(), y = p.y();
        if (w > 0) {
            x += (mFoot.x - x) * w;
            y += (g.at(mFoot.x) - y) * w;
        }
        LimbSolver.Bend m = this.foot(mHip, x, y, g);
        mix(a, nUpper, nLower, m.upper() + b.turn, m.lower(), 1);
    }

    /** Gamba col centro della suola in x e a quota y, o piu' in alto quanto basta perche' tacco e punta non entrino nel terreno. */
    private LimbSolver.Bend foot(Joint mHip, double x, double y, Ground g) {
        double yNow = y;
        LimbSolver.Bend m = LimbSolver.leg(x - mHip.x(), y - mHip.y(), this.fBuild);
        for (int i = 0; i < SOLE_PASSES; i++) {
            Joint mShin = new Joint(mHip.x(), mHip.y(), m.upper()).child(Puppet.KNEE_X, Puppet.KNEE_Y, -m.lower());
            yNow = Math.min(y, yNow + this.soleGap(mShin, g));
            m = LimbSolver.leg(x - mHip.x(), yNow - mHip.y(), this.fBuild);
        }
        return m;
    }

    private static void mix(double[] a, int nUpper, int nLower, double fUpper, double fLower, double w) {
        a[nUpper] += (near(fUpper, a[nUpper]) - a[nUpper]) * w;
        a[nLower] += (fLower - a[nLower]) * w;
    }

    /** Stesso angolo, col giro piu' vicino a fReference. */
    private static double near(double fAngle, double fReference) {
        return fReference + Math.IEEEremainder(fAngle - fReference, 360);
    }

    // ---- misure ----

    private List<Placed> pieces(Frame f, Body b) {
        return Puppet.pieces(PuppetPose.from(f), this.fBuild, new Joint(b.x, b.y, -b.turn));
    }

    private static Joint joint(List<Placed> l, Part mPart, boolean bFar) {
        for (Placed p : l) {
            if (p.part() == mPart && p.far() == bFar && p.layer() == Layer.FULL) return new Joint(p.x(), p.y(), -Math.toDegrees(p.angle()));
        }
        throw new IllegalStateException("pezzo assente: " + mPart);
    }

    /** Terreno anche dove manca: la quota sotto il bacino, o in piano. */
    private Ground solidGround(double fHips) {
        double h = this.mGround.at(fHips), fDefault = Double.isNaN(h) ? 0 : h;
        return x -> {
            double y = this.mGround.at(x);
            return Double.isNaN(y) ? fDefault : y;
        };
    }

    private Joint point(List<Placed> l, Contact c) {
        return switch (c) {
            case mano_vicina -> joint(l, Part.FOREARM, false).child(0, Puppet.FIST_Y, 0);
            case mano_lontana -> joint(l, Part.FOREARM, true).child(0, Puppet.FIST_Y, 0);
            case ginocchio_vicino -> joint(l, Part.SHIN, false);
            case ginocchio_lontano -> joint(l, Part.SHIN, true);
            case piede_vicino -> this.sole(joint(l, Part.SHIN, false));
            case piede_lontano -> this.sole(joint(l, Part.SHIN, true));
            case sedere -> joint(l, Part.TORSO, false);
            case pancia -> joint(l, Part.TORSO, false).child(0, BELLY_Y, 0);
        };
    }

    /** Distanza dal terreno di una parte del corpo, negativa se e' dentro. */
    private double gap(List<Placed> l, Contact c, Ground g) {
        return switch (c) {
            case mano_vicina, mano_lontana -> Puppet.gap(g, this.point(l, c), this.rest(Puppet.FIST_RADIUS));
            case ginocchio_vicino, ginocchio_lontano -> Puppet.gap(g, this.point(l, c), this.rest(KNEE_RADIUS));
            case piede_vicino -> this.soleGap(joint(l, Part.SHIN, false), g);
            case piede_lontano -> this.soleGap(joint(l, Part.SHIN, true), g);
            case sedere -> Puppet.gap(g, this.point(l, c), this.rest(Puppet.SEAT_RADIUS));
            case pancia -> Puppet.gap(g, this.point(l, c), this.rest(BELLY_RADIUS * this.fBuild));
        };
    }

    /** Quota del centro di un cerchio appoggiato: su un pendio tocca di lato, quindi sta piu' in alto del raggio. */
    private double rest(double fRadius) {
        return fRadius / Math.cos(Math.toRadians(this.fSlope));
    }

    private Joint sole(Joint mShin) {
        return mShin.child(Puppet.SOLE_X * Math.sqrt(this.fBuild), Puppet.SOLE[2][1], 0);
    }

    private double soleGap(Joint mShin, Ground g) {
        double fGap = Double.POSITIVE_INFINITY;
        for (double[] v : Puppet.SOLE) fGap = Math.min(fGap, Puppet.gap(g, mShin.child(v[0] * Math.sqrt(this.fBuild), v[1], 0), 0));
        return fGap;
    }

    /** Distanza dal terreno del punto piu' basso, gomiti compresi; mani e piedi non contano: braccia e gambe si adattano da sole. */
    private double clearance(List<Placed> l, Ground g) {
        double fGap = Puppet.gap(g, joint(l, Part.HEAD, false).child(0, Puppet.HEAD_Y, 0), this.rest(Puppet.HEAD_RADIUS));
        for (boolean bFar : new boolean[] {false, true}) fGap = Math.min(fGap, Puppet.gap(g, joint(l, Part.FOREARM, bFar), this.rest(ELBOW_RADIUS)));
        for (Contact c : BODY) fGap = Math.min(fGap, this.gap(l, c, g));
        return fGap;
    }

    /** Spostamento del bacino b verso gli appoggi fuori portata, un arto alla volta: gli arti non si allungano. */
    private void pull(double[] mPull, Body b, Frame f, Map<Contact, Grip> mGrips, Ground g) {
        List<Placed> l = this.pieces(f, b);
        for (int i = 0; i < PULL_PASSES; i++) {
            for (Map.Entry<Contact, Grip> e : mGrips.entrySet()) {
                Contact c = e.getKey();
                boolean bFar = c == Contact.mano_lontana || c == Contact.ginocchio_lontano || c == Contact.piede_lontano;
                boolean bHand = HANDS.contains(c), bKnee = KNEES.contains(c);
                Joint j = joint(l, bHand ? Part.UPPER_ARM : Part.THIGH, bFar);
                double fReach = bHand ? LimbSolver.armReach() : bKnee ? LimbSolver.thighLength() : LimbSolver.legReach(this.fBuild);
                double x = e.getValue().x - j.x(), y = g.at(e.getValue().x) - (bHand ? this.rest(Puppet.FIST_RADIUS) : bKnee ? this.rest(KNEE_RADIUS) : 0) - j.y();
                // Una presa che conta poco lascia l'arto corto in proporzione: cosi' il bacino non scatta quando comincia.
                double fAllowed = fReach + Math.max(0, Math.hypot(x, y) - fReach) * (1 - e.getValue().weight);
                double dx = x - mPull[0], dy = y - mPull[1], d = Math.hypot(dx, dy);
                if (d <= fAllowed) continue;
                mPull[0] = limit(mPull[0] + dx * (d - fAllowed) / d);
                mPull[1] = limit(mPull[1] + dy * (d - fAllowed) / d);
            }
        }
    }

    /** Busto piu' chino quando una mano non arriva a terra, col bacino gia' spostato: capita ai piu' larghi e in discesa. */
    private Frame leaned(Frame mWritten, Frame f, Body mStart, Body b, Map<Contact, Grip> mGrips, Ground g) {
        List<Placed> a = this.pieces(mWritten, mStart), l = this.pieces(f, b);
        double fMissing = 0;
        for (Contact c : HANDS) {
            Grip m = mGrips.get(c);
            if (m == null) continue;
            Joint p = joint(a, Part.UPPER_ARM, c == Contact.mano_lontana), q = joint(l, Part.UPPER_ARM, c == Contact.mano_lontana);
            double y = g.at(m.x) - this.rest(Puppet.FIST_RADIUS), fReach = LimbSolver.armReach();
            double fAllowed = fReach + Math.max(0, Math.hypot(m.x - p.x(), y - p.y()) - fReach) * (1 - m.weight);
            fMissing = Math.max(fMissing, Math.hypot(m.x - q.x(), y - q.y()) - fAllowed);
        }
        double[] r = f.angles().clone();
        int n = Channel.busto.ordinal();
        r[n] = Math.min(mWritten.angles()[n] + MAX_LEAN, r[n] + Math.toDegrees(fMissing / SHOULDER_HEIGHT));
        return new Frame(r, f.face(), f.mirrorHead());
    }

    private static double limit(double d) {
        return Math.max(-MAX_PULL, Math.min(MAX_PULL, d));
    }
}
