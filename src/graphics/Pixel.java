package graphics;

public class Pixel {

    // Valori di DEFAULT:
    public static final Pixel BLACK     = new Pixel(0xff000000);
    public static final Pixel WHITE     = new Pixel(0xffffffff);

    public static final Pixel RED       = new Pixel(0xffff0000);
    public static final Pixel GREEN     = new Pixel(0xff00ff00);
    public static final Pixel BLUE      = new Pixel(0xff0000ff);
    public static final Pixel YELLOW    = new Pixel(0xffffff00);
    public static final Pixel CYAN      = new Pixel(0xff00ffff);
    public static final Pixel PURPLE    = new Pixel(0xffff00ff);
    public static final Pixel GRAY      = new Pixel(0xff808080);

    // Valore del pixel:
    protected int nValue;

    /** Costruisco un pixel con il valore passato. */
    public Pixel(int nValue) {
        this.nValue = nValue;
    }

    /** Restituisco il valore del pixel. */
    public int getValue() {
        return this.nValue;
    }
}
