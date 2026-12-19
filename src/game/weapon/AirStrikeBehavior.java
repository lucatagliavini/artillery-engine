package game.weapon;

import game.Bodies;

/** Incursione: un aereo attraversa la mappa e sgancia una fila di bombe centrata sul punto scelto col mouse. */
public record AirStrikeBehavior(WeaponParams.AirStrike params) implements WeaponBehavior {

    @Override
    public boolean charged() {
        return false;
    }

    @Override
    public void fire(ShotContext s, double fCharge) {
        int nWidth = s.mask().width(), nBombs = this.params.bombs();
        double[] mDrops = dropXs(clampTarget(s.targetX(), nBombs, this.params.bombSpacing(), nWidth), nBombs, this.params.bombSpacing());
        // Vola col vento: verso sinistra le bombe si sganciano in ordine inverso.
        boolean bLeft = s.wind() < 0;
        if (bLeft) {
            for (int i = 0; i < nBombs / 2; i++) {
                double f = mDrops[i];
                mDrops[i] = mDrops[nBombs - 1 - i];
                mDrops[nBombs - 1 - i] = f;
            }
        }
        double fSpeed = this.params.plane().speed(), fHalf = this.params.plane().size() / 2;
        Bodies.aircraft(s.world(), bLeft ? nWidth + fHalf : -fHalf, this.params.plane().altitude(),
                bLeft ? -fSpeed : fSpeed, fHalf, mDrops, s.weapon(), s.shooter());
    }

    /** Punto scelto, spostato quanto basta perche' tutta la fila stia nella mappa; se non ci sta, al centro. */
    public static double clampTarget(double fTargetX, int nBombs, double fSpacing, double fWidth) {
        double fHalf = (nBombs - 1) * fSpacing / 2.0;
        if (2 * fHalf >= fWidth) return fWidth / 2.0;
        return Math.max(fHalf, Math.min(fWidth - fHalf, fTargetX));
    }

    /** x delle bombe, da sinistra a destra, centrate sul punto. */
    public static double[] dropXs(double fTargetX, int nBombs, double fSpacing) {
        double[] x = new double[nBombs];
        for (int i = 0; i < nBombs; i++) x[i] = fTargetX + (i - (nBombs - 1) / 2.0) * fSpacing;
        return x;
    }
}
