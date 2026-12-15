package effects;

import terrain.TerrainMask;
import water.WaterSurface;

import java.util.Random;

/**********************************************************************************************
 * Particelle (design sez. 5.12): array paralleli a capacita' fissa, rimozione per scambio
 * con l'ultima. Non sono entity ECS: sono tante e senza logica di gioco.
 *  - DROP: goccia con gravita' e vento; ricadendo in acqua muore e da' un piccolo impulso.
 *  - BUBBLE: sale oscillando; in superficie scoppia (impulso verso l'alto + anello).
 *  - RING: anello di scoppio, vive RING_LIFE secondi.
 * Bollicine ambientali nascono dal fondale sommerso; con bubblesOnTop (liquidi opachi) le
 * bolle stanno davanti al terreno: lo ignorano e nascono dal fondo della mappa.
 */
public final class ParticleSystem {

    public enum Kind { DROP, BUBBLE, RING, SMOKE, DUST, FIRE, SPARK, FLASH, GLOW }

    /** Varianti di sprite per gli effetti. */
    public static final int VARIANTS = 9;

    public static final double RING_LIFE = 0.45;
    private static final double MIN_AMBIENT_DEPTH = 20.0;
    private static final double MAX_SPIN = 1.5;
    /** Salita del fumo (px/s) e spinta del vento al massimo (px/s^2). */
    private static final double SMOKE_RISE = 40.0;
    private static final double SMOKE_WIND = 60.0;

    private final int nCapacity;
    private final Kind[] mKind;
    private final double[] mX, mY, mVx, mVy, mR, mPhase, mLife, mMaxLife, mSpin;
    private final byte[] mVariant;
    private final Random mRandom;
    private int nCount = 0;
    private int nDropped = 0;


    public ParticleSystem(int nCapacity, long nSeed) {
        this.nCapacity = Math.max(0, nCapacity);
        this.mKind = new Kind[this.nCapacity];
        this.mX = new double[this.nCapacity];
        this.mY = new double[this.nCapacity];
        this.mVx = new double[this.nCapacity];
        this.mVy = new double[this.nCapacity];
        this.mR = new double[this.nCapacity];
        this.mPhase = new double[this.nCapacity];
        this.mLife = new double[this.nCapacity];
        this.mMaxLife = new double[this.nCapacity];
        this.mSpin = new double[this.nCapacity];
        this.mVariant = new byte[this.nCapacity];
        this.mRandom = new Random(nSeed);
    }

    /** Generatore casuale condiviso (splash compresi): deterministico per seed. */
    public Random random() {
        return this.mRandom;
    }

    /** Aggiunge una particella; false (e conteggio degli scarti) se il sistema e' pieno. */
    public boolean emit(Kind k, double fX, double fY, double fVx, double fVy, double fR) {
        if (this.nCount >= this.nCapacity) {
            this.nDropped++;
            return false;
        }
        int i = this.nCount++;
        this.mKind[i] = k;
        this.mX[i] = fX;
        this.mY[i] = fY;
        this.mVx[i] = fVx;
        this.mVy[i] = k == Kind.BUBBLE ? -(35.0 + 16.0 * fR) : fVy;
        this.mR[i] = fR;
        this.mPhase[i] = this.mRandom.nextDouble() * Math.PI * 2.0;
        this.mLife[i] = 0.0;
        this.mMaxLife[i] = Double.POSITIVE_INFINITY;
        this.mSpin[i] = 0.0;
        this.mVariant[i] = 0;
        return true;
    }

    /** Aggiunge una particella con sprite (fumo, fuoco, luci) che vive fLife secondi. */
    public boolean emitEffect(Kind k, double fX, double fY, double fVx, double fVy, double fRadius, double fLife) {
        if (!(fLife > 0.0) || !this.emit(k, fX, fY, fVx, fVy, fRadius)) return false;
        int i = this.nCount - 1;
        this.mMaxLife[i] = fLife;
        this.mSpin[i] = (this.mRandom.nextDouble() * 2.0 - 1.0) * MAX_SPIN;
        this.mVariant[i] = (byte) this.mRandom.nextInt(VARIANTS);
        return true;
    }

    public void step(double fDt, WaterSurface mWater, TerrainMask mTerrain, double fGravity) {
        double fWind = mWater.wind();
        int i = 0;
        while (i < this.nCount) {
            boolean bAlive = switch (this.mKind[i]) {
                case DROP -> this.stepDrop(i, fDt, mWater, mTerrain, fGravity, fWind);
                case BUBBLE -> this.stepBubble(i, fDt, mWater, mTerrain);
                case RING -> (this.mLife[i] += fDt) < RING_LIFE;
                case SMOKE, DUST, FIRE, SPARK, FLASH, GLOW -> this.stepEffect(i, fDt, mWater, mTerrain, fGravity, fWind);
            };
            if (bAlive) {
                i++;
            } else {
                this.remove(i);
            }
        }
        this.spawnAmbientBubbles(fDt, mWater, mTerrain);
    }

    private boolean stepDrop(int i, double fDt, WaterSurface mWater, TerrainMask mTerrain, double fGravity, double fWind) {
        this.mVy[i] += fGravity * fDt;
        this.mVx[i] += fWind * 60.0 * fDt;
        this.mX[i] += this.mVx[i] * fDt;
        this.mY[i] += this.mVy[i] * fDt;
        if (this.mX[i] < 0 || this.mX[i] >= mTerrain.width()) return false;
        if (this.mVy[i] > 0 && mWater.isUnderwater(this.mX[i], this.mY[i])) {
            mWater.impulse(this.mX[i], 18.0 * this.mR[i], 8.0);
            return false;
        }
        return !mTerrain.isSolid((int) Math.floor(this.mX[i]), (int) Math.floor(this.mY[i]));
    }

    private boolean stepEffect(int i, double fDt, WaterSurface mWater, TerrainMask mTerrain, double fGravity, double fWind) {
        this.mLife[i] += fDt;
        if (this.mLife[i] >= this.mMaxLife[i]) return false;
        this.mPhase[i] += this.mSpin[i] * fDt;
        switch (this.mKind[i]) {
            case FIRE -> this.slow(i, Math.exp(-4.0 * fDt));
            case SMOKE, DUST -> {
                this.slow(i, Math.exp(-2.0 * fDt));
                this.mVx[i] += fWind * SMOKE_WIND * fDt;
                this.mY[i] -= SMOKE_RISE * fDt;
            }
            case SPARK -> this.mVy[i] += 0.6 * fGravity * fDt;
            default -> {
                return true;
            }
        }
        this.mX[i] += this.mVx[i] * fDt;
        this.mY[i] += this.mVy[i] * fDt;
        return this.mKind[i] != Kind.SPARK || !mTerrain.isSolid((int) Math.floor(this.mX[i]), (int) Math.floor(this.mY[i]))
                && !mWater.isUnderwater(this.mX[i], this.mY[i]);
    }

    private void slow(int i, double fKeep) {
        this.mVx[i] *= fKeep;
        this.mVy[i] *= fKeep;
    }

    private boolean stepBubble(int i, double fDt, WaterSurface mWater, TerrainMask mTerrain) {
        this.mPhase[i] += 6.0 * fDt;
        this.mX[i] += Math.sin(this.mPhase[i]) * 18.0 * fDt;
        this.mY[i] += this.mVy[i] * mWater.settings().bubbleSpeed() * fDt;
        // Prima il terreno: una bolla dentro la roccia sparisce senza effetti.
        if (!mWater.settings().bubblesOnTop()
                && mTerrain.isSolid((int) Math.floor(this.mX[i]), (int) Math.floor(this.mY[i]))) return false;
        double fSurface = mWater.surfaceY(this.mX[i]);
        if (this.mY[i] - this.mR[i] < fSurface) {
            mWater.impulse(this.mX[i], -10.0 * this.mR[i], 6.0);
            this.emitRingLater(this.mX[i], fSurface, this.mR[i]);
            return false;
        }
        return true;
    }

    /** L'anello prende il posto in coda: viene aggiornato da questo stesso step (vita +dt). */
    private void emitRingLater(double fX, double fY, double fR) {
        this.emit(Kind.RING, fX, fY, 0, 0, fR);
    }

    private void spawnAmbientBubbles(double fDt, WaterSurface mWater, TerrainMask mTerrain) {
        double fRate = mWater.settings().ambientBubblesPerSecond() * fDt;
        while (fRate > 0) {
            if (this.mRandom.nextDouble() < Math.min(1.0, fRate)) {
                int x = this.mRandom.nextInt(mTerrain.width());
                int nSurface = (int) Math.ceil(mWater.surfaceY(x));
                int nBed = mWater.settings().bubblesOnTop()
                        ? mTerrain.height() : bedBelow(mTerrain, x, Math.max(0, nSurface));
                if (nBed - nSurface >= MIN_AMBIENT_DEPTH) {
                    double fMin = mWater.settings().bubbleMinRadius();
                    double fR = fMin + this.mRandom.nextDouble() * (mWater.settings().bubbleMaxRadius() - fMin);
                    this.emit(Kind.BUBBLE, x, nBed - fR - 1.0, 0, 0, fR);
                }
            }
            fRate -= 1.0;
        }
    }

    /** Prima cella solida da y in giu' nella colonna x; valore molto negativo se non c'e' fondale. */
    private static int bedBelow(TerrainMask mTerrain, int x, int y) {
        for (; y < mTerrain.height(); y++) {
            if (mTerrain.isSolid(x, y)) return y;
        }
        return Integer.MIN_VALUE / 2;
    }

    private void remove(int i) {
        int nLast = --this.nCount;
        this.mKind[i] = this.mKind[nLast];
        this.mX[i] = this.mX[nLast];
        this.mY[i] = this.mY[nLast];
        this.mVx[i] = this.mVx[nLast];
        this.mVy[i] = this.mVy[nLast];
        this.mR[i] = this.mR[nLast];
        this.mPhase[i] = this.mPhase[nLast];
        this.mLife[i] = this.mLife[nLast];
        this.mMaxLife[i] = this.mMaxLife[nLast];
        this.mSpin[i] = this.mSpin[nLast];
        this.mVariant[i] = this.mVariant[nLast];
    }

    public int count() {
        return this.nCount;
    }

    public int count(Kind k) {
        int n = 0;
        for (int i = 0; i < this.nCount; i++) if (this.mKind[i] == k) n++;
        return n;
    }

    public Kind kind(int i) {
        return this.mKind[i];
    }

    public double x(int i) {
        return this.mX[i];
    }

    public double y(int i) {
        return this.mY[i];
    }

    public double radius(int i) {
        return this.mR[i];
    }

    public double life(int i) {
        return this.mLife[i];
    }

    /** Vita trascorsa da 0 a 1; sempre 0 per le particelle senza durata. */
    public double lifeFraction(int i) {
        return this.mLife[i] / this.mMaxLife[i];
    }

    /** Rotazione dello sprite (radianti). */
    public double rotation(int i) {
        return this.mPhase[i];
    }

    /** Variante dello sprite, da 0 a VARIANTS - 1. */
    public int variant(int i) {
        return this.mVariant[i];
    }

    public int droppedCount() {
        return this.nDropped;
    }

    public int capacity() {
        return this.nCapacity;
    }

    public void clear() {
        this.nCount = 0;
    }
}
