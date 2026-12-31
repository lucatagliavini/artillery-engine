package core.config;

/**
 * Regole generali delle armi e del turno (game.properties).
 * @param defaultArma id dell'arma di default della categoria Arma
 * @param defaultEsplosivo id dell'arma di default della categoria Esplosivo
 * @param defaultIncursione id dell'arma di default della categoria Incursione
 * @param infiniteAmmo trucco: munizioni infinite
 * @param infiniteTime trucco: tempo del turno infinito (ha effetto da M5)
 * @param settleTimeout attesa massima dopo lo sparo prima di passare comunque il turno (s)
 * @param turnTime durata del turno (s)
 */
public record WeaponRules(String defaultArma, String defaultEsplosivo, String defaultIncursione,
                          boolean infiniteAmmo, boolean infiniteTime, double settleTimeout, double turnTime) {

    public static WeaponRules from(ConfigLoader c) {
        WeaponRules d = defaults();
        return new WeaponRules(
                c.getString("weapons.default.arma", d.defaultArma).trim(),
                c.getString("weapons.default.esplosivo", d.defaultEsplosivo).trim(),
                c.getString("weapons.default.incursione", d.defaultIncursione).trim(),
                c.getBoolean("cheat.infiniteAmmo", d.infiniteAmmo),
                c.getBoolean("cheat.infiniteTime", d.infiniteTime),
                c.getDouble("turn.settleTimeout", d.settleTimeout, 1.0, 60.0),
                c.getDouble("turn.time", d.turnTime, 5.0, 600.0));
    }

    public static WeaponRules defaults() {
        return new WeaponRules("spara_ticket", "bug_critico", "aggiornamento_forzato", false, false, 8.0, 30.0);
    }

    /** Copia con i trucchi cambiati (tasti F1/F2). */
    public WeaponRules withCheats(boolean bAmmo, boolean bTime) {
        return new WeaponRules(this.defaultArma, this.defaultEsplosivo, this.defaultIncursione, bAmmo, bTime,
                this.settleTimeout, this.turnTime);
    }
}
