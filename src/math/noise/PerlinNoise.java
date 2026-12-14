package math.noise;

import java.util.Random;

/**********************************************************************************************
 * Rumore di Perlin classico 1D e 2D, deterministico per seed.
 * I valori sono in [-1, 1] e nulli sui punti interi del reticolo.
 * fbm1/fbm2 sommano piu' ottave (frequenza x2, ampiezza x persistenza) normalizzando per la
 * somma delle ampiezze, cosi' il risultato resta in [-1, 1].
 */
public final class PerlinNoise {

    // Gradienti 2D unitari (8 direzioni).
    private static final double INV_SQRT2 = 1.0 / Math.sqrt(2.0);
    private static final double[] GRAD2_X = {1, -1, 0, 0, INV_SQRT2, -INV_SQRT2, INV_SQRT2, -INV_SQRT2};
    private static final double[] GRAD2_Y = {0, 0, 1, -1, INV_SQRT2, INV_SQRT2, -INV_SQRT2, -INV_SQRT2};
    // Il massimo teorico con gradienti unitari e' 0.5 in 1D e sqrt(0.5) in 2D: riscalo a [-1,1].
    private static final double SCALE_1D = 2.0;
    private static final double SCALE_2D = Math.sqrt(2.0);

    private final int[] mPerm = new int[512];


    public PerlinNoise(long nSeed) {
        int[] mBase = new int[256];
        for (int i = 0; i < 256; i++) mBase[i] = i;
        Random mRandom = new Random(nSeed);
        for (int i = 255; i > 0; i--) {
            int j = mRandom.nextInt(i + 1);
            int nTmp = mBase[i];
            mBase[i] = mBase[j];
            mBase[j] = nTmp;
        }
        for (int i = 0; i < 512; i++) this.mPerm[i] = mBase[i & 255];
    }

    /** Rumore 1D in [-1, 1]. */
    public double noise1(double fX) {
        double fFloor = Math.floor(fX);
        int iX = ((int) fFloor) & 255;
        double fU = fX - fFloor;
        double fG0 = grad1(this.mPerm[iX]) * fU;
        double fG1 = grad1(this.mPerm[iX + 1]) * (fU - 1.0);
        return clamp(lerp(fade(fU), fG0, fG1) * SCALE_1D);
    }

    /** Rumore 2D in [-1, 1]. */
    public double noise2(double fX, double fY) {
        double fFloorX = Math.floor(fX), fFloorY = Math.floor(fY);
        int iX = ((int) fFloorX) & 255, iY = ((int) fFloorY) & 255;
        double fU = fX - fFloorX, fV = fY - fFloorY;
        int nAA = this.mPerm[this.mPerm[iX] + iY], nAB = this.mPerm[this.mPerm[iX] + iY + 1];
        int nBA = this.mPerm[this.mPerm[iX + 1] + iY], nBB = this.mPerm[this.mPerm[iX + 1] + iY + 1];
        double fSu = fade(fU), fSv = fade(fV);
        double fBottom = lerp(fSu, dot2(nAA, fU, fV), dot2(nBA, fU - 1, fV));
        double fTop = lerp(fSu, dot2(nAB, fU, fV - 1), dot2(nBB, fU - 1, fV - 1));
        return clamp(lerp(fSv, fBottom, fTop) * SCALE_2D);
    }

    /** Somma di ottave 1D, normalizzata in [-1, 1]. */
    public double fbm1(double fX, int nOctaves, double fPersistence) {
        double fSum = 0, fAmp = 1, fFreq = 1, fNorm = 0;
        for (int i = 0; i < nOctaves; i++) {
            fSum += this.noise1(fX * fFreq) * fAmp;
            fNorm += fAmp;
            fAmp *= fPersistence;
            fFreq *= 2.0;
        }
        return fNorm > 0 ? fSum / fNorm : 0.0;
    }

    /** Somma di ottave 2D, normalizzata in [-1, 1]. */
    public double fbm2(double fX, double fY, int nOctaves, double fPersistence) {
        double fSum = 0, fAmp = 1, fFreq = 1, fNorm = 0;
        for (int i = 0; i < nOctaves; i++) {
            fSum += this.noise2(fX * fFreq, fY * fFreq) * fAmp;
            fNorm += fAmp;
            fAmp *= fPersistence;
            fFreq *= 2.0;
        }
        return fNorm > 0 ? fSum / fNorm : 0.0;
    }

    // ---------------------------------------------------------------

    private static double grad1(int nHash) {
        return (nHash & 1) == 0 ? 1.0 : -1.0;
    }

    private static double dot2(int nHash, double fX, double fY) {
        int i = nHash & 7;
        return GRAD2_X[i] * fX + GRAD2_Y[i] * fY;
    }

    /** Curva di raccordo 6t^5 - 15t^4 + 10t^3. */
    private static double fade(double fT) {
        return fT * fT * fT * (fT * (fT * 6.0 - 15.0) + 10.0);
    }

    private static double lerp(double fT, double fA, double fB) {
        return fA + fT * (fB - fA);
    }

    private static double clamp(double fValue) {
        return Math.max(-1.0, Math.min(1.0, fValue));
    }
}
