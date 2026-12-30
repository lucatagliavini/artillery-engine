package ecs.components;

import ecs.Component;
import ecs.Entity;
import ecs.World;

/** Vita di un personaggio: a 0 e' morto, anche se il corpo resta in campo finche' il turno non passa. */
public class HealthComponent implements Component {

    public final int nMax;
    public int nHp;

    public HealthComponent(int nMax) {
        this.nMax = nMax;
        this.nHp = nMax;
    }

    /** Esiste ancora e ha vita; chi non ha questo componente e' vivo finche' esiste. */
    public static boolean alive(World w, Entity e) {
        if (!w.isAlive(e)) return false;
        HealthComponent h = w.getComponent(e, HealthComponent.class);
        return h == null || h.nHp > 0;
    }
}
