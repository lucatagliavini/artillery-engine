package graphics.puppet;

import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import game.character.Tumble;
import animation.AnimationLibrary;
import animation.Channel;
import animation.Face;
import animation.Frame;
import animation.Moment;
import animation.Support;
import core.Settings;
import math.MathUtils;

/**********************************************************************************************
 * Posa di una marionetta che guarda a destra. Angoli in gradi: gli arti partono da 0 (appesi in giu') e
 * crescono in avanti; gomito e ginocchio sono la piega rispetto al pezzo sopra.
 * @param lean inclinazione del busto in avanti
 * @param head inclinazione della testa all'indietro
 * @param breath respiro: frazione di cui si alzano spalle e testa
 * @param turn inclinazione in avanti di tutto il corpo, gambe comprese; diversa da 0 solo per chi e' sbalzato
 * @param slope pendenza del terreno su cui e' disteso chi e' sbalzato, nello stesso verso di turn
 */
public record PuppetPose(
        double lean, double head,
        double nearArm, double nearElbow, double farArm, double farElbow,
        double nearThigh, double nearKnee, double farThigh, double farKnee,
        double breath, double turn, Face face, double slope, boolean mirrorHead) {

    /** Quanto la testa gira rispetto al corpo per guardare un punto (gradi). */
    private static final double MAX_LOOK = 70.0;
    /** Piega del gomito in mira; il braccio sta altrettanto indietro, cosi' l'avambraccio e' parallelo alla mira. */
    private static final double AIM_ELBOW = 12.0;
    /** Inclinazione oltre cui la posa e' del tutto quella di chi vola (gradi). */
    private static final double FLIGHT_TILT = 50.0;
    /** Come sotto, su terreno in piano. */
    public static PuppetPose of(CharacterComponent c, boolean bActive, double vx, double vy, double fTime, double fHeight) {
        return of(c, bActive, vx, vy, fTime, fHeight, 0);
    }

    /**
     * Posa del personaggio in questo istante, dalle animazioni di Settings.animations().
     * @param bActive e' il personaggio di turno: mira col braccio vicino
     * @param vx velocita' (px/s)
     * @param vy velocita' (px/s), positiva verso il basso
     * @param fTime tempo di gioco (s), per respiro e movimenti continui
     * @param fHeight altezza della figura (px): da' la lunghezza del passo
     * @param fSlope pendenza del terreno sotto i piedi (gradi), positiva se scende nel verso in cui guarda
     */
    public static PuppetPose of(CharacterComponent c, boolean bActive, double vx, double vy, double fTime, double fHeight, double fSlope) {
        AnimationLibrary a = Settings.animations();
        Moment m = new Moment(fTime, c.fWalked / (a.cast().stepCycle() * fHeight), Math.min(1, c.fWindup), Math.hypot(vx, vy), vy, c.fTiltSpeed,
                c.bTouched ? c.fLieSlope : fSlope);
        PuppetPose p = standing(a, c, bActive, m);
        if (c.bRising) return rising(a, c, p, m);
        if (c.fTilt == 0) return p;
        PuppetPose mFlight = flight(a, c, m).withFace(c.state == State.BLOWN ? Face.SHOCKED : p.face);
        double fFromUpright = Math.abs(Math.IEEEremainder(c.fTilt, 360));
        return p.mix(mFlight, smooth(fFromUpright / FLIGHT_TILT)).turned(c.fTilt, c.bTouched ? c.fLieSlope : 0);
    }

    /** Come il personaggio si appoggia al terreno in questo istante. */
    public static Support supportOf(CharacterComponent c) {
        if (c.bRising) return Support.piedi;
        return Settings.animations().of(situation(c)).support();
    }

    static PuppetPose from(Frame f) {
        return new PuppetPose(f.get(Channel.busto), f.get(Channel.testa), f.get(Channel.braccio_vicino), f.get(Channel.gomito_vicino),
                f.get(Channel.braccio_lontano), f.get(Channel.gomito_lontano), f.get(Channel.coscia_vicina), f.get(Channel.ginocchio_vicino),
                f.get(Channel.coscia_lontana), f.get(Channel.ginocchio_lontano), f.get(Channel.respiro), 0, f.face(), 0, f.mirrorHead());
    }

    /**
     * Si rialza dopo un volo: dalla posa in cui si e' fermato raccoglie braccia e gambe restando disteso, si raddrizza
     * raccolto, poi da abbassato si alza nella posa normale p.
     */
    private static PuppetPose rising(AnimationLibrary a, CharacterComponent c, PuppetPose p, Moment m) {
        double fTuck = Tumble.tuck(c), fRoll = Tumble.roll(c), fStand = Tumble.stand(c);
        PuppetPose mBall = pose(a, "abbassato", m);
        if (fStand > 0) return mBall.mix(p, fStand);
        PuppetPose mStart = pose(a, "fermo", m).mix(flight(a, c, m), smooth(Math.abs(c.fRiseFrom) / FLIGHT_TILT));
        return mStart.mix(mBall, fTuck).withFace(fRoll < 0.5 ? Face.SHOCKED : Face.NORMAL)
                .turned(c.fTilt, c.fRiseSlope * (1 - fRoll));
    }

    /** Situazione, tra quelle di Cast.SITUATIONS, senza contare i passaggi dall'una all'altra. */
    private static String situation(CharacterComponent c) {
        if (c.state == State.BLOWN) return "volo";
        if (c.state == State.AIRBORNE) return "salto";
        if (c.fWindup > 0) return "carica_salto";
        return c.bCrouched ? "abbassato" : c.bWalking ? "cammino" : "fermo";
    }

    private static PuppetPose standing(AnimationLibrary a, CharacterComponent c, boolean bActive, Moment m) {
        if (c.state == State.BLOWN) return pose(a, "fermo", m).withFace(Face.SHOCKED);
        PuppetPose p = pose(a, situation(c), m);
        if (c.state == State.AIRBORNE) {
            double u = MathUtils.clamp(c.fStateTime / (c.bJumped ? a.cast().jumpPushTime() : a.cast().fallTime()), 0, 1);
            Moment mFull = new Moment(m.time(), m.cycles(), 1, m.speed(), m.verticalSpeed(), m.spin(), m.slope());
            return (c.bJumped ? pose(a, "carica_salto", mFull) : pose(a, "fermo", m)).mix(p, u);
        }
        if (c.fWindup > 0) return p;
        double fLanding = a.cast().landingTime();
        if (c.bLanding && c.fStateTime < fLanding && !c.bCrouched) {
            p = p.mix(pose(a, "abbassato", m), a.cast().landingAmount() * Math.sin(Math.PI * c.fStateTime / fLanding));
        }
        return bActive ? p.aiming(c.fAim, c.nFacing, c.bWalking ? Face.NORMAL : Face.AIMING) : p;
    }

    /** Sbalzato: in aria nuota, sul suolo e' lungo disteso. */
    private static PuppetPose flight(AnimationLibrary a, CharacterComponent c, Moment m) {
        return pose(a, "volo", m).mix(pose(a, "disteso", m), smooth(c.fLying));
    }

    private static PuppetPose pose(AnimationLibrary a, String mSituation, Moment m) {
        return from(a.of(mSituation).sample(m, a::get));
    }

    // ---- composizione ----

    /** Braccio vicino lungo la mira (radianti nel mondo), testa un po' girata verso il bersaglio. */
    private PuppetPose aiming(double fAim, int nFacing, Face mFace) {
        double fForward = Math.cos(fAim) * nFacing, fDown = Math.sin(fAim);
        double fArm = Math.toDegrees(Math.atan2(fForward, fDown));
        double fRise = -Math.toDegrees(Math.asin(MathUtils.clamp(fDown, -1, 1)));
        return new PuppetPose(this.lean, this.head + fRise * 0.25, fArm - AIM_ELBOW, AIM_ELBOW, this.farArm, this.farElbow,
                this.nearThigh, this.nearKnee, this.farThigh, this.farKnee, this.breath, this.turn, mFace, this.slope, this.mirrorHead);
    }

    /** Stessa posa con cosce e ginocchia piu' piegate (gradi). */
    PuppetPose bent(double fNearThigh, double fNearKnee, double fFarThigh, double fFarKnee) {
        return new PuppetPose(this.lean, this.head, this.nearArm, this.nearElbow, this.farArm, this.farElbow,
                this.nearThigh + fNearThigh, this.nearKnee + fNearKnee, this.farThigh + fFarThigh, this.farKnee + fFarKnee,
                this.breath, this.turn, this.face, this.slope, this.mirrorHead);
    }

    /** Posa intermedia: u = 0 questa, u = 1 l'altra (di cui prende la faccia). */
    private PuppetPose mix(PuppetPose o, double u) {
        return new PuppetPose(lerp(this.lean, o.lean, u), lerp(this.head, o.head, u),
                lerp(this.nearArm, o.nearArm, u), lerp(this.nearElbow, o.nearElbow, u),
                lerp(this.farArm, o.farArm, u), lerp(this.farElbow, o.farElbow, u),
                lerp(this.nearThigh, o.nearThigh, u), lerp(this.nearKnee, o.nearKnee, u),
                lerp(this.farThigh, o.farThigh, u), lerp(this.farKnee, o.farKnee, u),
                lerp(this.breath, o.breath, u), lerp(this.turn, o.turn, u), o.face, lerp(this.slope, o.slope, u), o.mirrorHead);
    }

    private PuppetPose turned(double fTurn, double fSlope) {
        return new PuppetPose(this.lean, this.head, this.nearArm, this.nearElbow, this.farArm, this.farElbow,
                this.nearThigh, this.nearKnee, this.farThigh, this.farKnee, this.breath, fTurn, this.face, fSlope, this.mirrorHead);
    }

    /**
     * Testa verso un punto, fino a MAX_LOOK rispetto al corpo: se e' dietro si specchia e gira dal lato opposto.
     * @param dx distanza del punto dalla testa (px nel mondo), con dy
     */
    public PuppetPose lookingAt(double dx, double dy, int nFacing) {
        boolean bBehind = dx * nFacing < 0;
        double fUp = Math.toDegrees(Math.atan2(-dy, Math.abs(dx)));
        // Il collo sta sul busto: si toglie la sua inclinazione.
        double fHead = MathUtils.clamp((bBehind ? -fUp : fUp) + this.lean, -MAX_LOOK, MAX_LOOK);
        return new PuppetPose(this.lean, fHead, this.nearArm, this.nearElbow, this.farArm, this.farElbow,
                this.nearThigh, this.nearKnee, this.farThigh, this.farKnee, this.breath, this.turn, this.face, this.slope, bBehind);
    }

    PuppetPose withFace(Face mFace) {
        return new PuppetPose(this.lean, this.head, this.nearArm, this.nearElbow, this.farArm, this.farElbow,
                this.nearThigh, this.nearKnee, this.farThigh, this.farKnee, this.breath, this.turn, mFace, this.slope, this.mirrorHead);
    }

    /** Da 0 a 1 con partenza e arrivo morbidi. */
    private static double smooth(double u) {
        double c = MathUtils.clamp(u, 0, 1);
        return c * c * (3 - 2 * c);
    }

    private static double lerp(double a, double b, double u) {
        return a + (b - a) * u;
    }
}
