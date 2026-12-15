package effects;

import core.config.WaterSettings;
import effects.ParticleSprites.Art;
import terrain.TerrainMask;
import water.WaterSurface;

import java.util.Random;

/**********************************************************************************************
 * Particelle (design sez. 5.12): array paralleli a capacita' fissa, rimozione per scambio
 * con l'ultima. Non sono entity ECS: sono tante e senza logica di gioco.
 *  - DROP: goccia con gravita' e vento; ricadendo in acqua muore e da' un piccolo impulso.
 *  - BUBBLE: sale oscillando; in superficie scoppia (impulso verso l'alto + anello).
 *  - RING: anello di scoppio, vive RING_LIFE secondi.
 *  - gli altri tipi hanno uno sprite e seguono il proprio ParticleStyle.
 * Bollicine ambientali nascono dal fondale sommerso; con bubblesOnTop (liquidi opachi) le
 * bolle stanno davanti al terreno: lo ignorano e nascono dal fondo della mappa.
 */
public final class ParticleSystem {

    public enum Kind {
        DROP(null), BUBBLE(null), RING(null),
        //                           sprite    liv dritta cresc. opac. entra pot.  attr. sale vento grav. urta   luce
        /** Fumo denso delle esplosioni. */
        SMOKE(new ParticleStyle(Art.SMOKE,     0, false, 0.9, 0.75, 0.15, 1.0, 2.0, 40.0, 60.0, 0.0, false, 0.0, 0.0)),
        /** Velo chiaro e sfilacciato: sale piu' in fretta e si allarga di piu'. */
        HAZE(new ParticleStyle(Art.HAZE,       0, false, 1.5, 0.55, 0.25, 1.0, 1.5, 60.0, 90.0, 0.0, false, 0.0, 0.0)),
        /** Filo di fumo delle braci. */
        WISP(new ParticleStyle(Art.WISP,       0, true,  1.2, 1.00, 0.20, 2.0, 2.0, 40.0, 60.0, 0.0, false, 0.0, 0.0)),
        DUST(new ParticleStyle(Art.DUST,       0, false, 0.9, 0.75, 0.15, 1.0, 2.0, 40.0, 60.0, 0.0, false, 0.0, 0.0)),
        /** Palla di fuoco delle esplosioni: molte sovrapposte si sommano in giallo pieno. */
        FIRE(new ParticleStyle(Art.FIREBALL,   1, false, 0.9, 1.00, 0.00, 2.0, 4.0, 50.0, 0.0,  0.0, false, 3.0, 0.35)),
        /** Fiammella di braci e lava: ferma alla base. */
        FLAME(new ParticleStyle(Art.FLAME,     1, true,  0.3, 1.00, 0.15, 2.0, 4.0, 0.0,  0.0,  0.0, false, 3.0, 0.35)),
        /** La luce e' larga rispetto alla scintilla, altrimenti nel buio non si vedrebbe. */
        SPARK(new ParticleStyle(Art.SPARK,     2, false, 0.9, 1.00, 0.00, 1.0, 0.0, 0.0,  0.0,  0.6, true,  9.0, 0.90)),
        GLOW(new ParticleStyle(Art.FLASH,      3, false, 0.9, 0.35, 0.00, 1.0, 0.0, 0.0,  0.0,  0.0, false, 1.6, 1.00)),
        FLASH(new ParticleStyle(Art.FLASH,     4, false, 0.9, 1.00, 0.00, 1.0, 0.0, 0.0,  0.0,  0.0, false, 2.5, 1.00));

        private final ParticleStyle mStyle;

        Kind(ParticleStyle mStyle) {
            this.mStyle = mStyle;
        }

        /** Aspetto e movimento; null per i tipi disegnati come forme (gocce, bolle, anelli). */
        public ParticleStyle style() {
            return this.mStyle;
        }
    }

    /** Varianti di sprite per gli effetti. */
    public static final int VARIANTS = 9;

    public static final double RING_LIFE = 0.45;
    private static final double MIN_AMBIENT_DEPTH = 20.0;
    private static final double MAX_SPIN = 1.5;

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
        this.mVy[i] = k == Kind.BUBBLE ? -bubbleRise(fR) : fVy;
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
        if (k.style().upright()) {
            this.mPhase[i] = 0.0;
            this.mSpin[i] = 0.0;
        }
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
                default -> this.stepEffect(i, fDt, mWater, mTerrain, fGravity, fWind);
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
        ParticleStyle s = this.mKind[i].style();
        if (s.drag() > 0) {
            double fKeep = Math.exp(-s.drag() * fDt);
            this.mVx[i] *= fKeep;
            this.mVy[i] *= fKeep;
        }
        this.mVx[i] += fWind * s.wind() * fDt;
        this.mVy[i] += s.gravity() * fGravity * fDt;
        this.mX[i] += this.mVx[i] * fDt;
        this.mY[i] += (this.mVy[i] - s.rise()) * fDt;
        return !s.collides() || !mTerrain.isSolid((int) Math.floor(this.mX[i]), (int) Math.floor(this.mY[i]))
                && !mWater.isUnderwater(this.mX[i], this.mY[i]);
    }

    private boolean stepBubble(int i, double fDt, WaterSurface mWater, TerrainMask mTerrain) {
        // In un liquido denso rallenta tutto il moto, oscillazione compresa.
        double fStep = mWater.settings().bubbleSpeed() * fDt;
        this.mPhase[i] += 6.0 * fStep;
        this.mX[i] += Math.sin(this.mPhase[i]) * 18.0 * fStep;
        this.mY[i] += this.mVy[i] * fStep;
        // Prima il terreno: una bolla dentro la roccia sparisce senza effetti.
        if (!mWater.settings().bubblesOnTop()
                && mTerrain.isSolid((int) Math.floor(this.mX[i]), (int) Math.floor(this.mY[i]))) return false;
        double fSurface = mWater.surfaceY(this.mX[i]);
        if (this.mY[i] - this.mR[i] < fSurface) {
            mWater.impulse(this.mX[i], -10.0 * this.mR[i], 6.0);
            this.emitRingLater(this.mX[i], fSurface, this.mR[i]);
            if (mWater.settings().bubbleFlames()) this.emitPopFlame(this.mX[i], fSurface, this.mR[i]);
            return false;
        }
        return true;
    }

    /** L'anello prende il posto in coda: viene aggiornato da questo stesso step (vita +dt). */
    private void emitRingLater(double fX, double fY, double fR) {
        this.emit(Kind.RING, fX, fY, 0, 0, fR);
    }

    /** Fiammella dello scoppio: due lingue di durata diversa, cosi' guizza. */
    private void emitPopFlame(double fX, double fY, double fR) {
        this.emitEffect(Kind.FLAME, fX, fY + 1.0, 0, 0, 3.0 * fR, 0.7 + 0.4 * this.mRandom.nextDouble());
        this.emitEffect(Kind.FLAME, fX + (this.mRandom.nextDouble() - 0.5) * fR, fY + 1.0, 0, 0, 2.0 * fR, 0.3 + 0.2 * this.mRandom.nextDouble());
    }

    /**
     * Riempie il liquido appena creato con le bolle che avrebbe dopo un po' di gioco: ognuna e' nata in un
     * istante a caso del passato e si trova gia' alla quota raggiunta da allora.
     */
    public void fillAmbientBubbles(WaterSurface mWater, TerrainMask mTerrain) {
        WaterSettings s = mWater.settings();
        // Tempo di salita piu' lungo possibile: bolla piu' piccola su tutta l'altezza della mappa.
        double fLongest = mTerrain.height() / (bubbleRise(s.bubbleMinRadius()) * s.bubbleSpeed());
        long nBorn = Math.round(s.ambientBubblesPerSecond() * fLongest);
        for (long i = 0; i < nBorn && this.nCount < this.nCapacity; i++) {
            this.spawnAmbientBubble(mWater, mTerrain, this.mRandom.nextDouble() * fLongest);
        }
    }

    private void spawnAmbientBubbles(double fDt, WaterSurface mWater, TerrainMask mTerrain) {
        double fRate = mWater.settings().ambientBubblesPerSecond() * fDt;
        while (fRate > 0) {
            if (this.mRandom.nextDouble() < Math.min(1.0, fRate)) this.spawnAmbientBubble(mWater, mTerrain, 0.0);
            fRate -= 1.0;
        }
    }

    /** Bolla nata dal fondale in una colonna a caso fAge secondi fa; nessuna se l'acqua e' bassa o se e' gia' scoppiata. */
    private void spawnAmbientBubble(WaterSurface mWater, TerrainMask mTerrain, double fAge) {
        WaterSettings s = mWater.settings();
        int x = this.mRandom.nextInt(mTerrain.width());
        int nSurface = (int) Math.ceil(mWater.surfaceY(x));
        int nBed = s.bubblesOnTop() ? mTerrain.height() : bedBelow(mTerrain, x, Math.max(0, nSurface));
        if (nBed - nSurface < MIN_AMBIENT_DEPTH) return;
        double fMin = s.bubbleMinRadius();
        double fR = fMin + this.mRandom.nextDouble() * (s.bubbleMaxRadius() - fMin);
        double y = nBed - fR - 1.0 - bubbleRise(fR) * s.bubbleSpeed() * fAge;
        if (fAge > 0 && y - fR < nSurface) return;
        this.emit(Kind.BUBBLE, x, y, 0, 0, fR);
    }

    /** Velocita' di salita (px/s) prima del moltiplicatore del liquido: le bolle grandi sono piu' veloci. */
    private static double bubbleRise(double fR) {
        return 35.0 + 16.0 * fR;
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
