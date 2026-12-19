package graphics.weapon;

import game.weapon.PlaneDef;
import game.weapon.WeaponCatalog;
import game.weapon.WeaponDef;
import game.weapon.WeaponParams;
import graphics.puppet.PuppetParts.Sprite;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Immagini di tutte le armi e dei velivoli, caricate una volta all'avvio: non dipendono dalla mappa. */
public final class WeaponArt {

    private final Map<WeaponDef, WeaponSprites> mSprites = new HashMap<>();
    private final Map<PlaneDef, Sprite[]> mPlanes = new HashMap<>();


    private WeaponArt() {
    }

    /**
     * @param mRoot cartella delle armi
     * @param fFigureHeight altezza di un personaggio nel mondo (px)
     */
    public static WeaponArt load(WeaponCatalog mCatalog, Path mRoot, double fFigureHeight) {
        WeaponArt a = new WeaponArt();
        for (WeaponDef d : mCatalog.all()) {
            a.mSprites.put(d, WeaponSprites.load(d, fFigureHeight));
            if (d.params() instanceof WeaponParams.AirStrike p) {
                a.mPlanes.computeIfAbsent(p.plane(), k -> WeaponSprites.plane(mRoot, k, fFigureHeight));
            }
        }
        return a;
    }

    public WeaponSprites of(WeaponDef d) {
        return this.mSprites.get(d);
    }

    public Sprite plane(PlaneDef p, int nLevel) {
        return this.mPlanes.get(p)[nLevel];
    }
}
