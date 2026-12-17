package graphics.puppet;

import graphics.puppet.PuppetParts.Part;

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
    public record Placed(Part part, boolean far, double x, double y, double angle) {}

    /** Altezza sopra l'origine del centro attorno a cui gira chi e' sbalzato. */
    public static final double CENTER = 489;

    // Giunti, misurati sul manichino; spalle e anche si allargano con la corporatura.
    private static final double FAR_SHOULDER_X = 98, FAR_SHOULDER_Y = -256, NEAR_SHOULDER_X = -100, NEAR_SHOULDER_Y = -250;
    private static final double ELBOW_X = -12, ELBOW_Y = 189.52;
    private static final double FAR_HIP_X = 44, NEAR_HIP_X = -42, HIP_Y = -18;
    private static final double KNEE_X = -10, KNEE_Y = 186.56;
    private static final double NECK_X = 12, NECK_Y = -322;
    /** Distanza del bacino da CENTER. */
    private static final double TURN_Y = 60;
    /** Profilo della suola rispetto al ginocchio, dal tacco alla punta (uguale in tutti i fogli entro 6 unita'). */
    private static final double[][] SOLE = {{-50, 240}, {-31, 249}, {0, 254}, {60, 254}, {114, 249}, {130, 242}};

    private Puppet() {
    }

    /** Dieci pezzi in ordine di disegno, dal piu' lontano. fBuild = corporatura della scheda (1 = manichino). */
    public static List<Placed> layout(PuppetPose p, double fBuild) {
        Joint mHips;
        if (p.turn() == 0) {
            double fGround = Math.max(lowest(p.nearThigh(), p.nearKnee(), fBuild), lowest(p.farThigh(), p.farKnee(), fBuild));
            mHips = new Joint(0, -fGround, 0);
        } else {
            mHips = new Joint(0, -CENTER, -p.turn()).child(0, TURN_Y, 0);
        }
        Joint mTorso = mHips.child(0, 0, -p.lean());
        double fRise = 1 + p.breath();
        // Le braccia non seguono l'inclinazione del busto: i loro angoli sono rispetto alla verticale.
        Joint mFarArm = mTorso.child(FAR_SHOULDER_X * fBuild, FAR_SHOULDER_Y * fRise, p.farArm() + p.lean());
        Joint mNearArm = mTorso.child(NEAR_SHOULDER_X * fBuild, NEAR_SHOULDER_Y * fRise, p.nearArm() + p.lean());
        Joint mFarLeg = mHips.child(FAR_HIP_X * fBuild, HIP_Y, p.farThigh());
        Joint mNearLeg = mHips.child(NEAR_HIP_X * fBuild, HIP_Y, p.nearThigh());
        return List.of(
                mFarArm.child(ELBOW_X, ELBOW_Y, p.farElbow()).place(Part.FOREARM, true),
                mFarArm.place(Part.UPPER_ARM, true),
                mFarLeg.child(KNEE_X, KNEE_Y, -p.farKnee()).place(Part.SHIN, true),
                mFarLeg.place(Part.THIGH, true),
                mNearLeg.child(KNEE_X, KNEE_Y, -p.nearKnee()).place(Part.SHIN, false),
                mNearLeg.place(Part.THIGH, false),
                mTorso.place(Part.TORSO, false),
                mTorso.child(NECK_X, NECK_Y * fRise, p.head()).place(Part.HEAD, false),
                mNearArm.child(ELBOW_X, ELBOW_Y, p.nearElbow()).place(Part.FOREARM, false),
                mNearArm.place(Part.UPPER_ARM, false));
    }

    /** Distanza verticale dal bacino al punto piu' basso della scarpa. */
    private static double lowest(double fThigh, double fKnee, double fBuild) {
        Joint mShin = new Joint(0, HIP_Y, fThigh).child(KNEE_X, KNEE_Y, -fKnee);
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

        Placed place(Part mPart, boolean bFar) {
            return new Placed(mPart, bFar, this.x, this.y, -Math.toRadians(this.degrees));
        }
    }
}
