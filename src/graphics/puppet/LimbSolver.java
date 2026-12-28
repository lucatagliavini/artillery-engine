package graphics.puppet;

/**********************************************************************************************
 * Piega un arto in modo che mano o piede arrivino in un punto. Angoli in gradi come in PuppetPose, col corpo dritto:
 * 0 = appeso, positivi in avanti; il gomito piega in avanti, il ginocchio all'indietro.
 */
public final class LimbSolver {

    private static final double UPPER_ARM = Math.hypot(Puppet.ELBOW_X, Puppet.ELBOW_Y), UPPER_ARM_TURN = turn(Puppet.ELBOW_X, Puppet.ELBOW_Y);
    private static final double THIGH = Math.hypot(Puppet.KNEE_X, Puppet.KNEE_Y), THIGH_TURN = turn(Puppet.KNEE_X, Puppet.KNEE_Y);

    /** @param upper braccio o coscia @param lower gomito o ginocchio, da 0 a 180 */
    public record Bend(double upper, double lower) {}

    private LimbSolver() {
    }

    /** Dalla spalla al centro del pugno. */
    public static Bend arm(double dx, double dy) {
        return solve(UPPER_ARM, UPPER_ARM_TURN, Puppet.FIST_Y, 0, 1, dx, dy);
    }

    /** Dall'anca al centro della suola. */
    public static Bend leg(double dx, double dy, double fBuild) {
        double fSole = Puppet.SOLE_X * Math.sqrt(fBuild), fSoleY = Puppet.SOLE[2][1];
        return solve(THIGH, THIGH_TURN, Math.hypot(fSole, fSoleY), turn(fSole, fSoleY), -1, dx, dy);
    }

    /** Direzione della coscia che punta il ginocchio verso (dx, dy). */
    static double thigh(double dx, double dy) {
        return turn(dx, dy) - THIGH_TURN;
    }

    /** Distanza massima tra spalla e pugno. */
    static double armReach() {
        return reach(UPPER_ARM, UPPER_ARM_TURN, Puppet.FIST_Y, 0, 1);
    }

    /** Distanza massima tra anca e centro della suola. */
    static double legReach(double fBuild) {
        double fSole = Puppet.SOLE_X * Math.sqrt(fBuild), fSoleY = Puppet.SOLE[2][1];
        return reach(THIGH, THIGH_TURN, Math.hypot(fSole, fSoleY), turn(fSole, fSoleY), -1);
    }

    static double thighLength() {
        return THIGH;
    }

    /**
     * Triangolo di lati a (primo osso), b (secondo) e distanza dal punto.
     * @param fTurnA direzione dell'osso rispetto al suo giunto (gradi)
     * @param nSide verso della piega: 1 gomito, -1 ginocchio
     */
    private static Bend solve(double a, double fTurnA, double b, double fTurnB, int nSide, double dx, double dy) {
        double d = Math.max(Math.abs(a - b) + 1e-9, Math.min(reach(a, fTurnA, b, fTurnB, nSide), Math.hypot(dx, dy)));
        double fAtJoint = angle(a, d, b), fAtEnd = angle(b, d, a), fDirection = turn(dx, dy);
        return new Bend(fDirection - nSide * fAtJoint - fTurnA, Math.max(0, fAtJoint + fAtEnd + nSide * (fTurnA - fTurnB)));
    }

    /** Arto teso: le ossa in fila, o piega zero se il giunto non puo' arrivarci. */
    private static double reach(double a, double fTurnA, double b, double fTurnB, int nSide) {
        double fOffset = nSide * (fTurnA - fTurnB);
        if (fOffset >= 0) return a + b;
        return Math.sqrt(a * a + b * b + 2 * a * b * Math.cos(Math.toRadians(fOffset)));
    }

    /** Angolo (gradi) tra i lati p e q di un triangolo, opposto a r. */
    private static double angle(double p, double q, double r) {
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, (p * p + q * q - r * r) / (2 * p * q)))));
    }

    /** Direzione di (dx, dy): 0 = in giu', positiva in avanti (gradi). */
    private static double turn(double dx, double dy) {
        return Math.toDegrees(Math.atan2(dx, dy));
    }
}
