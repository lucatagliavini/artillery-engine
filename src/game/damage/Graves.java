package game.damage;

import core.log.Log;
import core.log.LogCategory;
import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.TransformComponent;
import game.Bodies;
import math.Vector2D;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/** Fine del turno: al posto dei morti restano le lapidi (design M5, sez. 5.3). */
public final class Graves {

    private Graves() {
    }

    /** Mette una lapide al posto di ogni morto; chi e' annegato continua ad affondare, senza lapide. @param mTeamColor colore (ARGB) di una squadra */
    public static void bury(World w, IntUnaryOperator mTeamColor) {
        List<Entity> mDead = new ArrayList<>();
        w.each(CharacterComponent.class, (e, c) -> {
            if (c.bDead && !DamageSystem.drowned(w, e)) mDead.add(e);
        });
        for (Entity e : mDead) {
            CharacterComponent c = w.getComponent(e, CharacterComponent.class);
            Vector2D v = w.getComponent(e, TransformComponent.class).vPosition;
            Bodies.tomb(w, v.getX(), v.getY(), mTeamColor.applyAsInt(c.nTeam));
            w.destroyEntity(e);
            Log.info(LogCategory.CHAR, "Lapide per " + c.mSheet.name());
        }
    }
}
