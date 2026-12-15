package terrain;

import core.config.TerrainMaterial;
import core.log.Log;
import core.log.LogCategory;
import graphics.Texture;

/**********************************************************************************************
 * Ritaglia dall'atlas la tile di un materiale e la rende ripetibile senza giunture:
 * una fascia presa dal lato opposto viene sfumata sull'inizio della tile, che quindi
 * risulta piu' piccola della cella di origine. L'atlas non viene modificato.
 */
public final class TerrainTile {

    /** Pixel scartati su ogni lato della cella (evita i colori delle celle vicine). */
    private static final int INSET = 2;
    /** Larghezza massima della fascia sfumata; mai oltre un quarto della cella. */
    private static final int MAX_BLEND = 64;


    private TerrainTile() {
    }

    /** Tile ripetibile del materiale; null se il materiale non usa l'atlas o l'atlas non e' utilizzabile. */
    public static Texture fromAtlas(Texture mAtlas, TerrainMaterial mMaterial) {
        if (!mMaterial.hasTile()) return null;
        if (mAtlas == null) {
            Log.error(LogCategory.TERRAIN, "Atlas del terreno assente: uso i colori di configurazione");
            return null;
        }
        int nCellW = mAtlas.getWidth() / TerrainMaterial.ATLAS_GRID;
        int nCellH = mAtlas.getHeight() / TerrainMaterial.ATLAS_GRID;
        int nSrcW = nCellW - 2 * INSET;
        int nSrcH = nCellH - 2 * INSET;
        if (nSrcW < 8 || nSrcH < 8) {
            Log.error(LogCategory.TERRAIN, "Atlas del terreno troppo piccolo (" + mAtlas.getWidth() + "x"
                    + mAtlas.getHeight() + "): uso i colori di configurazione");
            return null;
        }
        Texture mCell = new Texture(nSrcW, nSrcH);
        for (int y = 0; y < nSrcH; y++) {
            for (int x = 0; x < nSrcW; x++) {
                mCell.setPixel(x, y, mAtlas.getPixel(
                        mMaterial.column() * nCellW + INSET + x, mMaterial.row() * nCellH + INSET + y));
            }
        }
        return blendVertical(blendHorizontal(mCell));
    }

    /**
     * Colore rappresentativo della tile a un dato tono: media dei pixel nella fascia del 20% di
     * luminosita' attorno al percentile fTone (0 = i piu' scuri, 0.5 = mediana, 1 = i piu' chiari).
     */
    public static int toneColor(Texture mTile, double fTone) {
        int[] mPixels = mTile.getPixels();
        int[] mHistogram = new int[256];
        for (int c : mPixels) mHistogram[luminance(c)]++;
        int nBand = Math.max(1, mPixels.length / 5);
        int nFrom = (int) Math.round(Math.max(0.0, Math.min(1.0, fTone)) * mPixels.length - nBand / 2.0);
        nFrom = Math.max(0, Math.min(mPixels.length - nBand, nFrom));
        int nLow = percentile(mHistogram, nFrom), nHigh = percentile(mHistogram, nFrom + nBand - 1);
        long nR = 0, nG = 0, nB = 0, nCount = 0;
        for (int c : mPixels) {
            int l = luminance(c);
            if (l < nLow || l > nHigh) continue;
            nR += (c >> 16) & 0xFF;
            nG += (c >> 8) & 0xFF;
            nB += c & 0xFF;
            nCount++;
        }
        return 0xFF000000 | ((int) (nR / nCount) << 16) | ((int) (nG / nCount) << 8) | (int) (nB / nCount);
    }

    // ---------------------------------------------------------------

    /** Luminosita' del pixel di posizione nIndex nell'ordinamento per luminosita'. */
    private static int percentile(int[] mHistogram, int nIndex) {
        int nSeen = 0;
        for (int l = 0; l < mHistogram.length; l++) {
            nSeen += mHistogram[l];
            if (nSeen > nIndex) return l;
        }
        return mHistogram.length - 1;
    }

    private static int luminance(int c) {
        return (299 * ((c >> 16) & 0xFF) + 587 * ((c >> 8) & 0xFF) + 114 * (c & 0xFF)) / 1000;
    }

    private static Texture blendHorizontal(Texture mSrc) {
        int nBlend = Math.min(MAX_BLEND, mSrc.getWidth() / 4);
        int nWidth = mSrc.getWidth() - nBlend;
        Texture mOut = new Texture(nWidth, mSrc.getHeight());
        for (int y = 0; y < mSrc.getHeight(); y++) {
            for (int x = 0; x < nWidth; x++) {
                int c = mSrc.getPixel(x, y);
                mOut.setPixel(x, y, x < nBlend ? mix(mSrc.getPixel(nWidth + x, y), c, smooth(x, nBlend)) : c);
            }
        }
        return mOut;
    }

    private static Texture blendVertical(Texture mSrc) {
        int nBlend = Math.min(MAX_BLEND, mSrc.getHeight() / 4);
        int nHeight = mSrc.getHeight() - nBlend;
        Texture mOut = new Texture(mSrc.getWidth(), nHeight);
        for (int y = 0; y < nHeight; y++) {
            for (int x = 0; x < mSrc.getWidth(); x++) {
                int c = mSrc.getPixel(x, y);
                mOut.setPixel(x, y, y < nBlend ? mix(mSrc.getPixel(x, nHeight + y), c, smooth(y, nBlend)) : c);
            }
        }
        return mOut;
    }

    /** Peso 0..1 con derivata nulla agli estremi. */
    private static double smooth(int i, int n) {
        double t = (double) i / n;
        return t * t * (3.0 - 2.0 * t);
    }

    private static int mix(int a, int b, double t) {
        int r = mixChannel(a >> 16, b >> 16, t);
        int g = mixChannel(a >> 8, b >> 8, t);
        return 0xFF000000 | (r << 16) | (g << 8) | mixChannel(a, b, t);
    }

    private static int mixChannel(int a, int b, double t) {
        int nFrom = a & 0xFF;
        return (int) Math.round(nFrom + ((b & 0xFF) - nFrom) * t);
    }
}
