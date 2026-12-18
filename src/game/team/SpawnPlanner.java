package game.team;

import core.config.CharacterSettings.SpawnMode;
import core.log.Log;
import core.log.LogCategory;
import terrain.TerrainMask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**********************************************************************************************
 * Punti da cui cadono i personaggi a inizio partita (design sez. 5.6): sopra terreno asciutto, quasi piano e a
 * cielo aperto, distanziati tra loro. Se la mappa e' troppo stretta la distanza si riduce, senza mai insistere all'infinito.
 */
public final class SpawnPlanner {

    /** Punto di caduta: squadra e centro del personaggio. */
    public record Spot(int team, double x, double y) {
    }

    /** Altezza della caduta (px). */
    private static final double DROP_HEIGHT = 250.0;
    /** Quanto il terreno deve stare sopra l'acqua (px). */
    private static final double DRY_MARGIN = 30.0;
    /** Tentativi casuali prima di ridurre la distanza. */
    private static final int ATTEMPTS = 20;
    /** Di quanto si allarga la fascia centrale quando i personaggi non ci stanno. */
    private static final double AREA_STEP = 0.2;


    private SpawnPlanner() {
    }

    /**
     * @param fWaterY quota dell'acqua a riposo
     * @param nPerTeam personaggi per ognuna delle due squadre
     * @param fDistance distanza orizzontale minima voluta (px)
     * @param fArea frazione centrale della mappa in cui cadono (0-1]; si allarga se non ci stanno
     * @param r raggio di un personaggio
     * @return posti a squadre alternate; meno del richiesto solo se la mappa non ne ha altri
     */
    public static List<Spot> plan(TerrainMask m, double fWaterY, SpawnMode mMode, int nPerTeam, double fDistance, double fArea, double r, Random mRandom) {
        double[] mDrops = dropHeights(m, fWaterY, r);
        int nWanted = 2 * nPerTeam;
        // Prima nella fascia centrale, a distanza piena; se non ci stanno la fascia si allarga fino a tutta la mappa.
        for (double a = fArea; a < 1.0; a += AREA_STEP) {
            List<Integer> mCentral = columns(mDrops, a);
            for (int i = 0; i < ATTEMPTS; i++) {
                List<Integer> mPicked = pick(mCentral, mMode, nPerTeam, fDistance, mRandom);
                if (mPicked.size() == nWanted) return spots(mPicked, mDrops);
            }
            Log.info(LogCategory.MATCH, String.format(Locale.ROOT, "Fascia centrale del %.0f%% stretta per %d personaggi: la allargo", 100.0 * a, nWanted));
        }
        List<Integer> mColumns = columns(mDrops, 1.0);

        for (double d = fDistance; ; d /= 2.0) {
            for (int i = 0; i < ATTEMPTS; i++) {
                List<Integer> mPicked = pick(mColumns, mMode, nPerTeam, d, mRandom);
                if (mPicked.size() == nWanted) return spots(mPicked, mDrops);
            }
            if (d / 2.0 < 2.0 * r) break;
            Log.warn(LogCategory.MATCH, String.format(Locale.ROOT, "Poco spazio per %d personaggi a %.0f px: provo a %.0f", nWanted, d, d / 2.0));
        }
        List<Integer> mPacked = pack(mColumns, mMode, nWanted, 2.0 * r, mRandom);
        if (mPacked.size() < nWanted) {
            Log.error(LogCategory.MATCH, "Terreno asciutto insufficiente: " + mPacked.size() + " posti su " + nWanted);
        } else {
            Log.warn(LogCategory.MATCH, "Poco spazio: personaggi uno accanto all'altro");
        }
        return spots(mPacked, mDrops);
    }

    /** Colonne dove si puo' atterrare, nella fascia centrale larga fArea della mappa. */
    private static List<Integer> columns(double[] mDrops, double fArea) {
        double fMargin = mDrops.length * (1.0 - Math.min(fArea, 1.0)) / 2.0;
        List<Integer> mColumns = new ArrayList<>();
        for (int x = 0; x < mDrops.length; x++) {
            if (!Double.isNaN(mDrops[x]) && x >= fMargin && x < mDrops.length - fMargin) mColumns.add(x);
        }
        return mColumns;
    }

    /** Colonne casuali a distanza almeno fDistance, squadre alternate; meno di 2*nPerTeam se non ci stanno. */
    private static List<Integer> pick(List<Integer> mColumns, SpawnMode mMode, int nPerTeam, double fDistance, Random mRandom) {
        int nHalf = mColumns.size() / 2;
        boolean bGrouped = mMode == SpawnMode.GROUPED;
        List<Integer> mLeft = new ArrayList<>(bGrouped ? mColumns.subList(0, nHalf) : mColumns);
        List<Integer> mRight = bGrouped ? new ArrayList<>(mColumns.subList(nHalf, mColumns.size())) : mLeft;
        Collections.shuffle(mLeft, mRandom);
        if (bGrouped) Collections.shuffle(mRight, mRandom);
        List<Integer> mPicked = new ArrayList<>();
        for (int i = 0; i < 2 * nPerTeam; i++) {
            Integer x = firstFar(i % 2 == 0 ? mLeft : mRight, mPicked, fDistance);
            if (x == null) break;
            mPicked.add(x);
        }
        return mPicked;
    }

    private static Integer firstFar(List<Integer> mColumns, List<Integer> mPicked, double fDistance) {
        for (int x : mColumns) {
            boolean bFar = true;
            for (int p : mPicked) bFar &= x != p && Math.abs(x - p) >= fDistance;
            if (bFar) return x;
        }
        return null;
    }

    /** Quante piu' colonne possibile da sinistra a destra, al massimo nWanted, a squadre alternate. */
    private static List<Integer> pack(List<Integer> mColumns, SpawnMode mMode, int nWanted, double fDistance, Random mRandom) {
        List<Integer> mPacked = new ArrayList<>();
        for (int x : mColumns) {
            if (mPacked.isEmpty() || x - mPacked.getLast() >= fDistance) mPacked.add(x);
        }
        Collections.shuffle(mPacked, mRandom);
        List<Integer> mKept = new ArrayList<>(mPacked.subList(0, Math.min(nWanted, mPacked.size())));
        if (mMode != SpawnMode.GROUPED) return mKept;
        Collections.sort(mKept);
        int nLeft = (mKept.size() + 1) / 2;
        List<Integer> mAlternate = new ArrayList<>();
        for (int i = 0; i < mKept.size(); i++) mAlternate.add(mKept.get(i % 2 == 0 ? i / 2 : nLeft + i / 2));
        return mAlternate;
    }

    private static List<Spot> spots(List<Integer> mColumns, double[] mDrops) {
        List<Spot> mSpots = new ArrayList<>();
        for (int i = 0; i < mColumns.size(); i++) mSpots.add(new Spot(i % 2, mColumns.get(i) + 0.5, mDrops[mColumns.get(i)]));
        return mSpots;
    }

    /** Quota di partenza della caduta per ogni colonna; NaN dove non si puo' atterrare. */
    private static double[] dropHeights(TerrainMask m, double fWaterY, double r) {
        int w = m.width(), h = m.height();
        int[] mSky = new int[w], mSurface = new int[w];
        int nSky = h;
        for (int x = 0; x < w; x++) {
            int y = 0;
            while (y < h && m.isSolid(x, y)) y++;
            mSky[x] = y;
            nSky = Math.min(nSky, y);
            while (y < h && !m.isSolid(x, y)) y++;
            mSurface[x] = y;
        }
        double[] mDrops = new double[w];
        int nFoot = (int) Math.ceil(r), nAround = (int) Math.ceil(2.0 * r);
        for (int x = 0; x < w; x++) mDrops[x] = dropHeight(mSky, mSurface, nSky, x, nFoot, nAround, fWaterY - DRY_MARGIN, r);
        return mDrops;
    }

    private static double dropHeight(int[] mSky, int[] mSurface, int nSky, int x, int nFoot, int nAround, double fLowest, double r) {
        if (x < nAround || x + nAround >= mSurface.length) return Double.NaN;
        int nTop = mSurface[x];
        for (int i = x - nAround; i <= x + nAround; i++) {
            // Colonna attaccata al bordo alto (la superficie trovata sarebbe quella di una cavita') o troppo bassa.
            if (mSky[i] != nSky || mSurface[i] > fLowest) return Double.NaN;
            if (Math.abs(i - x) > nFoot) continue;
            if (Math.abs(mSurface[i] - mSurface[x]) > r) return Double.NaN;
            nTop = Math.min(nTop, mSurface[i]);
        }
        if (nTop - nSky < 3.0 * r) return Double.NaN;
        return Math.max(nTop - DROP_HEIGHT, nSky + 2.0 * r);
    }
}
