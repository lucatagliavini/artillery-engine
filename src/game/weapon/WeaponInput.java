package game.weapon;

/**********************************************************************************************
 * Traduce tasti e mouse grezzi in comandi delle armi. Il tasto centrale cambia categoria solo se cliccato:
 * se trascinato sposta la camera (debug). La rotella cambia arma, tranne con Ctrl (zoom di debug).
 */
public final class WeaponInput {

    /** Oltre questo spostamento (px virtuali) il tasto centrale e' un trascinamento. */
    private static final double CLICK_REACH = 6.0;

    private boolean bMiddleDown = false;
    private double fPressX, fPressY, fFarthest;


    /**
     * @param bFire spazio o click sinistro tenuti
     * @param bMiddle tasto centrale tenuto
     * @param fMouseX posizione del mouse (px virtuali)
     * @param fScroll rotella in questo step (positivo = verso l'alto)
     * @param bCtrl Ctrl tenuto
     */
    public WeaponCommand step(boolean bFire, boolean bMiddle, double fMouseX, double fMouseY, double fScroll, boolean bCtrl) {
        boolean bCategory = false;
        if (bMiddle && !this.bMiddleDown) {
            this.fPressX = fMouseX;
            this.fPressY = fMouseY;
            this.fFarthest = 0;
        }
        if (bMiddle || this.bMiddleDown) {
            this.fFarthest = Math.max(this.fFarthest, Math.hypot(fMouseX - this.fPressX, fMouseY - this.fPressY));
        }
        if (!bMiddle && this.bMiddleDown) bCategory = this.fFarthest < CLICK_REACH;
        this.bMiddleDown = bMiddle;
        int nCycle = (bCtrl || fScroll == 0) ? 0 : (fScroll < 0 ? 1 : -1);
        return new WeaponCommand(bFire, bCategory, nCycle);
    }
}
