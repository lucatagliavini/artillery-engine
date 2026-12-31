package game.match;

import core.config.ConfigLoader;

/**
 * Regole della partita (game.properties).
 * @param turnTime durata del turno (s)
 * @param deathPause pausa a fine turno se e' morto qualcuno (s)
 * @param windMax vento massimo sorteggiato a ogni turno (0 = mai vento)
 * @param intro presentazione a inizio partita
 * @param randomWind vento nuovo a ogni turno
 * @param timed il tempo del turno scade
 */
public record MatchRules(double turnTime, double deathPause, double windMax, boolean intro, boolean randomWind, boolean timed) {

    public static MatchRules from(ConfigLoader c) {
        MatchRules d = defaults();
        return new MatchRules(
                c.getDouble("turn.time", d.turnTime, 5.0, 600.0),
                c.getDouble("turn.deathPause", d.deathPause, 0.0, 10.0),
                c.getDouble("wind.max", d.windMax, 0.0, 1.0),
                c.getBoolean("match.intro", d.intro),
                true, true);
    }

    public static MatchRules defaults() {
        return new MatchRules(30.0, 1.5, 1.0, true, true, true);
    }

    /** Per gli script di prova: niente presentazione, vento casuale o tempo che scade. */
    public MatchRules forScript() {
        return new MatchRules(this.turnTime, this.deathPause, this.windMax, false, false, false);
    }
}
