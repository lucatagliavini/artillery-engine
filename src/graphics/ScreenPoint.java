package graphics;

public class ScreenPoint {

    // Coordinate del punto sullo schermo:
    private int x;
    private int y;
    // Distanza del punto:
    private double nDistance;


    /** Costruttore classe helper per il punto sullo schermo. */
    public ScreenPoint(int x, int y, double nDistance) {
        this.x = x;
        this.y = y;
        this.nDistance = nDistance;
    }

    /** Preleviamo la X */
    public int getX() {
        return this.x;
    }

    /** Preleviamo la Y */
    public int getY() {
        return this.y;
    }

    /** Preleviamo la distance. */
    public double getDistance() {
        return this.nDistance;
    }
}
