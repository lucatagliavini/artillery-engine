package core.config;

/**********************************************************************************************
 * Impostazioni della fisica dei corpi (game.properties), vedi design sez. 5.5.
 * @param gravity gravita' (px/s^2)
 * @param rayCount raggi del ventaglio di collisione
 * @param maxSubsteps sotto-passi massimi per corpo e per step
 * @param sleepSpeed velocita' sotto cui un corpo a contatto e' considerato calmo (px/s)
 * @param sleepSteps step calmi consecutivi prima di addormentarsi
 * @param bounceMinSpeed velocita' d'urto minima per rimbalzare: sotto, il corpo si appoggia (px/s)
 * @param friction attrito sul terreno (coefficiente di Coulomb): trattiene i corpi sui pendii fino ad arctan(friction)
 * @param windAcceleration accelerazione col vento al massimo (px/s^2)
 * @param debugSpawnCount sfere create dal tasto di debug F6
 */
public record PhysicsSettings(
        double gravity,
        int rayCount,
        int maxSubsteps,
        double sleepSpeed,
        int sleepSteps,
        double bounceMinSpeed,
        double friction,
        double windAcceleration,
        int debugSpawnCount) {

    public static PhysicsSettings from(ConfigLoader c) {
        return new PhysicsSettings(
                c.getDouble("physics.gravity", 900.0, 0.0, 10000.0),
                c.getInt("physics.rayCount", 9, 3, 33),
                c.getInt("physics.maxSubsteps", 256, 1, 4096),
                c.getDouble("physics.sleepSpeed", 12.0, 0.0, 500.0),
                c.getInt("physics.sleepSteps", 30, 1, 1200),
                c.getDouble("physics.bounceMinSpeed", 30.0, 0.0, 2000.0),
                c.getDouble("physics.friction", 0.6, 0.0, 10.0),
                c.getDouble("physics.windAcceleration", 60.0, 0.0, 2000.0),
                c.getInt("debug.spawnCount", 20, 1, 500));
    }

    /** Valori di default (gli stessi di from() su un file vuoto). */
    public static PhysicsSettings defaults() {
        return new PhysicsSettings(900.0, 9, 256, 12.0, 30, 30.0, 0.6, 60.0, 20);
    }
}
