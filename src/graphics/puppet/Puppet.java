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
    }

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
    /** Ingombro di pugno e testa (centro rispetto al giunto, raggio): chi e' sbalzato poggia sul punto piu' basso. */
    private static final double FIST_Y = 187, FIST_RADIUS = 55, HEAD_Y = -130, HEAD_RADIUS = 135;
    /** Per accorciare una gamba il ginocchio si piega piu' della coscia: il piede resta quasi sotto l'anca. */
    private static final double KNEE_RATIO = 1.6;
    private static final double MAX_BEND = 80;
    /** Quanto una scarpa puo' coprire il terreno (circa 1 px): senza, basterebbe un dislivello minimo per alzare il ginocchio. */
    private static final double SOLE_DEPTH = 20;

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
        if (p.turn() != 0) return pieces(p, fBuild, -lowestTilted(p, fBuild));
        Foot mNear = foot(p.nearThigh(), p.nearKnee(), NEAR_HIP_X, fBuild);
        Foot mFar = foot(p.farThigh(), p.farKnee(), FAR_HIP_X, fBuild);
        double fHips = -Math.max(mNear.y(), mFar.y());
        // Altezza dei piedi da terra nella posa in piano.
        double fNearUp = bPlanted ? 0 : -fHips - mNear.y(), fFarUp = bPlanted ? 0 : -fHips - mFar.y();
        double fNear = mGround.at(mNear.x()), fFar = mGround.at(mFar.x());
        if (Double.isNaN(fNear) && Double.isNaN(fFar)) return pieces(p, fBuild, fHips);
        if (Double.isNaN(fNear)) fNear = fFar;
        if (Double.isNaN(fFar)) fFar = fNear;
        fHips = Math.max(fNear - fNearUp - mNear.y(), fFar - fFarUp - mFar.y());
        double fNearBend = bend(p.nearThigh(), p.nearKnee(), NEAR_HIP_X, fBuild, fHips, fNearUp, fNear, mGround);
        double fFarBend = bend(p.farThigh(), p.farKnee(), FAR_HIP_X, fBuild, fHips, fFarUp, fFar, mGround);
        return pieces(p.bent(fNearBend, fNearBend * KNEE_RATIO, fFarBend, fFarBend * KNEE_RATIO), fBuild, fHips);
    }

    /** Piega della coscia (gradi) che porta il piede a fUp dal terreno; fDefault = quota dove il terreno manca. */
    private static double bend(double fThigh, double fKnee, double fHipX, double fBuild, double fHips, double fUp, double fDefault, Ground mGround) {
        double fLow = 0, fHigh = MAX_BEND;
        if (!tooLow(fThigh, fKnee, fHipX, fBuild, fHips, fUp, fDefault, mGround)) return 0;
        for (int i = 0; i < 10; i++) {
            double b = (fLow + fHigh) / 2;
            if (tooLow(fThigh + b, fKnee + b * KNEE_RATIO, fHipX, fBuild, fHips, fUp, fDefault, mGround)) fLow = b;
            else fHigh = b;
        }
        return fHigh;
    }

    private static boolean tooLow(double fThigh, double fKnee, double fHipX, double fBuild, double fHips, double fUp, double fDefault, Ground mGround) {
        Foot f = foot(fThigh, fKnee, fHipX, fBuild);
        double g = mGround.at(f.x());
        return fHips + f.y() > (Double.isNaN(g) ? fDefault : g) - fUp + SOLE_DEPTH;
    }

    private static List<Placed> pieces(PuppetPose p, double fBuild, double fHips) {
        Joint mHips = new Joint(0, fHips, -p.turn());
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

    /** Punto piu' basso, rispetto al bacino, di un corpo inclinato: piedi, pugni o testa. */
    private static double lowestTilted(PuppetPose p, double fBuild) {
        double fMax = Double.NEGATIVE_INFINITY;
        for (Placed q : pieces(p, fBuild, 0)) {
            if (q.layer() != Layer.FULL) continue;
            Joint j = new Joint(q.x(), q.y(), -Math.toDegrees(q.angle()));
            fMax = Math.max(fMax, switch (q.part()) {
                case SHIN -> lowestSole(j, fBuild);
                case FOREARM -> j.child(0, FIST_Y, 0).y + FIST_RADIUS;
                case HEAD -> j.child(0, HEAD_Y, 0).y + HEAD_RADIUS;
                default -> Double.NEGATIVE_INFINITY;
            });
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
