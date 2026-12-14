package terrain;

import core.config.MapSettings;
import core.log.Log;
import core.log.LogCategory;
import math.noise.PerlinNoise;

import java.util.Locale;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicLong;

/**********************************************************************************************
 * Generatore procedurale della mappa (deterministico per seed):
 * superficie Perlin 1D con coste che scendono verso i muri, cavita' Perlin 2D, rimozione dei
 * pezzi isolati troppo piccoli, muri BEDROCK a sinistra, destra e in alto.
 */
public final class TerrainGenerator {

    private static final AtomicLong SEED_COUNTER = new AtomicLong();


    private TerrainGenerator() {
    }

    /** Seed configurato oppure uno nuovo casuale (diverso a ogni chiamata). */
    public static long resolveSeed(OptionalLong mConfigured) {
        if (mConfigured.isPresent()) return mConfigured.getAsLong();
        return splitMix64(System.nanoTime() ^ (SEED_COUNTER.incrementAndGet() * 0x9E3779B97F4A7C15L));
    }

    public static TerrainMask generate(int nWidth, int nHeight, long nSeed, MapSettings s) {
        long nStart = System.nanoTime();
        TerrainMask mMask = new TerrainMask(nWidth, nHeight);
        PerlinNoise mNoise = new PerlinNoise(nSeed);

        // 1-3: superficie, coste, riempimento.
        for (int x = 0; x < nWidth; x++) {
            double fSurface = nHeight * s.groundBase()
                    + mNoise.fbm1(x * s.surfaceScale(), s.octaves(), s.persistence()) * nHeight * s.groundAmplitude();
            double fFalloffWidth = nWidth * s.edgeFalloff();
            if (fFalloffWidth > 0) {
                double fT = Math.min(x, nWidth - 1 - x) / fFalloffWidth;
                if (fT < 1.0) {
                    double fSmooth = fT * fT * (3.0 - 2.0 * fT);
                    fSurface = (nHeight + 10) + (fSurface - (nHeight + 10)) * fSmooth;
                }
            }
            int nTop = Math.max(0, (int) Math.ceil(fSurface));
            for (int y = nTop; y < nHeight; y++) {
                // 4: cavita'. La soglia sale verso 1 avvicinandosi alla superficie (nessuna
                // cavita' entro caveMinDepth, sfumatura fino a 2*caveMinDepth): niente bordi dritti.
                double fDepth = y - fSurface;
                double fThreshold = caveThreshold(s, fDepth);
                boolean bCave = fThreshold < 1.0
                        && mNoise.fbm2(x * s.caveScale() + 1000.0, y * s.caveScale() + 1000.0, 2, 0.5) > fThreshold;
                if (!bCave) mMask.set(x, y, TerrainMask.DIRT);
            }
        }

        // 5: pezzi isolati.
        int nRemovedChunks = removeSmallChunks(mMask, s.minChunkPixels());

        // 6: muri indistruttibili.
        int b = Math.min(s.borderThickness(), Math.min(nWidth, nHeight));
        for (int y = 0; y < nHeight; y++) {
            for (int x = 0; x < b; x++) {
                mMask.set(x, y, TerrainMask.BEDROCK);
                mMask.set(nWidth - 1 - x, y, TerrainMask.BEDROCK);
            }
        }
        for (int y = 0; y < b; y++) {
            for (int x = 0; x < nWidth; x++) mMask.set(x, y, TerrainMask.BEDROCK);
        }

        // 7-8: log e maschera pulita.
        double fSolid = 100.0 * mMask.solidCount() / ((double) nWidth * nHeight);
        long nMs = (System.nanoTime() - nStart) / 1_000_000;
        Log.info(LogCategory.TERRAIN, String.format(Locale.ROOT,
                "Mappa generata: %dx%d, seed=%d, solido=%.1f%%, pezzi rimossi=%d, %d ms",
                nWidth, nHeight, nSeed, fSolid, nRemovedChunks, nMs));
        mMask.consumeDirtyRect();
        return mMask;
    }

    /** Soglia effettiva delle cavita' alla profondita' data sotto la superficie. */
    private static double caveThreshold(MapSettings s, double fDepth) {
        double fMin = s.caveMinDepth();
        if (fMin <= 0) return s.caveThreshold();
        if (fDepth <= fMin) return 1.0;
        double fT = Math.min(1.0, (fDepth - fMin) / fMin);
        double fSmooth = fT * fT * (3.0 - 2.0 * fT);
        return 1.0 + (s.caveThreshold() - 1.0) * fSmooth;
    }

    /** Flood fill 4-connesso iterativo sul DIRT: componenti sotto la soglia diventano EMPTY. */
    private static int removeSmallChunks(TerrainMask mMask, int nMinPixels) {
        if (nMinPixels <= 1) return 0;
        int nW = mMask.width(), nH = mMask.height();
        boolean[] mSeen = new boolean[nW * nH];
        int[] mStack = new int[nW * nH];
        int[] mComponent = new int[nW * nH];
        int nRemoved = 0;
        for (int nStart = 0; nStart < nW * nH; nStart++) {
            if (mSeen[nStart] || mMask.get(nStart % nW, nStart / nW) != TerrainMask.DIRT) continue;
            int nTop = 0, nSize = 0;
            mStack[nTop++] = nStart;
            mSeen[nStart] = true;
            while (nTop > 0) {
                int i = mStack[--nTop];
                mComponent[nSize++] = i;
                int x = i % nW, y = i / nW;
                if (x > 0) nTop = push(mMask, mSeen, mStack, nTop, x - 1, y, nW);
                if (x < nW - 1) nTop = push(mMask, mSeen, mStack, nTop, x + 1, y, nW);
                if (y > 0) nTop = push(mMask, mSeen, mStack, nTop, x, y - 1, nW);
                if (y < nH - 1) nTop = push(mMask, mSeen, mStack, nTop, x, y + 1, nW);
            }
            if (nSize < nMinPixels) {
                for (int k = 0; k < nSize; k++) mMask.set(mComponent[k] % nW, mComponent[k] / nW, TerrainMask.EMPTY);
                nRemoved++;
            }
        }
        return nRemoved;
    }

    private static int push(TerrainMask mMask, boolean[] mSeen, int[] mStack, int nTop, int x, int y, int nW) {
        int j = y * nW + x;
        if (!mSeen[j] && mMask.get(x, y) == TerrainMask.DIRT) {
            mSeen[j] = true;
            mStack[nTop++] = j;
        }
        return nTop;
    }

    private static long splitMix64(long nZ) {
        nZ += 0x9E3779B97F4A7C15L;
        nZ = (nZ ^ (nZ >>> 30)) * 0xBF58476D1CE4E5B9L;
        nZ = (nZ ^ (nZ >>> 27)) * 0x94D049BB133111EBL;
        return nZ ^ (nZ >>> 31);
    }
}
