package game.weapon;

/**********************************************************************************************
 * Traduce tasti e mouse grezzi in comandi delle armi. Il tasto centrale cambia categoria solo se cliccato:
 * se trascinato sposta la camera (debug). La rotella cambia arma uno scatto alla volta (anche con rotelle fluide e
 * touchpad, che mandano tanti passi piccoli), tranne con Ctrl (zoom di debug).
 */
public final class WeaponInput {

    /** Oltre questo spostamento (px virtuali) il tasto centrale e' un trascinamento. */
    private static final double CLICK_REACH = 6.0;
    /** Rotella per uno scatto (la stessa unita' dello zoom di debug). */
    private static final double WHEEL_NOTCH = 40.0;

    private boolean bMiddleDown = false;
    private boolean bFireDown = false;
    private boolean bLeftDown = false;
    private double fPressX, fPressY, fFarthest;
    private double fWheel = 0.0;


    /**
     * @param bSpace spazio tenuto
     * @param bLeft click sinistro tenuto
     * @param bMiddle tasto centrale tenuto
     * @param fMouseX posizione del mouse (px virtuali)
     * @param fScroll rotella in questo step (positivo = verso l'alto)
     * @param bCtrl Ctrl tenuto
     */
    public WeaponCommand step(boolean bSpace, boolean bLeft, boolean bMiddle, double fMouseX, double fMouseY, double fScroll, boolean bCtrl) {
        boolean bFire = bSpace || bLeft;
        boolean bFirePressed = bFire && !this.bFireDown, bClickPressed = bLeft && !this.bLeftDown;
        this.bFireDown = bFire;
        this.bLeftDown = bLeft;
        return new WeaponCommand(bFire, bFirePressed, bClickPressed, this.middleClick(bMiddle, fMouseX, fMouseY), this.wheel(fScroll, bCtrl));
    }

    private boolean middleClick(boolean bMiddle, double fMouseX, double fMouseY) {
        if (bMiddle && !this.bMiddleDown) {
            this.fPressX = fMouseX;
            this.fPressY = fMouseY;
            this.fFarthest = 0;
        }
        if (bMiddle || this.bMiddleDown) {
            this.fFarthest = Math.max(this.fFarthest, Math.hypot(fMouseX - this.fPressX, fMouseY - this.fPressY));
        }
        boolean bClick = !bMiddle && this.bMiddleDown && this.fFarthest < CLICK_REACH;
        this.bMiddleDown = bMiddle;
        return bClick;
    }

    /** Un'arma per scatto: il resto si somma ai passi successivi. Verso il basso (negativo) = arma successiva. */
    private int wheel(double fScroll, boolean bCtrl) {
        if (bCtrl) {
            this.fWheel = 0;
            return 0;
        }
        if (fScroll != 0 && Math.signum(fScroll) != Math.signum(this.fWheel)) this.fWheel = 0;
        this.fWheel += fScroll;
        if (Math.abs(this.fWheel) < WHEEL_NOTCH) return 0;
        int nStep = this.fWheel < 0 ? 1 : -1;
        this.fWheel += nStep * WHEEL_NOTCH;
        return nStep;
    }
}
