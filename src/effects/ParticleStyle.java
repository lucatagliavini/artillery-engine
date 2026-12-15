package effects;

/**********************************************************************************************
 * Aspetto e movimento di un tipo di particella con sprite (design sez. 5.12). Per aggiungere un tipo
 * basta una riga in ParticleSystem.Kind, piu' un foglio in ParticleSprites.Art se serve un'immagine nuova.
 * @param art sprite da usare
 * @param layer ordine di disegno: 0 fumo, 1 fuoco, 2 scintille, 3 aloni, 4 lampi
 * @param upright true = dritta e appoggiata alla base (fiammelle, fili di fumo); false = centrata e ruotata
 * @param growth crescita del raggio a fine vita (0.9 = +90%)
 * @param peak opacita' massima (0-1)
 * @param fadeIn frazione di vita per comparire (0 = subito)
 * @param fadePower forma della dissolvenza 1 - f^potenza: 1 = lineare, oltre = resta piena piu' a lungo
 * @param drag attrito (1/s)
 * @param rise salita costante (px/s)
 * @param wind accelerazione col vento al massimo (px/s^2)
 * @param gravity frazione della gravita' delle gocce
 * @param collides true = muore contro terreno e liquido
 * @param lightReach raggio della luce rispetto a quello della particella (0 = non fa luce)
 * @param lightIntensity intensita' della luce alla nascita (0-1)
 */
public record ParticleStyle(ParticleSprites.Art art, int layer, boolean upright, double growth,
                            double peak, double fadeIn, double fadePower,
                            double drag, double rise, double wind, double gravity, boolean collides,
                            double lightReach, double lightIntensity) {

    /** Numero di livelli di disegno. */
    public static final int LAYERS = 5;


    /** Opacita' secondo la vita trascorsa f (0-1). */
    public double opacity(double f) {
        double fIn = this.fadeIn > 0 ? Math.min(1.0, f / this.fadeIn) : 1.0;
        return this.peak * fIn * this.fade(f);
    }

    /** Intensita' della luce secondo la vita trascorsa f (0-1). */
    public double light(double f) {
        return this.lightIntensity * this.fade(f);
    }

    private double fade(double f) {
        return 1.0 - Math.pow(f, this.fadePower);
    }
}
