package animation;

/** Grandezze del personaggio leggibili dalle animazioni, coi nomi usati nei file. */
public enum Quantity {
    /** px/s */
    velocita,
    /** px/s, positiva verso il basso */
    velocita_verticale,
    /** gradi/s con cui gira tutto il corpo */
    rotazione,
    /** gradi, positiva se il terreno scende nel verso in cui guarda */
    pendenza;

    double of(Moment m) {
        return switch (this) {
            case velocita -> m.speed();
            case velocita_verticale -> m.verticalSpeed();
            case rotazione -> m.spin();
            case pendenza -> m.slope();
        };
    }
}
