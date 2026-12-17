package tests;

import core.config.PhysicsSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Component;
import ecs.Entity;
import ecs.World;
import ecs.components.BounceComponent;
import ecs.components.CircleColliderComponent;
import ecs.components.DebrisComponent;
import ecs.components.GravityComponent;
import ecs.components.LifetimeComponent;
import ecs.components.MassComponent;
import ecs.components.RenderLayer;
import ecs.components.ShapeRenderComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.components.WaterBodyComponent;
import ecs.components.WindAffectedComponent;
import ecs.systems.LifetimeSystem;
import ecs.systems.PhysicsQueries;
import ecs.systems.DebrisSpinSystem;
import ecs.systems.RenderSystem;
import game.Bodies;
import math.Vector2D;
import math.shape.Circle;
import math.shape.Polygon;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Test headless dei corpi di gioco (composizione dei componenti), dell'ordine di disegno e del costo di molti corpi. */
public class BodiesTest {

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testSphereComponents();
        testDebrisComponents();
        testDummyMass();
        testRenderOrderByLayer();
        testManyBodiesPerformance();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST BODIES PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static void has(World w, Entity e, List<Class<? extends Component>> mTypes) {
        for (Class<? extends Component> t : mTypes) LogTest.assertTrue(w.hasComponent(e, t), "componente " + t.getSimpleName());
    }

    private static void testSphereComponents() {
        World w = new World();
        Entity e = Bodies.sphere(w, 10, 20, 5.5, 0xFF123456);
        has(w, e, List.of(TransformComponent.class, VelocityComponent.class, CircleColliderComponent.class, GravityComponent.class,
                BounceComponent.class, SleepComponent.class, MassComponent.class, WaterBodyComponent.class, ShapeRenderComponent.class));
        LogTest.assertEquals(RenderLayer.PROJECTILE, w.getComponent(e, ShapeRenderComponent.class).iLayer, "layer");
        LogTest.assertEquals(0xFF123456, w.getComponent(e, ShapeRenderComponent.class).iColor, "colore");
        LogTest.assertEquals(1.0, w.getComponent(e, MassComponent.class).fMass, "massa proporzionale all'area");
        LogTest.assertEquals(-1, w.getComponent(e, BounceComponent.class).nMaxBounces, "rimbalzi infiniti");
        LogTest.assertEquals(20.0, w.getComponent(e, TransformComponent.class).vPosition.getY(), "posizione");
    }

    private static void testDebrisComponents() {
        World w = new World();
        Entity e = Bodies.debris(w, 10, 20, 30, -40, 2, 6, 0xFFAABBCC);
        has(w, e, List.of(DebrisComponent.class, WindAffectedComponent.class, WaterBodyComponent.class, SleepComponent.class));
        BounceComponent b = w.getComponent(e, BounceComponent.class);
        BounceComponent mCharacter = w.getComponent(Bodies.dummy(w, 0, 0), BounceComponent.class);
        LogTest.assertEquals(5, b.nMaxBounces, "cinque rimbalzi");
        LogTest.assertTrue(b.fBounciness >= 2 * mCharacter.fBounciness, "rimbalza almeno il doppio di un personaggio");
        LogTest.assertTrue(b.fFriction < mCharacter.fFriction, "scivola piu' di un personaggio");
        LogTest.assertEquals(6.0, w.getComponent(e, LifetimeComponent.class).fRemaining, "vita");
        LogTest.assertEquals(0.3, w.getComponent(e, MassComponent.class).fMass, "massa");
        LogTest.assertEquals(-40.0, w.getComponent(e, VelocityComponent.class).vVelocity.getY(), "velocita'");
        ShapeRenderComponent a = w.getComponent(e, ShapeRenderComponent.class);
        ShapeRenderComponent c = w.getComponent(Bodies.debris(w, 10, 20, 31, -40, 2, 6, 0xFFAABBCC), ShapeRenderComponent.class);
        LogTest.assertTrue(a.mShape instanceof Polygon && a.iColor != c.iColor, "schegge diverse tra loro");
        w.registerSystem(new DebrisSpinSystem());
        w.update(0.1);
        LogTest.assertTrue(w.getComponent(e, TransformComponent.class).fRotation != 0, "gira in aria");
        LogTest.assertEquals(RenderLayer.DEBRIS, w.getComponent(e, ShapeRenderComponent.class).iLayer, "layer");
    }

    private static void testDummyMass() {
        World w = new World();
        Entity e = Bodies.dummy(w, 0, 0);
        LogTest.assertEquals(11.0, w.getComponent(e, CircleColliderComponent.class).fRadius, "raggio");
        LogTest.assertEquals(4.0, w.getComponent(e, MassComponent.class).fMass, "massa");
        LogTest.assertEquals(RenderLayer.DUMMY, w.getComponent(e, ShapeRenderComponent.class).iLayer, "layer");
    }

    private static RenderSystem.Item item(int iLayer, int iColor) {
        return new RenderSystem.Item(new TransformComponent(),
                new ShapeRenderComponent(new Circle(new Vector2D(0, 0), 1), iColor, true, iLayer));
    }

    private static void testRenderOrderByLayer() {
        List<RenderSystem.Item> mItems = new ArrayList<>(List.of(item(RenderLayer.DEBRIS, 1), item(RenderLayer.PROJECTILE, 2),
                item(RenderLayer.DUMMY, 3), item(RenderLayer.PROJECTILE, 4), item(RenderLayer.DEBRIS, 5)));
        RenderSystem.sortByLayer(mItems);
        LogTest.assertEquals(List.of(3, 2, 4, 1, 5), mItems.stream().map(i -> i.mShapeRender().iColor).toList(), "layer crescente, ordine stabile");
        LogTest.assertEquals(0, new ShapeRenderComponent(new Circle(new Vector2D(0, 0), 1), 1, true).iLayer, "layer predefinito");
    }

    private static double msPerStep(World w, double fSeconds) {
        long nStart = System.nanoTime();
        TerrainCollisionTest.run(w, fSeconds, null);
        return (System.nanoTime() - nStart) / 1e6 / (fSeconds * 120);
    }

    private static void testManyBodiesPerformance() {
        World w = TerrainCollisionTest.world(TerrainCollisionTest.floor(), PhysicsSettings.defaults());
        w.registerSystem(new LifetimeSystem());
        Random r = new Random(3);
        for (int i = 0; i < 500; i++) Bodies.sphere(w, 20 + r.nextDouble() * 360, 10 + r.nextDouble() * 200, 4 + r.nextDouble() * 6, 0xFFFFFFFF);
        double fFalling = msPerStep(w, 2);
        LogTest.assertTrue(fFalling < 4.0, "500 corpi in caduta: " + fFalling + " ms per step");
        TerrainCollisionTest.run(w, 18, null);
        LogTest.assertTrue(PhysicsQueries.isSettled(w), "assestati entro 20 s");
        double fAsleep = msPerStep(w, 2);
        LogTest.assertTrue(fAsleep < 1.0, "500 corpi addormentati: " + fAsleep + " ms per step");
        System.out.printf(java.util.Locale.ROOT, "500 corpi: %.3f ms per step in caduta, %.3f addormentati%n", fFalling, fAsleep);
    }
}
