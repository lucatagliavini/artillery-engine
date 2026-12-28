package game.weapon;

import ecs.Entity;
import ecs.World;
import ecs.systems.ExplosionSystem;
import ecs.systems.PhysicsEvents;
import terrain.TerrainMask;

/**
 * Tutto cio' che serve a un'arma per sparare.
 * @param x bocca dell'arma nel mondo, con y
 * @param aim direzione del colpo (radianti, 0 = destra, positivi verso il basso)
 * @param wind vento da -1 a 1
 * @param targetX x del mondo scelta col mouse (incursioni)
 * @param figureHeight altezza di un personaggio in piedi (px)
 * @param arm forza del braccio di chi spara: moltiplica la velocita' dei lanci, 1 = normale
 */
public record ShotContext(World world, TerrainMask mask, ExplosionSystem explosions, PhysicsEvents events, Entity shooter,
                          double x, double y, double aim, WeaponDef weapon, double wind, double targetX, double figureHeight, double arm) {
}
