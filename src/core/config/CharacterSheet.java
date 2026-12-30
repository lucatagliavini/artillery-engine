package core.config;

/**********************************************************************************************
 * Scheda di un personaggio (characters/&lt;id&gt;.properties), indipendente dalla squadra: cosi' un personaggio puo'
 * cambiarla. Le caratteristiche vanno da 1 a 5, 3 = normale (design sez. 5.6).
 * @param id nome del file
 * @param name nome mostrato in gioco
 * @param head foglio della testa in resources/characters/heads (vuoto = manichino)
 * @param top sopra: foglio e riga, es. sistemisti.1 (vuoto = manichino)
 * @param bottom sotto: foglio e completo, es. classici.B (vuoto = manichino)
 * @param bottomTone pantaloni rispetto al colore della squadra: negativo = piu' scuri, positivo = piu' chiari, 0 = uguali
 * @param skin colore della pelle (ARGB)
 * @param build corporatura: larghezza della figura, 1 = normale
 * @param health vita
 * @param pace passo
 * @param jump salto
 * @param steady mano ferma
 * @param arm braccio: gittata dei lanci
 * @param bulk stazza: piu' e' alta, meno vola via
 * @param rise come preferisce rialzarsi dopo un volo
 */
public record CharacterSheet(
        String id,
        String name,
        String head,
        String top,
        String bottom,
        double bottomTone,
        int skin,
        double build,
        int health,
        int pace,
        int jump,
        int steady,
        int arm,
        int bulk,
        RiseChoice rise) {

    /** Senza preferenze su come rialzarsi. */
    public CharacterSheet(String id, String name, String head, String top, String bottom, double bottomTone, int skin, double build,
                          int health, int pace, int jump, int steady, int arm, int bulk) {
        this(id, name, head, top, bottom, bottomTone, skin, build, health, pace, jump, steady, arm, bulk, RiseChoice.NONE);
    }

    public static CharacterSheet from(String mId, ConfigLoader c) {
        return new CharacterSheet(mId,
                c.getString("name", mId),
                c.getString("head", ""),
                c.getString("top", ""),
                c.getString("bottom", ""),
                c.getDouble("bottom.tone", 0.0, -1.0, 1.0),
                c.getColor("skin", 0xFFFDB27F),
                c.getDouble("build", 1.0, 0.8, 1.25),
                stat(c, "health"), stat(c, "pace"), stat(c, "jump"),
                stat(c, "steady"), stat(c, "arm"), stat(c, "bulk"), RiseChoice.from(c));
    }

    /** Valore base corretto dalla caratteristica: 3 lo lascia com'e', ogni punto vale fStep. */
    public static double scaled(double fBase, int nStat, double fStep) {
        return fBase * (1.0 + fStep * (nStat - 3));
    }

    private static int stat(ConfigLoader c, String mName) {
        return c.getInt("stat." + mName, 3, 1, 5);
    }
}
