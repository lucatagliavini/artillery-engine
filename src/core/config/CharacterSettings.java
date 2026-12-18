package core.config;

/**********************************************************************************************
 * Valori base dei personaggi (game.properties), vedi design sez. 5.6. Le caratteristiche della scheda
 * li aumentano o riducono (CharacterSheet.scaled).
 * @param height altezza della figura (px)
 * @param walkSpeed velocita' di camminata (px/s)
 * @param jumpSpeedX velocita' in avanti del salto (px/s)
 * @param jumpSpeedY velocita' verso l'alto del salto (px/s)
 * @param jumpWindup tempo in cui si accuccia prima di staccare (s)
 * @param maxStep gradino piu' alto superabile camminando (px); limita anche la pendenza
 * @param sway oscillazione del mirino in piedi (gradi)
 * @param crouchSway oscillazione del mirino da abbassato (gradi)
 * @param swayPeriod durata di un'oscillazione (s)
 * @param blownSpeed velocita' della spinta oltre cui il personaggio vola via rotolando (px/s)
 * @param blownBounce rimbalzo di chi e' sbalzato (0 = nessuno, 1 = elastico)
 * @param riseTime tempo per rialzarsi da fermo dopo un volo, in cui non si muove (s)
 * @param health punti vita
 * @param statStep effetto di ogni punto di caratteristica sopra o sotto 3 (frazione)
 * @param spawnMode disposizione delle squadre
 * @param spawnDistance distanza minima tra i personaggi alla caduta (px)
 * @param spawnArea frazione centrale della mappa in cui cadono (0.1-1; 1 = tutta)
 * @param firstTurn scheda di chi gioca per primo; vuota = il primo della squadra 1
 */
public record CharacterSettings(
        double height,
        double walkSpeed,
        double jumpSpeedX,
        double jumpSpeedY,
        double jumpWindup,
        double maxStep,
        double sway,
        double crouchSway,
        double swayPeriod,
        double blownSpeed,
        double blownBounce,
        double riseTime,
        double health,
        double statStep,
        SpawnMode spawnMode,
        double spawnDistance,
        double spawnArea,
        String firstTurn) {

    public enum SpawnMode {
        /** Squadre mescolate su tutta la mappa. */
        RANDOM,
        /** Squadra 1 a sinistra, squadra 2 a destra. */
        GROUPED
    }

    public static CharacterSettings from(ConfigLoader c) {
        CharacterSettings d = defaults();
        return new CharacterSettings(
                c.getDouble("character.height", d.height, 22.0, 100.0),
                c.getDouble("character.walkSpeed", d.walkSpeed, 0.0, 500.0),
                c.getDouble("character.jumpSpeedX", d.jumpSpeedX, 0.0, 2000.0),
                c.getDouble("character.jumpSpeedY", d.jumpSpeedY, 0.0, 2000.0),
                c.getDouble("character.jumpWindup", d.jumpWindup, 0.0, 1.0),
                c.getDouble("character.maxStep", d.maxStep, 0.0, 11.0),
                c.getDouble("character.sway", d.sway, 0.0, 45.0),
                c.getDouble("character.crouchSway", d.crouchSway, 0.0, 45.0),
                c.getDouble("character.swayPeriod", d.swayPeriod, 0.1, 60.0),
                c.getDouble("character.blownSpeed", d.blownSpeed, 0.0, 2000.0),
                c.getDouble("character.blownBounce", d.blownBounce, 0.0, 0.95),
                c.getDouble("character.riseTime", d.riseTime, 0.3, 5.0),
                c.getDouble("character.health", d.health, 1.0, 10000.0),
                c.getDouble("character.statStep", d.statStep, 0.0, 0.45),
                c.getEnum("spawn.mode", SpawnMode.class, d.spawnMode),
                c.getDouble("spawn.distance", d.spawnDistance, 0.0, 2000.0),
                c.getDouble("spawn.area", d.spawnArea, 0.1, 1.0),
                c.getString("turn.first", d.firstTurn).trim());
    }

    /** Copia con un altro primo di turno. */
    public CharacterSettings withFirstTurn(String mId) {
        return new CharacterSettings(this.height, this.walkSpeed, this.jumpSpeedX, this.jumpSpeedY, this.jumpWindup, this.maxStep, this.sway,
                this.crouchSway, this.swayPeriod, this.blownSpeed, this.blownBounce, this.riseTime, this.health, this.statStep, this.spawnMode,
                this.spawnDistance, this.spawnArea, mId);
    }

    public static CharacterSettings defaults() {
        return new CharacterSettings(80.0, 70.0, 140.0, 330.0, 0.12, 10.0, 4.0, 1.0, 2.5, 150.0, 0.35, 1.2, 100.0, 0.15, SpawnMode.RANDOM, 120.0, 0.35, "");
    }
}
