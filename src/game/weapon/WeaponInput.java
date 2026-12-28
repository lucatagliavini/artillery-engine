package game.weapon;

/**********************************************************************************************
 * Traduce tasti e mouse grezzi in comandi delle armi. La rotella cambia arma uno scatto alla volta (anche con rotelle fluide e
 * touchpad, che mandano tanti passi piccoli), tranne con Ctrl (zoom di debug).
 */
public final class WeaponInput {

    /** Rotella per uno scatto (la stessa unita' dello zoom di debug). */
    private static final double WHEEL_NOTCH = 40.0;

    private boolean bFireDown = false;
    private boolean bLeftDown = false;
    private double fWheel = 0.0;


    /**
     * @param bSpace spazio tenuto
     * @param bLeft click sinistro tenuto
     * @param mCategory categoria del tasto appena premuto (1, 2, 3); null = nessuno
     * @param fScroll rotella in questo step (positivo = verso l'alto)
     * @param bCtrl Ctrl tenuto
     */
    public WeaponCommand step(boolean bSpace, boolean bLeft, WeaponCategory mCategory, double fScroll, boolean bCtrl) {
        boolean bFire = bSpace || bLeft;
        boolean bFirePressed = bFire && !this.bFireDown, bClickPressed = bLeft && !this.bLeftDown;
        this.bFireDown = bFire;
        this.bLeftDown = bLeft;
        return new WeaponCommand(bFire, bFirePressed, bClickPressed, mCategory, this.wheel(fScroll, bCtrl));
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
