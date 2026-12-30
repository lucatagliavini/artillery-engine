package animation;

/** Come una figura si appoggia al terreno, coi nomi usati nei file. */
public enum Support {
    /** Entrambi i piedi piantati. */
    piedi,
    /** Cammino: il piede alzato resta alzato sopra il pendio. */
    passo,
    /** In aria: il terreno non conta. */
    nessuno,
    /** Ogni posa dice cosa tocca terra. */
    punti
}
