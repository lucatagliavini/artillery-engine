package game.weapon;

/** Comandi delle armi da script di debug (fire, category, cycle): rendono le prove ripetibili. */
public final class ScriptedWeapon {

    private double fFireTime = 0.0;
    private boolean bFirePress = false;
    private boolean bFireOnce = false;
    private boolean bCategory = false;
    private int nCycle = 0;


    /** Sparo premuto e tenuto per fSeconds (0 = un solo step: armi senza carica). */
    public void fire(double fSeconds) {
        this.bFirePress = true;
        if (fSeconds <= 0) this.bFireOnce = true;
        else this.fFireTime = fSeconds;
    }

    public void category() {
        this.bCategory = true;
    }

    public void cycle(int nStep) {
        this.nCycle = Integer.signum(nStep);
    }

    /** Comando dello step: quello dello script, unito a quello del giocatore. */
    public WeaponCommand next(WeaponCommand mPlayer, double fDeltaTime) {
        boolean bFire = this.bFireOnce || this.fFireTime > 0;
        WeaponCommand c = new WeaponCommand(bFire || mPlayer.fireHeld(), this.bFirePress || mPlayer.firePressed(), mPlayer.clickPressed(),
                this.bCategory || mPlayer.nextCategory(), this.nCycle != 0 ? this.nCycle : mPlayer.cycle());
        this.fFireTime -= fDeltaTime;
        this.bFirePress = false;
        this.bFireOnce = false;
        this.bCategory = false;
        this.nCycle = 0;
        return c;
    }
}
