package effects.climate;

import effects.climate.ClimateDef.Element;

import java.util.Random;

/**********************************************************************************************
 * Cio' che vola nell'aria attorno alla camera: un numero fisso di elementi in coordinate dello schermo virtuale, che uscendo
 * da un lato rientrano dall'altro. Un elemento su quattro sta davanti al terreno, gli altri dietro, piu' lenti e con meno
 * parallasse. Il vento ne cambia velocita' e quantita', le folate di piu'. Solo aspetto: non tocca fisica ne' particelle.
 */
public final class AmbientField {

    /** Fascia fuori dallo schermo in cui gli elementi escono e rientrano senza che si veda (px). */
    private static final double MARGIN = 40.0;
    private static final int FRONT_EVERY = 4;
    private static final double FRONT_SIZE = 1.6, FRONT_SPEED = 1.4, FRONT_PARALLAX = 1.2;
    private static final double BACK_PARALLAX_MIN = 0.3, BACK_PARALLAX_MAX = 0.7;
    /** Col vento al massimo si vede questa parte degli elementi in piu'; il resto arriva con le folate. */
    private static final double STEADY = 0.5;
    /** Tempo con cui l'aria segue un cambio di vento (s). */
    private static final double WIND_LAG = 1.0;
    /** Densita' entro cui un elemento compare o svanisce. */
    private static final double FADE = 0.1;
    /** Ondeggiamento (radianti/s). */
    private static final double SWAY_RATE = 1.7;
    /** Passo della sequenza dei ranghi (sezione aurea). */
    private static final double GOLDEN = 0.6180339887498949;

    private final double fViewW, fViewH;
    private final int nCount;
    private final Element[] mElement;
    private final double[] mX, mY, mSize, mSpeed, mParallax, mRank, mPhase, mAngle, mLength, mAlpha;
    private final Gust mGust;
    private final double fGustSpeed;
    private double fWind = 0.0;
    private double fCamX, fCamY;
    private boolean bStarted = false;


    /** @param fIntensity moltiplica il numero di elementi (1 = come nel file) */
    public AmbientField(ClimateDef d, double fViewW, double fViewH, double fIntensity, long nSeed) {
        this.fViewW = fViewW;
        this.fViewH = fViewH;
        int n = 0;
        for (Element e : d.elements()) n += quantity(e, fIntensity);
        this.nCount = n;
        this.mElement = new Element[n];
        this.mX = new double[n];
        this.mY = new double[n];
        this.mSize = new double[n];
        this.mSpeed = new double[n];
        this.mParallax = new double[n];
        this.mRank = new double[n];
        this.mPhase = new double[n];
        this.mAngle = new double[n];
        this.mLength = new double[n];
        this.mAlpha = new double[n];
        Random r = new Random(nSeed);
        this.mGust = new Gust(d.gusts(), fViewW, r);
        this.fGustSpeed = d.gusts().speed();
        int i = 0;
        for (Element e : d.elements()) {
            for (int k = quantity(e, fIntensity); k > 0; k--, i++) {
                this.mElement[i] = e;
                this.mX[i] = r.nextDouble() * (fViewW + 2 * MARGIN) - MARGIN;
                this.mY[i] = r.nextDouble() * (fViewH + 2 * MARGIN) - MARGIN;
                boolean bFront = this.front(i);
                this.mSize[i] = (e.sizeMin() + r.nextDouble() * (e.sizeMax() - e.sizeMin())) * (bFront ? FRONT_SIZE : 1);
                this.mSpeed[i] = (0.8 + 0.4 * r.nextDouble()) * (bFront ? FRONT_SPEED : 1);
                this.mParallax[i] = bFront ? FRONT_PARALLAX : BACK_PARALLAX_MIN + r.nextDouble() * (BACK_PARALLAX_MAX - BACK_PARALLAX_MIN);
                // Ranghi sparsi in modo uniforme: a ogni densita' se ne vede la parte giusta.
                this.mRank[i] = (i * GOLDEN) % 1.0;
                this.mPhase[i] = r.nextDouble() * 2 * Math.PI;
                this.mAngle[i] = this.mPhase[i];
                this.mLength[i] = 1.0;
            }
        }
    }

    private static int quantity(Element e, double fIntensity) {
        return (int) Math.round(e.strong() * fIntensity);
    }

    /**
     * Avanza di uno step.
     * @param fWind vento da -1 a 1
     * @param fCamX centro della camera nel mondo, con fCamY
     * @param fZoom zoom della camera: conta solo per lo scorrimento, le misure sono quelle dello schermo
     */
    public void step(double fDt, double fWind, double fCamX, double fCamY, double fZoom) {
        this.fWind += (fWind - this.fWind) * (1 - Math.exp(-fDt / WIND_LAG));
        double fMoveX = this.bStarted ? (this.fCamX - fCamX) * fZoom : 0, fMoveY = this.bStarted ? (this.fCamY - fCamY) * fZoom : 0;
        this.fCamX = fCamX;
        this.fCamY = fCamY;
        this.bStarted = true;
        double w = Math.min(1, Math.abs(this.fWind));
        this.mGust.step(fDt, fWind);
        for (int i = 0; i < this.nCount; i++) {
            Element e = this.mElement[i];
            // Una folata con poco vento resta piccola.
            double fGust = this.mGust.strengthAt(this.mX[i]) * w;
            double vx = this.fWind * e.wind() * this.mSpeed[i] * (1 + (this.fGustSpeed - 1) * fGust), vy = e.fall() * this.mSpeed[i];
            this.mPhase[i] = (this.mPhase[i] + SWAY_RATE * fDt) % (2 * Math.PI);
            // Ondeggia di traverso al moto: di lato quando cade, su e giu' quando il vento lo porta via.
            double fSway = e.sway() * SWAY_RATE * Math.cos(this.mPhase[i]);
            this.mX[i] = wrap(this.mX[i] + (vx + fSway * (1 - w)) * fDt + fMoveX * this.mParallax[i], this.fViewW);
            this.mY[i] = wrap(this.mY[i] + (vy + fSway * w) * fDt + fMoveY * this.mParallax[i], this.fViewH);
            if (e.stretch() > 0) {
                this.mAngle[i] = Math.atan2(vy, vx);
                this.mLength[i] = 1 + 2 * e.stretch() * Math.min(1, Math.hypot(vx, vy) / Math.max(1, e.wind()));
            } else {
                // Verso a gruppi di quattro: lo strato vicino e' fatto dei soli multipli di quattro.
                this.mAngle[i] = (this.mAngle[i] + e.spin() * 2 * Math.PI * fDt * (i / 4 % 2 == 0 ? 1 : -1)) % (2 * Math.PI);
            }
            double fCalm = e.strong() == 0 ? 0 : (double) e.calm() / e.strong();
            double fDensity = fCalm + (1 - fCalm) * (STEADY * w + (1 - STEADY) * fGust);
            this.mAlpha[i] = e.opacity() * Math.max(0, Math.min(1, (fDensity * (1 + FADE) - this.mRank[i]) / FADE));
        }
    }

    /** Riporta nella vista, margine compreso, anche dopo un salto della camera. */
    private static double wrap(double v, double fView) {
        double fSpan = fView + 2 * MARGIN, u = (v + MARGIN) % fSpan;
        return (u < 0 ? u + fSpan : u) - MARGIN;
    }

    public int count() {
        return this.nCount;
    }

    public boolean gusting() {
        return this.mGust.active();
    }

    /** Quanti elementi non sono del tutto trasparenti. */
    public int visible() {
        int n = 0;
        for (double a : this.mAlpha) if (a > 0) n++;
        return n;
    }

    public Element element(int i) {
        return this.mElement[i];
    }

    /** Davanti al terreno e ai personaggi. */
    public boolean front(int i) {
        return i % FRONT_EVERY == 0;
    }

    public double x(int i) {
        return this.mX[i];
    }

    public double y(int i) {
        return this.mY[i];
    }

    /** Diametro (px virtuali). */
    public double size(int i) {
        return this.mSize[i];
    }

    /** Direzione del moto, o rotazione per chi non si allunga (radianti). */
    public double angle(int i) {
        return this.mAngle[i];
    }

    /** Lunghezza nel verso di angle, in diametri. */
    public double length(int i) {
        return this.mLength[i];
    }

    public double alpha(int i) {
        return this.mAlpha[i];
    }
}
