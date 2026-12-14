package math;

public class Vector2i {

    // Le coordinate:
    private int x;
    private int y;


    /** Costruttore della classe. */
    public Vector2i(int x, int y) {
        this.set(x, y);
    }

    /** Costruttore da un altro vettore. */
    public Vector2i(Vector2i v)  {
        this.set(v.getX(), v.getY());
    }

    /** Costruisco un vettore troncato da uno Double. */
    public Vector2i(Vector2D v) {
        this.set((int)Math.floor(v.getX()), (int)Math.floor(v.getY()));
    }

    /** Costruttore vuoto per inizializzare il vettore a zero. */
    public Vector2i() {
        this.set(0, 0);
    }

    /** Metodo per settare la x. */
    public void setX(int x) {
        this.x = x;
    }

    /** Setto la Y. */
    public void setY(int y) {
        this.y = y;
    }

    /** Metodo per settare i valori. */
    public void set(int x, int y) {
        this.x = x;
        this.y = y;
    }

    /** Metodo di copia del vettore per restituirne una istanza copiata. */
    public Vector2i copy() {
        return new Vector2i(this.x, this.y);
    }

    /** Prelevo la dimensione x. */
    public int getX() {
        return this.x;
    }

    /** Prelevo la dimensione y. */
    public int getY() {
        return this.y;
    }

    /** Preleviamo la lunghezza del vettore. */
    public double length2() {
        return Vector2i.length2(this);
    }

    /** Preleviamo la lunghezza del vettore. */
    public double length() {
        return Vector2i.length(this);
    }

    /** Sommo un vettore. */
    public Vector2i add(Vector2i v) {
        return Vector2i.add(this, v);
    }

    /** Sotrraggo un vettore. */
    public Vector2i sub(Vector2i v) {
        return Vector2i.sub(this, v);
    }

    /** Somma del vettore. */
    public static Vector2i add(Vector2i v1, Vector2i v2) {
        return new Vector2i(v1.x + v2.x, v1.y + v2.y);
    }

    /** Subtract del vettore. */
    public static Vector2i sub(Vector2i v1, Vector2i v2) {
        return new Vector2i(v1.x - v2.x, v1.y - v2.y);
    }

    /** Scaling del vettore. */
    public static Vector2D scale(Vector2i v, double scalar) {
        return new Vector2D(v.x * scalar, v.y * scalar);
    }

    /** Calcolo la lunghezza al quadrato. */
    public static double length2(Vector2i v) {
        return (v.x * v.x + v.y * v.y);
    }

    /** Calcolo la lunghezza corretta. */
    public static double length(Vector2i v) {
        return Math.sqrt(Vector2i.length2(v));
    }
}


