package math;

import core.GameCanvas;
import core.GameContainer;
import core.GameWindow;
import graphics.Texture;

public class MathUtils {

    // Variabili inizializzate:
    protected static GameContainer mGameContainer;
    protected static GameWindow mGameWindow;
    protected static GameCanvas mGameCanvas;
    protected static Texture mCanvasTexture;

    // Variabili fisse:
    public static final double ZERO     = 1e-10d;
    public static final double EPSILON  = 1.0 / (1024 * 16);
    public static final double PI       = Math.PI;
    public static final double TWO_PI   = Math.PI * 2.0;
    public static final double HALF_PI  = Math.PI * 0.5;
    
    // Costanti per algoritmi geometrici BSP:
    public static final double BSP_EPSILON = 0.001;              // Tolleranza per classificazione punti/piano
    public static final double BSP_CONVEXITY_THRESHOLD = 0.01;   // Soglia per test di convessità settori

    // Lookup tables per SIN/COS:
    private static final int ANGLE_TABLE_SIZE       = (1024 * 16); //8192
    private static final double ANGLE_TO_INDEX      = ANGLE_TABLE_SIZE / TWO_PI;
    private static final double[] fSinTable         = new double[ANGLE_TABLE_SIZE];
    private static final double[] fCosTable         = new double[ANGLE_TABLE_SIZE];


    /** Metodo pubblico di inizializzazione. */
    public static void initMath(GameContainer mGameContainer) {
        MathUtils.mGameContainer = mGameContainer;
        MathUtils.mGameWindow = mGameContainer.getGameWindow();
        MathUtils.mGameCanvas = mGameWindow.getGameCanvas();
        MathUtils.mCanvasTexture = mGameCanvas.getTexture();
        // Metodo per buildare le tabelle.
        MathUtils.buildTrigTables();
    }


    /** Costruiamo le tabelle trigonometriche. */
    private static void buildTrigTables() {
        // Calcolo l'angolo in frazioni di elementi di tabella:
        for (int i = 0; i < ANGLE_TABLE_SIZE; i++) {
            double fAngle = (i * TWO_PI) / ANGLE_TABLE_SIZE;
            fSinTable[i] = Math.sin(fAngle);
            fCosTable[i] = Math.cos(fAngle);
        }
    }

    /** Metodo privato per convertire l'angolo in indice. */
    public static int angleToIndex(double fAngle) {
        // Normalizziamo l'angolo tra 0 e TWO_PI:
        fAngle = fAngle % TWO_PI;
        if (fAngle < 0) fAngle += TWO_PI;
        // Converto in indice:
        return ((int)(fAngle * ANGLE_TO_INDEX) & (ANGLE_TABLE_SIZE -1));
    }

    /** Usiamo le SIN_TABLE per calcolare il seno. */
    public static double sin(double fAngle) {
        // Recuperiamo l'indice:
        return fSinTable[angleToIndex(fAngle)];
    }

    /** Usiamo la COS_TABLE per calcolare il coseno. */
    public static double cos(double fAngle) {
        // Recuperiamo l'indice:
        return fCosTable[angleToIndex(fAngle)];
    }

    /** Funzione di clamping. */
    public static double clamp(double fValue, double fMin, double fMax) {
        return Math.max(fMin, Math.min(fValue, fMax));
    }

    /** Mappiamo un valore da un range di numeri a un'altro range di numeri.
     * Devo calcolare i due range: fRangeIn e fRangeOut
     * e vedere lo SLOPE: fRangeOut / fRangeIn.
     * */
    public static double map(double fValue, double fInMin, double fInMax, double fOutMin, double fOutMax) {
        return (fValue - fInMin) * (fOutMax - fOutMin) / (fInMax - fInMin) + fOutMin;
    }

    /** Clampiamo l'angolo tra questi due valori qua: */
    public static double clampAngle(double fAngle, double fAngleMin, double fAngleMax) {
        while (fAngle <  fAngleMin) fAngle += MathUtils.TWO_PI;
        while (fAngle >= fAngleMax) fAngle -= MathUtils.TWO_PI;
        return fAngle;
    }

    /** Clampiamo l'angolo nel range di default: */
    public static double clampAnglePI(double fAngle) {
        if (fAngle < -MathUtils.PI) fAngle += MathUtils.TWO_PI;
        if (fAngle >  MathUtils.PI) fAngle -= MathUtils.TWO_PI;
        return fAngle;
    }

    /** Risolviamo equazioni di secondo grado.
     * Risolve: a*t^2 + b*t + c = 0
     *
     * Scriviamo le radici in roots[] e restituisce il numero di radici trovate: (0, 1, o 2)
     * L'array roots deve avere almeno 2 elementi.
     */
    public static int solveQuadratic(double a, double b, double c, double[] roots) {
        if ( roots == null || roots.length < 2) {
            throw new IllegalStateException();
        }
        double discriminant = b * b - 4.0 * a * c;

        // No roots:
        if ( discriminant < 0.0 ) {
            return 0;
        }

        // Discriminante circa uguale a zero:
        if (discriminant <= ZERO) {
            roots[0] = -b / (2.0 * a);
            return 1;
        }

        // Discriminante positivo: 2 soluzioni:
        double fSqrtDisc = Math.sqrt( discriminant );
        double fRec2a = 1.0 / (2.0 * a);
        roots[0] = (-b - fSqrtDisc) * fRec2a;
        roots[1] = (-b + fSqrtDisc) * fRec2a;
        return 2;
    }

    // ============================================================
    // METODI PER GEOMETRIA VETTORIALE 2D
    // ============================================================



    /** 
     * Calcola se una parete è visibile dalla camera usando il cross product.
     * Per settori CCW (counter-clockwise), una parete (v1, v2) è visibile
     * dalla posizione camPos se il cross product > 0.
     * 
     * @param v1 Primo vertice della parete (world space)
     * @param v2 Secondo vertice della parete (world space)
     * @param camPos Posizione della camera (world space)
     * @return true se la parete è visibile (frontface), false se è backface
     */
    public static boolean isWallFacingCamera(Vector2D v1, Vector2D v2, Vector2D camPos) {
        // Vettore della parete:
        double edgeX = v2.getX() - v1.getX();
        double edgeY = v2.getY() - v1.getY();
        
        // Vettore verso la camera:
        double toCamX = camPos.getX() - v1.getX();
        double toCamY = camPos.getY() - v1.getY();
        
        // Cross product in 2D: edge × toCamera
        // Se > 0, la camera è sul lato sinistro dell'edge (visibile per CCW)
        double cross = edgeX * toCamY - edgeY * toCamX;
        
        return cross > 0.0;
    }
    
    /**
     * Calcola il prodotto vettoriale (cross product) tra due vettori 2D.
     * In 2D, il risultato è uno scalare che rappresenta la componente Z
     * del vettore risultante in 3D.
     * 
     * @param v1x Componente X del primo vettore
     * @param v1y Componente Y del primo vettore
     * @param v2x Componente X del secondo vettore
     * @param v2y Componente Y del secondo vettore
     * @return Prodotto vettoriale (scalare)
     */
    public static double crossProduct2D(double v1x, double v1y, double v2x, double v2y) {
        return v1x * v2y - v1y * v2x;
    }
    
    /**
     * Calcola il prodotto scalare (dot product) tra due vettori 2D.
     * 
     * @param v1x Componente X del primo vettore
     * @param v1y Componente Y del primo vettore
     * @param v2x Componente X del secondo vettore
     * @param v2y Componente Y del secondo vettore
     * @return Prodotto scalare
     */
    public static double dotProduct2D(double v1x, double v1y, double v2x, double v2y) {
        return v1x * v2x + v1y * v2y;
    }


    /** Metodo statico per convertire coordinate della scena in TEXTURE: */
    public static Vector2D sceneToTextureCoords(double fSceneX, double fSceneY) {
        // Bounds del Canvas:
        double fCanvasX = mGameCanvas.getLayoutX();
        double fCanvasY = mGameCanvas.getLayoutY();
        double fCanvasWidth = mGameCanvas.getWidth();
        double fCanvasHeight = mGameCanvas.getHeight();

        double fTextureWidth = mCanvasTexture.getWidth();
        double fTextureHeight = mCanvasTexture.getHeight();

        // Coordinate relative al CANVAS:
        double fRelX = fSceneX - fCanvasX;
        double fRelY = fSceneY - fCanvasY;

        // Normalizzazione:
        double fNormX = fRelX / fCanvasWidth;
        double fNormY = fRelY / fCanvasHeight;

        // Scalare dimensioni texture:
        double fTextureX = fNormX * fTextureWidth;
        double fTextureY = fNormY * fTextureHeight;

        // Scaliamo delle dimensioni della TEXTURE:
        fTextureX = MathUtils.clamp(fTextureX, 0.0, fTextureWidth-1.0);
        fTextureY = MathUtils.clamp(fTextureY, 0.0, fTextureHeight-1.0);
        return new Vector2D(fTextureX, fTextureY);
    }
}
