package ecs;

import java.util.ArrayList;
import java.util.List;

import ecs.components.PhysicsBodyComponent;
import ecs.components.ShapeRenderComponent;
import ecs.components.TransformComponent;
import ecs.systems.PhysicsSystem;
import math.Vector2D;
import math.physics.body.BodyType;
import math.physics.body.RigidBody;
import math.shape.Circle;

public class EcsTest {

    public static void runAllTests() {
        testEntityCreateDestroyGeneration();
        testComponentStoreAddRemove();
        testWorldComponentApi();
        testSystemSchedulerOrder();
        testEachSingleComponent();
        testViewIntersection();
        testComponentsHoldData();
        testPhysicsSystemSyncsTransform();
        testEntityCount();
        System.out.println("TUTTI I TEST ECS PASSATI");
    }

    private static void testEntityCreateDestroyGeneration() {
        World mWorld = new World();
        Entity mEntityA = mWorld.createEntity();
        if (!mWorld.isAlive(mEntityA)) {
            throw new AssertionError("Entity appena creata deve essere viva.");
        }
        if (mEntityA.generation() != 0) {
            throw new AssertionError("La prima generation deve essere 0.");
        }

        mWorld.destroyEntity(mEntityA);
        if (mWorld.isAlive(mEntityA)) {
            throw new AssertionError("Entity distrutta non deve essere piu' viva.");
        }

        Entity mEntityB = mWorld.createEntity(); // ricicla lo stesso id
        if (mEntityB.id() != mEntityA.id()) {
            throw new AssertionError("Lo slot libero deve essere riciclato per il prossimo createEntity().");
        }
        if (mEntityB.generation() != mEntityA.generation() + 1) {
            throw new AssertionError("La generation deve incrementare dopo il riciclo dello slot.");
        }
        if (mWorld.isAlive(mEntityA)) {
            throw new AssertionError("Il riferimento vecchio (generation stale) non deve risultare vivo.");
        }
        if (!mWorld.isAlive(mEntityB)) {
            throw new AssertionError("La nuova entity nello slot riciclato deve essere viva.");
        }

        System.out.println("OK: testEntityCreateDestroyGeneration");
    }

    private static void testComponentStoreAddRemove() {
        ComponentStore<DummyComponent> mStore = new ComponentStore<>();
        mStore.add(0, new DummyComponent(10));
        mStore.add(1, new DummyComponent(20));
        mStore.add(2, new DummyComponent(30));

        if (mStore.size() != 3) {
            throw new AssertionError("size deve essere 3, era " + mStore.size());
        }
        if (mStore.get(1).value != 20) {
            throw new AssertionError("get(1) deve restituire value=20");
        }

        // Rimuoviamo l'elemento centrale, verifichiamo lo swap-with-last:
        mStore.remove(1);
        if (mStore.size() != 2) {
            throw new AssertionError("size deve essere 2 dopo remove, era " + mStore.size());
        }
        if (mStore.has(1)) {
            throw new AssertionError("entity 1 non deve piu' avere il componente.");
        }
        if (!mStore.has(0) || mStore.get(0).value != 10) {
            throw new AssertionError("entity 0 deve restare invariata dopo lo swap.");
        }
        if (!mStore.has(2) || mStore.get(2).value != 30) {
            throw new AssertionError("entity 2 deve restare accessibile dopo lo swap.");
        }

        System.out.println("OK: testComponentStoreAddRemove");
    }

    private static void testWorldComponentApi() {
        World mWorld = new World();
        Entity mEntity = mWorld.createEntity();

        if (mWorld.hasComponent(mEntity, DummyComponent.class)) {
            throw new AssertionError("Entity appena creata non deve avere componenti.");
        }

        mWorld.addComponent(mEntity, new DummyComponent(42));
        if (!mWorld.hasComponent(mEntity, DummyComponent.class)) {
            throw new AssertionError("hasComponent deve essere true dopo addComponent.");
        }
        if (mWorld.getComponent(mEntity, DummyComponent.class).value != 42) {
            throw new AssertionError("getComponent deve restituire il componente aggiunto.");
        }

        mWorld.removeComponent(mEntity, DummyComponent.class);
        if (mWorld.hasComponent(mEntity, DummyComponent.class)) {
            throw new AssertionError("hasComponent deve essere false dopo removeComponent.");
        }

        // Verifichiamo che destroyEntity ripulisca anche i componenti residui:
        Entity mEntity2 = mWorld.createEntity();
        mWorld.addComponent(mEntity2, new DummyComponent(7));
        mWorld.destroyEntity(mEntity2);
        if (mWorld.hasComponent(mEntity2, DummyComponent.class)) {
            throw new AssertionError("hasComponent su entity distrutta deve essere false.");
        }

        System.out.println("OK: testWorldComponentApi");
    }

    private static void testSystemSchedulerOrder() {
        World mWorld = new World();
        List<String> mLog = new ArrayList<>();

        mWorld.registerSystem(new GameSystem() {
            public Stage getStage() { return Stage.UPDATE; }
            public void update(World w, double dt) { mLog.add("update-A"); }
        });
        mWorld.registerSystem(new GameSystem() {
            public Stage getStage() { return Stage.PRE_UPDATE; }
            public void update(World w, double dt) { mLog.add("pre-update"); }
        });
        mWorld.registerSystem(new GameSystem() {
            public Stage getStage() { return Stage.UPDATE; }
            public void update(World w, double dt) { mLog.add("update-B"); }
        });
        mWorld.registerSystem(new GameSystem() {
            public Stage getStage() { return Stage.RENDER; }
            public void update(World w, double dt) { mLog.add("render"); }
        });

        mWorld.update(0.016);
        List<String> mExpectedUpdateLog = List.of("pre-update", "update-A", "update-B");
        if (!mLog.equals(mExpectedUpdateLog)) {
            throw new AssertionError("Ordine stage/registrazione errato in update(): " + mLog);
        }

        mWorld.render(1.0);
        if (!mLog.get(3).equals("render")) {
            throw new AssertionError("render() deve eseguire solo lo stage RENDER.");
        }
        if (mLog.size() != 4) {
            throw new AssertionError("render() non deve rieseguire gli altri stage: " + mLog);
        }

        System.out.println("OK: testSystemSchedulerOrder");
    }

    private static void testEachSingleComponent() {
        World mWorld = new World();
        Entity mA = mWorld.createEntity();
        Entity mB = mWorld.createEntity();
        mWorld.addComponent(mA, new DummyComponent(1));
        mWorld.addComponent(mB, new DummyComponent(2));

        List<Integer> mValues = new ArrayList<>();
        mWorld.each(DummyComponent.class, (mEntity, mComponent) -> mValues.add(mComponent.value));

        if (mValues.size() != 2 || !mValues.contains(1) || !mValues.contains(2)) {
            throw new AssertionError("each() deve visitare tutte le entity col componente: " + mValues);
        }

        System.out.println("OK: testEachSingleComponent");
    }

    private static void testViewIntersection() {
        World mWorld = new World();

        Entity mBoth1 = mWorld.createEntity();
        Entity mOnlyA = mWorld.createEntity();
        Entity mOnlyB = mWorld.createEntity();
        Entity mBoth2 = mWorld.createEntity();

        mWorld.addComponent(mBoth1, new ViewTestA(1));
        mWorld.addComponent(mBoth1, new ViewTestB("uno"));

        mWorld.addComponent(mOnlyA, new ViewTestA(2));

        mWorld.addComponent(mOnlyB, new ViewTestB("due"));

        mWorld.addComponent(mBoth2, new ViewTestA(4));
        mWorld.addComponent(mBoth2, new ViewTestB("quattro"));

        List<Entity> mVisited = new ArrayList<>();
        mWorld.view(ViewTestA.class, ViewTestB.class).forEach((mEntity, mA, mB) -> {
            mVisited.add(mEntity);
            if (mEntity.equals(mBoth1) && (mA.value != 1 || !mB.label.equals("uno"))) {
                throw new AssertionError("Dati componente errati per mBoth1.");
            }
            if (mEntity.equals(mBoth2) && (mA.value != 4 || !mB.label.equals("quattro"))) {
                throw new AssertionError("Dati componente errati per mBoth2.");
            }
        });

        if (mVisited.size() != 2 || !mVisited.contains(mBoth1) || !mVisited.contains(mBoth2)) {
            throw new AssertionError("view() deve visitare solo le entity con entrambi i componenti: " + mVisited);
        }

        System.out.println("OK: testViewIntersection");
    }

    private static void testComponentsHoldData() {
        TransformComponent mDefaultTransform = new TransformComponent();
        if (mDefaultTransform.vPosition.getX() != 0.0 || mDefaultTransform.vPosition.getY() != 0.0
                || mDefaultTransform.fRotation != 0.0 || mDefaultTransform.fScale != 1.0) {
            throw new AssertionError("Valori di default TransformComponent errati.");
        }

        TransformComponent mTransform = new TransformComponent(new Vector2D(5.0, 7.0), 1.57, 2.0);
        if (mTransform.vPosition.getX() != 5.0 || mTransform.vPosition.getY() != 7.0) {
            throw new AssertionError("vPosition non memorizzata correttamente.");
        }

        Circle mCircle = new Circle(new Vector2D(0.0, 0.0), 20.0);
        ShapeRenderComponent mShapeRender = new ShapeRenderComponent(mCircle, 0xFFFF0000, true);
        if (mShapeRender.mShape != mCircle || mShapeRender.iColor != 0xFFFF0000 || !mShapeRender.bFill) {
            throw new AssertionError("ShapeRenderComponent non memorizza correttamente i valori.");
        }

        RigidBody mBody = new RigidBody(
                new Circle(new Vector2D(10.0, 10.0), 15.0), BodyType.DYNAMIC,
                1.0, 1.0, 0.5, 0.3, 0.0, 0.0);
        PhysicsBodyComponent mPhysicsBody = new PhysicsBodyComponent(mBody);
        if (mPhysicsBody.mBody != mBody) {
            throw new AssertionError("PhysicsBodyComponent non mantiene il riferimento al RigidBody.");
        }

        System.out.println("OK: testComponentsHoldData");
    }

    private static void testPhysicsSystemSyncsTransform() {
        World mWorld = new World();
        PhysicsSystem mPhysicsSystem = new PhysicsSystem();

        Entity mEntity = mWorld.createEntity();
        RigidBody mBody = new RigidBody(
                new Circle(new Vector2D(0.0, 0.0), 10.0), BodyType.DYNAMIC,
                1.0, 1.0, 0.0, 0.0, 0.0, 0.0);
        mWorld.addComponent(mEntity, new TransformComponent());
        mWorld.addComponent(mEntity, new PhysicsBodyComponent(mBody));

        for (int i = 0; i < 10; i++) {
            mPhysicsSystem.update(mWorld, 1.0 / 60.0);
        }

        TransformComponent mTransform = mWorld.getComponent(mEntity, TransformComponent.class);
        Vector2D mBodyPosition = mBody.getPosition();

        if (mTransform.vPosition.getX() != mBodyPosition.getX()
                || mTransform.vPosition.getY() != mBodyPosition.getY()) {
            throw new AssertionError("TransformComponent deve rispecchiare la posizione del RigidBody dopo lo step fisico.");
        }
        if (mBodyPosition.getY() == 0.0) {
            throw new AssertionError("Il corpo DYNAMIC doveva muoversi per effetto della gravita'.");
        }
        if (mPhysicsSystem.getPhysicsWorld().getBodyCount() != 1) {
            throw new AssertionError("Il RigidBody doveva essere registrato in PhysicsWorld.");
        }

        mWorld.destroyEntity(mEntity);
        mPhysicsSystem.update(mWorld, 1.0 / 60.0);
        if (mPhysicsSystem.getPhysicsWorld().getBodyCount() != 0) {
            throw new AssertionError("Il RigidBody doveva essere rimosso da PhysicsWorld dopo la distruzione dell'entity.");
        }

        System.out.println("OK: testPhysicsSystemSyncsTransform");
    }

    private static class DummyComponent implements Component {
        final int value;
        DummyComponent(int value) { this.value = value; }
    }

    private static class ViewTestA implements Component {
        final int value;
        ViewTestA(int value) { this.value = value; }
    }

    private static class ViewTestB implements Component {
        final String label;
        ViewTestB(String label) { this.label = label; }
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static void testEntityCount() {
        World mWorld = new World();
        if (mWorld.getEntityCount() != 0) throw new AssertionError("World vuoto: 0 entity.");
        Entity mA = mWorld.createEntity();
        mWorld.createEntity();
        mWorld.destroyEntity(mA);
        mWorld.createEntity();
        if (mWorld.getEntityCount() != 2) throw new AssertionError("Attese 2 entity vive, trovate " + mWorld.getEntityCount());
        System.out.println("OK: testEntityCount");
    }
}
