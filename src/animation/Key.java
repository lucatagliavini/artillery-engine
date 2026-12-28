package animation;

import java.util.Map;
import java.util.Set;

/**
 * Posa chiave.
 * @param at quando: secondi, cicli, px/s o avanzamento, secondo l'animazione
 * @param easing passaggio dalla posa precedente
 * @param angles angoli; null se la posa e' presa da un'altra animazione
 * @param like id dell'animazione da cui prendere gli angoli; null se ha i suoi
 * @param face espressione; null = quella dell'animazione da cui prende gli angoli
 * @param contacts cio' che tocca terra (solo con Support.punti), come i campi seguenti
 * @param turn inclinazione in avanti di tutto il corpo (gradi, 90 = prono)
 * @param slope quanto il corpo segue la pendenza del terreno, da 0 a 1
 * @param shift spostamento orizzontale del bacino (altezze della figura)
 * @param height distanza da terra senza appoggi (altezze della figura)
 * @param turnAround da qui guarda chi lo ha colpito
 */
public record Key(double at, Easing easing, Map<Channel, Value> angles, String like, Face face, Set<Contact> contacts,
                  double turn, double slope, double shift, double height, boolean mirrorHead, boolean turnAround) {

    public Key {
        angles = angles == null ? null : Map.copyOf(angles);
        contacts = Set.copyOf(contacts);
    }
}
