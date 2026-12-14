package math;

public class Vector2D {

    // Rappresentazione interna:
    protected double x;
    protected double y;

    /** Costruttore della classe. */
    public Vector2D(double x, double y) {
        this.set(x, y);
    }

    /** Metodo per inizializzare da un altro vettore. */
    public Vector2D(Vector2D v) {
        this.set(v.getX(), v.getY());
    }

    /** Costruttore vuoto, quindi tutto inizializzato a zero. */
    public Vector2D() {
        this.set(0.0, 0.0);
    }

    /** Copia del vettore. */
    public Vector2D copy() {
        return new Vector2D(this.x, this.y);
    }

    /** Metodo per settare la x. */
    public void setX(double x) {
        this.x = x;
    }

    /** Metodo per settare la y. */
    public void setY(double y) {
        this.y = y;
    }

    /** Metodo per eseguire il setting. */
    public void set(double x, double y) {
        this.setX(x);
        this.setY(y);
    }

    /** Metodo di ottimizzazione per settare da coordinate polari. */
    public void setFromPolar(double fLength, double fAngle) {
        this.set(
            fLength * MathUtils.cos( fAngle ),
            fLength * MathUtils.sin( fAngle )
        );
    }

    /** Metodo per eseguire il setting da un altro vettore. */
    public void set(Vector2D v) {
        this.set(v.getX(), v.getY());
    }

    /** Metodo per aggiungere un valore x e y a un vettore. */
    public Vector2D add(double x, double y) {
        return new Vector2D(this.x + x, this.y + y);
    }

    /** Metodo integrato per add. */
    public Vector2D add(Vector2D v) {
        return new Vector2D(this.x + v.x, this.y + v.y);
    }

    /** Metodo per aggiungere un valore x e y a un vettore. */
    public Vector2D sub(double x, double y) {
        return new Vector2D(this.x - x, this.y - y);
    }

    /** Metodo integrato per subtract. */
    public Vector2D sub(Vector2D v) {
        return new  Vector2D(this.x - v.x, this.y - v.y);
    }

    /** Metodo integrato per dit product. */
    public double dot(Vector2D v) {
        return this.x * v.x + this.y * v.y;
    }

    /** Lunghezza squared. */
    public double length2() {
        return (this.x * this.x + this.y * this.y);
    }

    /** Lunghezza del vettore. */
    public double length() {
        return Math.sqrt(this.length2());
    }

    /** Metodo per scalare il vettore. */
    public Vector2D scale(double scale) {
        return Vector2D.scale(this, scale);
    }

    /** Restituisco il vettore normalizzato. */
    public Vector2D normalize() {
        return Vector2D.normalize(this);
    }

    /** Restituisco l'heading del vettore. */
    public double heading() {
        return Vector2D.heading(this);
    }

    /** Metodo per eseguire il cross product. */
    public double cross(Vector2D v) {
        return Vector2D.cross(this, v);
    }

    /** Metodo per restituire la prima normale utile in CW (ClockWise): */
    public Vector2D perp() {
        return new Vector2D(this.y, -this.x);
    }

    /** Metodo per restituire la prima normale utile in CW (ClockWise): */
    public Vector2D perp2() {
        return new Vector2D(-this.y, this.x);
    }

    /** Aggiungiamo ad un vettore due valori double. */
    public static Vector2D add(Vector2D v, double x, double y) {
        return new Vector2D(v.x + x, v.y + y);
    }

    /** Aggiungiamo un vettore all'altro. */
    public static Vector2D add(Vector2D v1, Vector2D v2) {
        return new Vector2D(v1.x + v2.x, v1.y + v2.y);
    }

    /** Aggiungiamo ad un vettore due valori double. */
    public static Vector2D sub(Vector2D v, double x, double y) {
        return new Vector2D(v.x - x, v.y - y);
    }

    /** Sottraiamo il secondo vettore dal primo. */
    public static Vector2D sub(Vector2D v1, Vector2D v2) {
        return new Vector2D(v1.x - v2.x, v1.y - v2.y);
    }

    /** Restituisce il dot product. */
    public static double dot(Vector2D v1, Vector2D v2) {
        return v1.x * v2.x + v1.y * v2.y;
    }

    /** Restituisce cross product. */
    public static double cross(Vector2D v1, Vector2D v2) {
        return (v1.x * v2.y - v1.y * v2.x);
    }

    /** Metodo per scalare un vettore. */
    public static Vector2D scale(Vector2D v, double scalar) {
        return new Vector2D(v.x * scalar, v.y * scalar );
    }

    /** Metodo per normalizzare un vettore. */
    public static Vector2D normalize(Vector2D v) {
        double length2 = v.length2();
        if (length2 <= MathUtils.ZERO) {
            // Vettore ZERO esplicito:
            return new Vector2D(0.0, 0.0);
        }
        double recLength = 1.0 / Math.sqrt( length2 );
        return Vector2D.scale(v, recLength);
    }

    /** Lunghezza del vettore. */
    public static double length(Vector2D v) {
        return Math.sqrt(v.x * v.x + v.y * v.y);
    }

    /** Metodo per verificare che angolo fa. */
    public static double heading(Vector2D v) {
        return Math.atan2(v.y, v.x);
    }

    /** Metodo per prelevare la x. */
    public double getX() {
        return this.x;
    }

    /** Metodo per prelevare la y. */
    public double getY() {
        return this.y;
    }

    /** Rotazione del vettore attorno a uno specifico centro. */
    public static Vector2D rotate(Vector2D v, Vector2D center, double angle) {
        return Vector2D.rotate(v, center.getX(), center.getY(), angle);
    }

    /** Rotazione del vettore attorno a un centro con angolo. */
    public static Vector2D rotate(Vector2D v, double cx, double cy, double angle) {
        double cos = MathUtils.cos( angle );
        double sin = MathUtils.sin( angle );
        return Vector2D.rotate(v, cx, cy, cos, sin);
    }

    /** Rotate vector around a pivot point. */
    public static Vector2D rotate(Vector2D v, Vector2D p, double cos, double sin) {
        return Vector2D.rotate(v, p.getX(), p.getY(), cos, sin);
    }

    /** Rotate vector around a center. */
    public static Vector2D rotate(Vector2D v, double cx, double cy, double cos, double sin) {
        double relX = v.getX() - cx;
        double relY = v.getY() - cy;
        // Traslo e ruoto:
        double newX = cx + (relX * cos - relY * sin);
        double newY = cy + (relX * sin + relY * cos);
        // Creo il nuovo vettore:
        return new Vector2D(newX, newY);
    }

    /** Rotazione attorno a un angolo. */
    public Vector2D rotate(double fAngle) {
        return Vector2D.rotate(this, 0.0, 0.0, fAngle);
    }

    /** Ruota il vettore di un angolo (in radianti) usando sin/cos pre-calcolati.
     * Questo è più efficiente quando sin e cos sono già disponibili.
     * @param cosAngle coseno dell'angolo di rotazione
     * @param sinAngle seno dell'angolo di rotazione
     * @return nuovo vettore ruotato
     */
    public Vector2D rotate(double cosAngle, double sinAngle) {
        return Vector2D.rotate(this, 0.0, 0.0, cosAngle, sinAngle);
    }

    /** Metodo statico per inizializzare un vettore in polar. */
    public static Vector2D fromPolar(double fLength, double fAngle) {
        double fValueX = fLength * MathUtils.cos(fAngle);
        double fValueY = fLength * MathUtils.sin(fAngle);
        return new Vector2D(fValueX, fValueY);
    }
}
