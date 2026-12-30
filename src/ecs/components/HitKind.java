package ecs.components;

import java.util.Locale;

/** Che cosa ha fatto volare via un personaggio: decide come si rialza. */
public enum HitKind {
    /** Colpo da vicino, con un'arma in mano. */
    MISCHIA,
    /** Colpo che arriva subito, come una fucilata. */
    DIRETTO,
    /** Bombe, granate, incursioni. */
    ESPLOSIONE;

    /** Nome nei file di configurazione. */
    public String key() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
