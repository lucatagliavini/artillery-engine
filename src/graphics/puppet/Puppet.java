package graphics.puppet;

import graphics.puppet.PuppetParts.Layer;
import graphics.puppet.PuppetParts.Part;

import java.util.ArrayList;
import java.util.List;

/**********************************************************************************************
 * Scheletro delle marionette: dagli angoli di una posa alla posizione di ogni pezzo. Figura che guarda a destra,
 * origine ai piedi, asse Y verso il basso, unita' dello scheletro (figura alta PuppetParts.FIGURE_HEIGHT).
 */
public final class Puppet {

    /**
     * Pezzo da disegnare col perno in (x, y).
     * @param far arto dietro al corpo (versione scurita)
     * @param angle rotazione attorno al perno in radianti, oraria a schermo come Renderer2D.rotate
     */
    public record Placed(Part part, Layer layer, boolean far, double x, double y, double angle) {}

    /** Terreno sotto la figura: quota alla distanza x dall'origine, positiva se piu' in basso dei piedi; NaN se non c'e'. */
    @FunctionalInterface
    public interface Ground {
        Ground FLAT = x -> 0;

        double at(double x);

        /** Pendenza sotto i piedi (gradi), positiva se scende in avanti; 0 dove il terreno manca. */
        default double slope() {
            double a = this.at(-SLOPE_REACH), b = this.at(SLOPE_REACH);
            return Double.isNaN(a) || Double.isNaN(b) ? 0 : Math.toDegrees(Math.atan2(b - a, 2 * SLOPE_REACH));
        }
    }

    /** Distanza dai piedi a cui si misura la pendenza. */
    private static final double SLOPE_REACH = 200;

    // Giunti, misurati sul manichino; spalle e anche si allargano con la corporatura.
    private static final double FAR_SHOULDER_X = 98, FAR_SHOULDER_Y = -256, NEAR_SHOULDER_X = -100, NEAR_SHOULDER_Y = -250;
    private static final double ELBOW_X = -12, ELBOW_Y = 189.52;
    private static final double FAR_HIP_X = 44, NEAR_HIP_X = -42, HIP_Y = -18;
    private static final double KNEE_X = -10, KNEE_Y = 186.56;
    private static final double NECK_X = 12, NECK_Y = -322;
    /** Profilo della suola rispetto al ginocchio, dal tacco alla punta (uguale in tutti i fogli entro 6 unita'). */
    private static final double[][] SOLE = {{-50, 240}, {-31, 249}, {0, 254}, {60, 254}, {114, 249}, {130, 242}};
    /** Centro della suola, dove si misura il terreno. */
    private static final double SOLE_X = 30;
    /** Centro attorno a cui gira chi e' sbalzato: quanto sta sopra il bacino, e quanto sopra il terreno da steso. */
    private static final double CENTER_Y = 90, LYING_Y = 165;
    /** Ingombro di pugno, testa e bacino (centro rispetto al giunto, raggio): chi si rialza poggia sul punto piu' basso. */
    private static final double FIST_Y = 187, FIST_RADIUS = 55, HEAD_Y = -130, HEAD_RADIUS = 135, SEAT_RADIUS = 75;
    /**
     * Sotto questa inclinazione (gradi) chi si rialza passa per gradi alla figura dritta coi piedi piantati, che piega
     * la gamba piu' lunga finche' poggiano entrambi i piedi: senza, all'ultimo grado la figura scatterebbe.
     */
    private static final double UPRIGHT_BLEND = 15;
    /**
     * Per accorciare una gamba il ginocchio si piega piu' della coscia: il piede resta quasi sotto l'anca. Da
     * abbassati (coscia quasi orizzontale) invece si piegano uguali: lo stinco resta com'e' e il piede sale dritto.
     */
    private static final double KNEE_RATIO = 1.6, CROUCH_KNEE_RATIO = 1.0;
    /** Angoli della coscia tra cui si passa dall'uno all'altro rapporto (gradi). */
    private static final double CROUCH_FROM = 60, CROUCH_TO = 90;
    private static final double MAX_BEND = 80;
    /** Quanto una scarpa puo' coprire il terreno (circa 1 px): senza, basterebbe un dislivello minimo per alzare il ginocchio. */
    private static final double SOLE_DEPTH = 20;

    /** Pezzi del braccio vicino, gli ultimi di layout: cio' che sta in mano si disegna subito prima. */
    public static final int ARM_PIECES = 4;

    private Puppet() {
    }

    /** Pezzi in ordine di disegno, dal piu' lontano; quelli degli arti piu' volte, per fondere le giunture (Layer). fBuild = corporatura della scheda (1 = manichino). */
    public static List<Placed> layout(PuppetPose p, double fBuild) {
        return layout(p, fBuild, Ground.FLAT, false);
    }

    /**
     * Come sopra, coi piedi sul terreno dato: il bacino scende verso il piede piu' basso e l'altra gamba si piega.
     * @param bPlanted entrambi i piedi a terra; false nel passo, dove quello alzato resta alzato
     */
    public static List<Placed> layout(PuppetPose p, double fBuild, Ground mGround, boolean bPlanted) {
        Foot mNear = foot(p.nearThigh(), p.nearKnee(), NEAR_HIP_X, fBuild);
        Foot mFar = foot(p.farThigh(), p.farKnee(), FAR_HIP_X, fBuild);
        double fHips = -Math.max(mNear.y(), mFar.y());
        if (p.turn() != 0) {
            // In piedi il centro sta alla sua altezza normale, da steso quasi a terra: in mezzo passa per gradi.
            // Disteso su un pendio conta l'angolo rispetto al terreno, non all'orizzontale.
            double a = Math.toRadians(p.turn() - p.slope() * Math.abs(Math.sin(Math.toRadians(p.turn()))));
            double fCenter = (CENTER_Y - fHips) * Math.abs(Math.cos(a)) + LYING_Y * Math.abs(Math.sin(a));
            List<Placed> l = pieces(p, fBuild, new Joint(0, -fCenter, -p.turn()).child(0, CENTER_Y, 0));
            if (!bPlanted) return l;
            l = rest(l, fBuild, mGround);
            double w = Math.abs(p.turn()) / UPRIGHT_BLEND;
            if (w >= 1) return l;
            PuppetPose mUpright = new PuppetPose(p.lean(), p.head(), p.nearArm(), p.nearElbow(), p.farArm(), p.farElbow(),
                    p.nearThigh(), p.nearKnee(), p.farThigh(), p.farKnee(), p.breath(), 0, p.face(), 0, p.mirrorHead());
            return blend(layout(mUpright, fBuild, mGround, true), l, w);
        }
        // Altezza dei piedi da terra nella posa in piano.
        double fNearUp = bPlanted ? 0 : -fHips - mNear.y(), fFarUp = bPlanted ? 0 : -fHips - mFar.y();
        double fNear = mGround.at(mNear.x()), fFar = mGround.at(mFar.x());
        if (Double.isNaN(fNear) && Double.isNaN(fFar)) return pieces(p, fBuild, new Joint(0, fHips, 0));
        if (Double.isNaN(fNear)) fNear = fFar;
        if (Double.isNaN(fFar)) fFar = fNear;
        fHips = Math.max(fNear - fNearUp - mNear.y(), fFar - fFarUp - mFar.y());
        double fNearBend = bend(p.nearThigh(), p.nearKnee(), NEAR_HIP_X, fBuild, fHips, fNearUp, fNear, mGround);
        double fFarBend = bend(p.farThigh(), p.farKnee(), FAR_HIP_X, fBuild, fHips, fFarUp, fFar, mGround);
        return pieces(p.bent(fNearBend, fNearBend * kneeRatio(p.nearThigh()), fFarBend, fFarBend * kneeRatio(p.farThigh())),
                fBuild, new Joint(0, fHips, 0));
    }

    /** Mano del braccio vicino: posizione nello scheletro e direzione dell'avambraccio (0 = in avanti, positiva verso il basso). */
    public record Hand(double x, double y, double angle) {}

    /** @param l pezzi di layout */
    public static Hand hand(List<Placed> l) {
        Placed p = l.get(l.size() - ARM_PIECES);
        Joint j = new Joint(p.x(), p.y(), -Math.toDegrees(p.angle())).child(0, FIST_Y, 0);
        return new Hand(j.x, j.y, p.angle() + Math.PI / 2);
    }

    /** Corpo inclinato che poggia a terra (si rialza): scende o sale finche' il suo punto piu' basso tocca il terreno. */
    private static List<Placed> rest(List<Placed> l, double fBuild, Ground mGround) {
        double fGap = Double.POSITIVE_INFINITY;
        for (Placed q : l) {
            if (q.layer() != Layer.FULL) continue;
            Joint j = new Joint(q.x(), q.y(), -Math.toDegrees(q.angle()));
            switch (q.part()) {
                case SHIN -> {
                    for (double[] v : SOLE) fGap = Math.min(fGap, gap(mGround, j.child(v[0] * Math.sqrt(fBuild), v[1], 0), 0));
                }
                case FOREARM -> fGap = Math.min(fGap, gap(mGround, j.child(0, FIST_Y, 0), FIST_RADIUS));
                case HEAD -> fGap = Math.min(fGap, gap(mGround, j.child(0, HEAD_Y, 0), HEAD_RADIUS));
                case THIGH -> fGap = Math.min(fGap, gap(mGround, j, SEAT_RADIUS));
                default -> { }
            }
        }
        if (fGap == Double.POSITIVE_INFINITY) return l;
        double dy = fGap;
        List<Placed> mOut = new ArrayList<>(l.size());
        for (Placed q : l) mOut.add(new Placed(q.part(), q.layer(), q.far(), q.x(), q.y() + dy, q.angle()));
        return mOut;
    }

    /** Stessi pezzi nello stesso ordine: w = 0 la prima figura, w = 1 la seconda. */
    private static List<Placed> blend(List<Placed> a, List<Placed> b, double w) {
        List<Placed> mOut = new ArrayList<>(a.size());
        for (int i = 0; i < a.size(); i++) {
            Placed p = a.get(i), q = b.get(i);
            mOut.add(new Placed(p.part(), p.layer(), p.far(), p.x() + (q.x() - p.x()) * w, p.y() + (q.y() - p.y()) * w,
                    p.angle() + (q.angle() - p.angle()) * w));
        }
        return mOut;
    }

    /** Distanza dal terreno del fondo di un cerchio (positiva se sospeso); infinita dove il terreno manca. */
    private static double gap(Ground mGround, Joint j, double fRadius) {
        double g = mGround.at(j.x);
        return Double.isNaN(g) ? Double.POSITIVE_INFINITY : g - (j.y + fRadius);
    }

    /** Piega della coscia (gradi) che porta il piede a fUp dal terreno; fDefault = quota dove il terreno manca. */
    private static double bend(double fThigh, double fKnee, double fHipX, double fBuild, double fHips, double fUp, double fDefault, Ground mGround) {
        double fLow = 0, fHigh = MAX_BEND, fRatio = kneeRatio(fThigh);
        if (!tooLow(fThigh, fKnee, fHipX, fBuild, fHips, fUp, fDefault, mGround)) return 0;
        for (int i = 0; i < 10; i++) {
            double b = (fLow + fHigh) / 2;
            if (tooLow(fThigh + b, fKnee + b * fRatio, fHipX, fBuild, fHips, fUp, fDefault, mGround)) fLow = b;
            else fHigh = b;
        }
        return fHigh;
    }

    private static double kneeRatio(double fThigh) {
        double u = Math.max(0, Math.min(1, (fThigh - CROUCH_FROM) / (CROUCH_TO - CROUCH_FROM)));
        return KNEE_RATIO + (CROUCH_KNEE_RATIO - KNEE_RATIO) * u;
    }

    private static boolean tooLow(double fThigh, double fKnee, double fHipX, double fBuild, double fHips, double fUp, double fDefault, Ground mGround) {
        Foot f = foot(fThigh, fKnee, fHipX, fBuild);
        double g = mGround.at(f.x());
        return fHips + f.y() > (Double.isNaN(g) ? fDefault : g) - fUp + SOLE_DEPTH;
    }

    private static List<Placed> pieces(PuppetPose p, double fBuild, Joint mHips) {
        Joint mTorso = mHips.child(0, 0, -p.lean());
        double fRise = 1 + p.breath();
        // Le braccia non seguono l'inclinazione del busto: i loro angoli sono rispetto alla verticale.
        Joint mFarArm = mTorso.child(FAR_SHOULDER_X * fBuild, FAR_SHOULDER_Y * fRise, p.farArm() + p.lean());
        Joint mNearArm = mTorso.child(NEAR_SHOULDER_X * fBuild, NEAR_SHOULDER_Y * fRise, p.nearArm() + p.lean());
        Joint mFarLeg = mHips.child(FAR_HIP_X * fBuild, HIP_Y, p.farThigh());
        Joint mNearLeg = mHips.child(NEAR_HIP_X * fBuild, HIP_Y, p.nearThigh());
        Joint mFarFore = mFarArm.child(ELBOW_X, ELBOW_Y, p.farElbow());
        Joint mNearFore = mNearArm.child(ELBOW_X, ELBOW_Y, p.nearElbow());
        Joint mNeck = mTorso.child(NECK_X, NECK_Y * fRise, p.head());
        List<Placed> l = new ArrayList<>(19);
        limb(l, Part.FOREARM, mFarFore, Part.UPPER_ARM, mFarArm, Layer.FULL, true);
        limb(l, Part.SHIN, mFarLeg.child(KNEE_X, KNEE_Y, -p.farKnee()), Part.THIGH, mFarLeg, Layer.FULL, true);
        limb(l, Part.SHIN, mNearLeg.child(KNEE_X, KNEE_Y, -p.nearKnee()), Part.THIGH, mNearLeg, Layer.FULL, false);
        // Contorno della spalla dove sporge dal busto; davanti al busto il braccio e' aperto in alto.
        l.add(mNearArm.place(Part.UPPER_ARM, Layer.FULL, false));
        l.add(mTorso.place(Part.TORSO, Layer.FULL, false));
        l.add(mNeck.place(Part.HEAD, Layer.FULL, false));
        limb(l, Part.FOREARM, mNearFore, Part.UPPER_ARM, mNearArm, Layer.OPEN, false);
        return l;
    }

    /** Prima i due pezzi col contorno, poi i due interni: alla giuntura resta solo il colore. */
    private static void limb(List<Placed> l, Part mLower, Joint mLowerJoint, Part mUpper, Joint mUpperJoint, Layer mUpperInk, boolean bFar) {
        l.add(mLowerJoint.place(mLower, Layer.FULL, bFar));
        l.add(mUpperJoint.place(mUpper, mUpperInk, bFar));
        l.add(mLowerJoint.place(mLower, Layer.CORE, bFar));
        l.add(mUpperJoint.place(mUpper, Layer.CORE, bFar));
    }

    /** Piede rispetto al bacino: x del centro della suola, y del suo punto piu' basso. */
    private record Foot(double x, double y) {}

    private static Foot foot(double fThigh, double fKnee, double fHipX, double fBuild) {
        Joint mShin = new Joint(fHipX * fBuild, HIP_Y, fThigh).child(KNEE_X, KNEE_Y, -fKnee);
        return new Foot(mShin.child(SOLE_X, SOLE[2][1], 0).x, lowestSole(mShin, fBuild));
    }

    private static double lowestSole(Joint mShin, double fBuild) {
        double fMax = Double.NEGATIVE_INFINITY;
        for (double[] v : SOLE) {
            // La gamba si allarga con la radice della corporatura (Part.SHIN).
            fMax = Math.max(fMax, mShin.child(v[0] * Math.sqrt(fBuild), v[1], 0).y);
        }
        return fMax;
    }

    /** Giunto con la sua rotazione, in gradi antiorari a schermo: da appeso in giu' verso avanti. */
    private record Joint(double x, double y, double degrees) {

        Joint child(double dx, double dy, double fDegrees) {
            double a = Math.toRadians(this.degrees);
            double c = Math.cos(a), s = Math.sin(a);
            return new Joint(this.x + dx * c + dy * s, this.y - dx * s + dy * c, this.degrees + fDegrees);
        }

        Placed place(Part mPart, Layer mLayer, boolean bFar) {
            return new Placed(mPart, mLayer, bFar, this.x, this.y, -Math.toRadians(this.degrees));
        }
    }
}
