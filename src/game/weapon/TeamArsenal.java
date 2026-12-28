package game.weapon;

import core.log.Log;
import core.log.LogCategory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**********************************************************************************************
 * Inventario di una squadra: armi e munizioni condivise da tutti i componenti, divise per categoria.
 * L'arma personale del capitano non e' della squadra: compare in coda alla sua categoria solo nel turno del
 * capitano, con colpi infiniti. Tiene l'ultima scelta della squadra; se non e' piu' disponibile si usa la prima
 * arma della stessa categoria, o della prima categoria successiva che ne ha.
 */
public final class TeamArsenal {

    /** Munizioni per arma (-1 = infinite), in ordine di arrivo. */
    private final Map<WeaponDef, Integer> mAmmo = new LinkedHashMap<>();
    private final Optional<WeaponDef> mCaptainWeapon;
    private WeaponCategory mCategory = WeaponCategory.ARMA;
    private WeaponDef mChoice = null;


    public TeamArsenal(List<WeaponDef> mStart, Optional<WeaponDef> mCaptainWeapon) {
        for (WeaponDef w : mStart) this.add(w, w.ammo());
        if (mCaptainWeapon.isPresent() && !mCaptainWeapon.get().captainOnly()) {
            Log.error(LogCategory.WEAPON, "'" + mCaptainWeapon.get().id() + "' non e' un'arma da capitano (captain.only=false): ignorata");
            mCaptainWeapon = Optional.empty();
        }
        this.mCaptainWeapon = mCaptainWeapon;
        if (!mStart.isEmpty()) this.mCategory = mStart.getFirst().category();
    }

    /** Arma nuova o munizioni in piu' (nAmmo -1 = infinite); le infinite restano infinite. */
    public void add(WeaponDef w, int nAmmo) {
        Integer nOld = this.mAmmo.get(w);
        if (nOld == null) {
            this.mAmmo.put(w, nAmmo);
        } else if (nOld >= 0) {
            this.mAmmo.put(w, nAmmo < 0 ? -1 : nOld + nAmmo);
        }
    }

    /** Munizioni rimaste: -1 = infinite, 0 = finite o arma che la squadra non ha. */
    public int ammo(WeaponDef w) {
        if (this.isCaptainWeapon(w)) return -1;
        return this.mAmmo.getOrDefault(w, 0);
    }

    public boolean has(WeaponDef w) {
        return this.mAmmo.containsKey(w);
    }

    /** Usa un colpo; false se l'arma non ha munizioni. Col trucco delle munizioni infinite non consuma. */
    public boolean consume(WeaponDef w, boolean bInfiniteCheat) {
        if (bInfiniteCheat) return this.has(w) || this.isCaptainWeapon(w);
        int n = this.ammo(w);
        if (n == 0) return false;
        if (n > 0) this.mAmmo.put(w, n - 1);
        return true;
    }

    /** Armi della categoria con munizioni (col trucco anche quelle finite); quella del capitano in coda solo nel suo turno. */
    public List<WeaponDef> available(WeaponCategory c, boolean bCaptainTurn, boolean bInfiniteCheat) {
        List<WeaponDef> mOut = new ArrayList<>();
        this.mAmmo.forEach((w, n) -> {
            if (w.category() == c && (n != 0 || bInfiniteCheat)) mOut.add(w);
        });
        if (bCaptainTurn) this.mCaptainWeapon.filter(w -> w.category() == c).ifPresent(mOut::add);
        return mOut;
    }

    /** Arma da usare ora; null se la squadra non ha piu' niente da sparare. */
    public WeaponDef selected(boolean bCaptainTurn, boolean bInfiniteCheat) {
        WeaponCategory c = this.resolvedCategory(bCaptainTurn, bInfiniteCheat);
        if (c == null) return null;
        List<WeaponDef> mList = this.available(c, bCaptainTurn, bInfiniteCheat);
        return mList.contains(this.mChoice) ? this.mChoice : mList.getFirst();
    }

    /** Prima arma della categoria successiva che ne ha (le vuote si saltano). */
    public void nextCategory(boolean bCaptainTurn, boolean bInfiniteCheat) {
        WeaponCategory c = this.resolvedCategory(bCaptainTurn, bInfiniteCheat);
        if (c == null) return;
        WeaponCategory[] mAll = WeaponCategory.values();
        for (int i = 1; i <= mAll.length; i++) {
            WeaponCategory n = mAll[(c.ordinal() + i) % mAll.length];
            List<WeaponDef> mList = this.available(n, bCaptainTurn, bInfiniteCheat);
            if (mList.isEmpty()) continue;
            this.mCategory = n;
            this.mChoice = mList.getFirst();
            return;
        }
    }

    /** Arma successiva (nStep 1) o precedente (-1) nella categoria corrente, in tondo. */
    public void cycle(int nStep, boolean bCaptainTurn, boolean bInfiniteCheat) {
        WeaponDef w = this.selected(bCaptainTurn, bInfiniteCheat);
        if (w == null || nStep == 0) return;
        List<WeaponDef> mList = this.available(w.category(), bCaptainTurn, bInfiniteCheat);
        int i = Math.floorMod(mList.indexOf(w) + Integer.signum(nStep), mList.size());
        this.mCategory = w.category();
        this.mChoice = mList.get(i);
    }

    /** Trucco di prova: tutte le armi del catalogo (non quelle da capitano), con colpi infiniti. */
    public void giveAll(WeaponCatalog c) {
        for (WeaponDef w : c.all()) {
            if (!w.captainOnly()) this.add(w, -1);
        }
    }

    private boolean isCaptainWeapon(WeaponDef w) {
        return this.mCaptainWeapon.isPresent() && this.mCaptainWeapon.get().equals(w);
    }

    /** Categoria scelta se ha armi, altrimenti la prima successiva che ne ha; null se tutte vuote. */
    private WeaponCategory resolvedCategory(boolean bCaptainTurn, boolean bInfiniteCheat) {
        WeaponCategory[] mAll = WeaponCategory.values();
        for (int i = 0; i < mAll.length; i++) {
            WeaponCategory c = mAll[(this.mCategory.ordinal() + i) % mAll.length];
            if (!this.available(c, bCaptainTurn, bInfiniteCheat).isEmpty()) return c;
        }
        return null;
    }
}
