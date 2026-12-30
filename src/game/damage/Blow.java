package game.damage;

import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;

/**
 * Da dove viene il danno di un colpo o di un'esplosione.
 * @param weapon id dell'arma, per cercarne i valori in DamageRules
 * @param team squadra che ha sparato; -1 = nessuna
 * @param target chi e' centrato in pieno; null = nessuno, contano solo le distanze
 * @param height altezza del punto colpito sul centrato, da 0 (piedi) a 1 (testa); NaN = nessuna zona. Presa al contatto,
 *               prima che la spinta lo sposti
 * @param scale moltiplica il danno dell'arma
 */
public record Blow(String weapon, int team, Entity target, double height, double scale) {

    /** Squadra di un personaggio; -1 se non c'e' piu' o non e' un personaggio. */
    public static int teamOf(World w, Entity e) {
        CharacterComponent c = e == null || !w.isAlive(e) ? null : w.getComponent(e, CharacterComponent.class);
        return c == null ? -1 : c.nTeam;
    }
}
