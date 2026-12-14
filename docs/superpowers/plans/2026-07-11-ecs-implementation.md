# ECS Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Introdurre un Entity-Component-System completo in `src/ecs/` (Entity/Component/World/System/View sparse-set based, stage scheduler fisso) e collegarlo a `PlayState` con entity demo, riusando `math.physics` e `graphics.renderer2d` esistenti senza modificarli.

**Architecture:** Sparse-set storage per componente (`ComponentStore<T>`), `World` come registry entity+componenti+scheduler, `Stage` enum a 5 fasi fisse (`PRE_UPDATE→UPDATE→PHYSICS→POST_UPDATE→RENDER`), `PhysicsSystem`/`RenderSystem` come system-ponte verso `PhysicsWorld`/`Renderer2D` esistenti.

**Tech Stack:** Java 25, nessuna libreria esterna oltre JDK standard (`java.util.*`) e JavaFX 25.0.2 (solo per `RenderSystem`/`PlayState`).

## Riferimento

Spec approvata: `docs/specs/2026-07-11-ecs-design.md`. Questo piano implementa integralmente quella spec, incluse le decisioni: sparse-set storage, stage fissi, `PhysicsBodyComponent` come wrapper di `RigidBody` esistente, dirty-check scan (no observer/event-bus), `PlayState` riscritto con entity demo.

## Global Constraints

- JDK **Java 25**, nessuna feature JDK preview richiesta ma sintassi moderna benvenuta (`var`, switch a freccia, record) dove il resto del file già la usa.
- **Nessuna libreria esterna** oltre JavaFX 25.0.2 — solo `java.util.*`/JDK standard.
- Naming: classi `PascalCase`; metodi `camelCase`; campi istanza prefisso `m` (oggetti) / `f` (double/float) / `v` (Vector2D) / `i`/`n` (int) / `b` (boolean); costanti `UPPER_SNAKE`; pacchetti `lowercase`.
- Commenti e Javadoc in **italiano**, solo dove il *perché* non è ovvio — niente commenti che ripetono il nome del metodo.
- `System.out.println` è usato ovunque nel progetto (vedi `PlayState`, `GameContainer`) — per questo l'interfaccia ECS per i system si chiama **`GameSystem`**, non `System`, per non entrare in conflitto con `java.lang.System`.
- Nessun multithreading introdotto (CLAUDE.md lo vieta senza discussione esplicita) — `World.update()`/`World.render()` girano sincroni sul thread dell'Application JavaFX, come oggi.
- Repository **non è git-tracked** al momento di scrivere questo piano (`git status` fallirebbe). Se resta così quando esegui gli step "Commit", salta lo step (o fai prima `git init` con l'utente) — non è un blocco per il resto del piano.
- Percorso JavaFX SDK: `C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\lib` (da CLAUDE.md). Output compilazione: `out/production/DukeEngine`.
- Nessun framework di test esterno (no JUnit) — pattern del progetto: classe `*Test.java` con metodi `testXxx()` che lanciano `AssertionError` manuale, richiamati da `runAllTests()`, eseguibile da `main()`.

---

### Task 1: Entity + ciclo di vita entity in World

**Files:**
- Create: `src/ecs/Entity.java`
- Create: `src/ecs/World.java`
- Create: `src/ecs/EcsTest.java`

**Interfaces:**
- Produces: `record Entity(int id, int generation)`; `World.createEntity(): Entity`; `World.destroyEntity(Entity): void`; `World.isAlive(Entity): boolean`

- [ ] **Step 1: Creare `Entity`**

```java
package ecs;

public record Entity(int id, int generation) {}
```

- [ ] **Step 2: Creare `World` con solo il ciclo di vita entity**

```java
package ecs;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

public class World {

    private static final int INITIAL_ENTITY_CAPACITY = 64;

    private int[] mGeneration;
    private boolean[] mAlive;
    private final Deque<Integer> mFreeIds;
    private int mNextId;

    public World() {
        this.mGeneration = new int[INITIAL_ENTITY_CAPACITY];
        this.mAlive = new boolean[INITIAL_ENTITY_CAPACITY];
        this.mFreeIds = new ArrayDeque<>();
        this.mNextId = 0;
    }

    public Entity createEntity() {
        int iId;
        if (!mFreeIds.isEmpty()) {
            iId = mFreeIds.poll();
        } else {
            iId = mNextId++;
            ensureEntityCapacity(iId);
        }
        mAlive[iId] = true;
        return new Entity(iId, mGeneration[iId]);
    }

    public void destroyEntity(Entity mEntity) {
        requireAlive(mEntity);
        int iId = mEntity.id();
        mAlive[iId] = false;
        mGeneration[iId]++;
        mFreeIds.add(iId);
    }

    public boolean isAlive(Entity mEntity) {
        int iId = mEntity.id();
        return iId < mAlive.length && mAlive[iId] && mGeneration[iId] == mEntity.generation();
    }

    void requireAlive(Entity mEntity) {
        if (!isAlive(mEntity)) {
            throw new IllegalStateException("Entity non valida o distrutta: " + mEntity);
        }
    }

    int generationOf(int iId) {
        return mGeneration[iId];
    }

    private void ensureEntityCapacity(int iId) {
        if (iId < mGeneration.length) return;
        int iNewCapacity = Math.max(iId + 1, mGeneration.length * 2);
        mGeneration = Arrays.copyOf(mGeneration, iNewCapacity);
        mAlive = Arrays.copyOf(mAlive, iNewCapacity);
    }
}
```

- [ ] **Step 3: Creare il file di test manuale `EcsTest` con il primo test**

```java
package ecs;

public class EcsTest {

    public static void runAllTests() {
        testEntityCreateDestroyGeneration();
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

    public static void main(String[] args) {
        runAllTests();
    }
}
```

- [ ] **Step 4: Compilare ed eseguire**

Run: `javac -d out/production/DukeEngine -sourcepath src src/ecs/EcsTest.java`
Expected: nessun errore di compilazione.

Run: `java -cp out/production/DukeEngine ecs.EcsTest`
Expected:
```
OK: testEntityCreateDestroyGeneration
TUTTI I TEST ECS PASSATI
```

- [ ] **Step 5: Commit**

```bash
git add src/ecs/Entity.java src/ecs/World.java src/ecs/EcsTest.java
git commit -m "feat(ecs): entity lifecycle con generation-safe id recycling"
```

---

### Task 2: Component marker + ComponentStore sparse-set

**Files:**
- Create: `src/ecs/Component.java`
- Create: `src/ecs/ComponentStore.java`
- Modify: `src/ecs/EcsTest.java`

**Interfaces:**
- Consumes: nessuno (indipendente da `Entity`/`World` — lavora su `int` id grezzi)
- Produces: `interface Component {}`; `ComponentStore<T extends Component>` con `add(int,T)`, `remove(int)`, `get(int):T`, `has(int):boolean`, `size():int`, `entityIdAt(int):int`, `componentAt(int):T`

- [ ] **Step 1: Creare `Component`**

```java
package ecs;

public interface Component {}
```

- [ ] **Step 2: Creare `ComponentStore<T>`**

```java
package ecs;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ComponentStore<T extends Component> {

    private static final int INITIAL_SPARSE_CAPACITY = 64;
    private static final int NULL_INDEX = -1;

    private int[] mSparse;
    private final List<T> mDense;
    private final List<Integer> mDenseToEntity;

    public ComponentStore() {
        this.mSparse = new int[INITIAL_SPARSE_CAPACITY];
        Arrays.fill(this.mSparse, NULL_INDEX);
        this.mDense = new ArrayList<>();
        this.mDenseToEntity = new ArrayList<>();
    }

    public void add(int iEntityId, T mComponent) {
        ensureCapacity(iEntityId);
        if (has(iEntityId)) {
            throw new IllegalStateException(
                    "Entity id " + iEntityId + " ha gia' un componente di questo tipo.");
        }
        int iIndex = mDense.size();
        mDense.add(mComponent);
        mDenseToEntity.add(iEntityId);
        mSparse[iEntityId] = iIndex;
    }

    public void remove(int iEntityId) {
        if (!has(iEntityId)) return;
        int iIndex = mSparse[iEntityId];
        int iLastIndex = mDense.size() - 1;
        int iLastEntityId = mDenseToEntity.get(iLastIndex);

        // Swap-with-last per restare densi:
        mDense.set(iIndex, mDense.get(iLastIndex));
        mDenseToEntity.set(iIndex, iLastEntityId);
        mSparse[iLastEntityId] = iIndex;

        mDense.remove(iLastIndex);
        mDenseToEntity.remove(iLastIndex);
        mSparse[iEntityId] = NULL_INDEX;
    }

    public T get(int iEntityId) {
        if (!has(iEntityId)) return null;
        return mDense.get(mSparse[iEntityId]);
    }

    public boolean has(int iEntityId) {
        return iEntityId >= 0 && iEntityId < mSparse.length && mSparse[iEntityId] != NULL_INDEX;
    }

    public int size() {
        return mDense.size();
    }

    public int entityIdAt(int iDenseIndex) {
        return mDenseToEntity.get(iDenseIndex);
    }

    public T componentAt(int iDenseIndex) {
        return mDense.get(iDenseIndex);
    }

    private void ensureCapacity(int iEntityId) {
        if (iEntityId < mSparse.length) return;
        int iOldLength = mSparse.length;
        int iNewCapacity = Math.max(iEntityId + 1, mSparse.length * 2);
        mSparse = Arrays.copyOf(mSparse, iNewCapacity);
        Arrays.fill(mSparse, iOldLength, iNewCapacity, NULL_INDEX);
    }
}
```

- [ ] **Step 3: Aggiungere il test in `EcsTest`** (aggiungi il metodo e la chiamata in `runAllTests()`)

```java
public static void runAllTests() {
    testEntityCreateDestroyGeneration();
    testComponentStoreAddRemove();
    System.out.println("TUTTI I TEST ECS PASSATI");
}
```

```java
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

private static class DummyComponent implements Component {
    final int value;
    DummyComponent(int value) { this.value = value; }
}
```

- [ ] **Step 4: Compilare ed eseguire**

Run: `javac -d out/production/DukeEngine -sourcepath src src/ecs/EcsTest.java`
Expected: nessun errore.

Run: `java -cp out/production/DukeEngine ecs.EcsTest`
Expected:
```
OK: testEntityCreateDestroyGeneration
OK: testComponentStoreAddRemove
TUTTI I TEST ECS PASSATI
```

- [ ] **Step 5: Commit**

```bash
git add src/ecs/Component.java src/ecs/ComponentStore.java src/ecs/EcsTest.java
git commit -m "feat(ecs): sparse-set ComponentStore generico"
```

---

### Task 3: API componenti su World

**Files:**
- Modify: `src/ecs/World.java`
- Modify: `src/ecs/EcsTest.java`

**Interfaces:**
- Consumes: `ComponentStore<T>` (Task 2), `Entity`/`requireAlive` (Task 1)
- Produces: `World.addComponent(Entity, T): void`, `World.getComponent(Entity, Class<T>): T`, `World.hasComponent(Entity, Class<? extends Component>): boolean`, `World.removeComponent(Entity, Class<T>): void`

- [ ] **Step 1: Estendere `World` con lo storage dei componenti**

Sostituisci l'intero contenuto di `src/ecs/World.java` con:

```java
package ecs;

import java.util.Arrays;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

public class World {

    private static final int INITIAL_ENTITY_CAPACITY = 64;

    private int[] mGeneration;
    private boolean[] mAlive;
    private final Deque<Integer> mFreeIds;
    private int mNextId;

    private final Map<Class<? extends Component>, ComponentStore<? extends Component>> mStores;

    public World() {
        this.mGeneration = new int[INITIAL_ENTITY_CAPACITY];
        this.mAlive = new boolean[INITIAL_ENTITY_CAPACITY];
        this.mFreeIds = new ArrayDeque<>();
        this.mNextId = 0;
        this.mStores = new HashMap<>();
    }

    // ---------------------------------------------------------------
    // Entity lifecycle
    // ---------------------------------------------------------------

    public Entity createEntity() {
        int iId;
        if (!mFreeIds.isEmpty()) {
            iId = mFreeIds.poll();
        } else {
            iId = mNextId++;
            ensureEntityCapacity(iId);
        }
        mAlive[iId] = true;
        return new Entity(iId, mGeneration[iId]);
    }

    public void destroyEntity(Entity mEntity) {
        requireAlive(mEntity);
        int iId = mEntity.id();
        for (ComponentStore<? extends Component> mStore : mStores.values()) {
            mStore.remove(iId);
        }
        mAlive[iId] = false;
        mGeneration[iId]++;
        mFreeIds.add(iId);
    }

    public boolean isAlive(Entity mEntity) {
        int iId = mEntity.id();
        return iId < mAlive.length && mAlive[iId] && mGeneration[iId] == mEntity.generation();
    }

    void requireAlive(Entity mEntity) {
        if (!isAlive(mEntity)) {
            throw new IllegalStateException("Entity non valida o distrutta: " + mEntity);
        }
    }

    int generationOf(int iId) {
        return mGeneration[iId];
    }

    private void ensureEntityCapacity(int iId) {
        if (iId < mGeneration.length) return;
        int iNewCapacity = Math.max(iId + 1, mGeneration.length * 2);
        mGeneration = Arrays.copyOf(mGeneration, iNewCapacity);
        mAlive = Arrays.copyOf(mAlive, iNewCapacity);
    }

    // ---------------------------------------------------------------
    // Component API
    // ---------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private <T extends Component> ComponentStore<T> storeFor(Class<T> mType) {
        return (ComponentStore<T>) mStores.computeIfAbsent(mType, mKey -> new ComponentStore<T>());
    }

    @SuppressWarnings("unchecked")
    public <T extends Component> void addComponent(Entity mEntity, T mComponent) {
        requireAlive(mEntity);
        Class<T> mType = (Class<T>) mComponent.getClass();
        storeFor(mType).add(mEntity.id(), mComponent);
    }

    public <T extends Component> T getComponent(Entity mEntity, Class<T> mType) {
        requireAlive(mEntity);
        return storeFor(mType).get(mEntity.id());
    }

    public boolean hasComponent(Entity mEntity, Class<? extends Component> mType) {
        if (!isAlive(mEntity)) return false;
        ComponentStore<? extends Component> mStore = mStores.get(mType);
        return mStore != null && mStore.has(mEntity.id());
    }

    public <T extends Component> void removeComponent(Entity mEntity, Class<T> mType) {
        requireAlive(mEntity);
        ComponentStore<? extends Component> mStore = mStores.get(mType);
        if (mStore != null) mStore.remove(mEntity.id());
    }
}
```

- [ ] **Step 2: Aggiungere il test in `EcsTest`**

```java
public static void runAllTests() {
    testEntityCreateDestroyGeneration();
    testComponentStoreAddRemove();
    testWorldComponentApi();
    System.out.println("TUTTI I TEST ECS PASSATI");
}
```

```java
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
```

- [ ] **Step 3: Compilare ed eseguire**

Run: `javac -d out/production/DukeEngine -sourcepath src src/ecs/EcsTest.java`
Expected: nessun errore.

Run: `java -cp out/production/DukeEngine ecs.EcsTest`
Expected:
```
OK: testEntityCreateDestroyGeneration
OK: testComponentStoreAddRemove
OK: testWorldComponentApi
TUTTI I TEST ECS PASSATI
```

- [ ] **Step 4: Commit**

```bash
git add src/ecs/World.java src/ecs/EcsTest.java
git commit -m "feat(ecs): API componenti su World, cleanup automatico su destroyEntity"
```

---

### Task 4: Stage, GameSystem e scheduler

**Files:**
- Create: `src/ecs/Stage.java`
- Create: `src/ecs/GameSystem.java`
- Modify: `src/ecs/World.java`
- Modify: `src/ecs/EcsTest.java`

**Interfaces:**
- Consumes: `World` (Task 3)
- Produces: `enum Stage { PRE_UPDATE, UPDATE, PHYSICS, POST_UPDATE, RENDER }`; `interface GameSystem { Stage getStage(); void update(World, double); }`; `World.registerSystem(GameSystem): void`; `World.update(double): void`; `World.render(double): void`

- [ ] **Step 1: Creare `Stage`**

```java
package ecs;

public enum Stage {
    PRE_UPDATE,
    UPDATE,
    PHYSICS,
    POST_UPDATE,
    RENDER
}
```

- [ ] **Step 2: Creare `GameSystem`**

```java
package ecs;

public interface GameSystem {
    Stage getStage();
    void update(World mWorld, double fDeltaTime);
}
```

- [ ] **Step 3: Aggiungere lo scheduler a `World`**

Aggiungi questi campi nella sezione campi (dopo `mStores`):

```java
    private final Map<Stage, List<GameSystem>> mSystemsByStage;
```

Aggiungi gli import mancanti in cima al file (accanto agli import esistenti):

```java
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
```

Inizializza il campo nel costruttore, dopo `this.mStores = new HashMap<>();`:

```java
        this.mSystemsByStage = new EnumMap<>(Stage.class);
        for (Stage mStage : Stage.values()) {
            this.mSystemsByStage.put(mStage, new ArrayList<>());
        }
```

Aggiungi questi metodi in fondo alla classe, prima della parentesi graffa finale:

```java
    // ---------------------------------------------------------------
    // System scheduler
    // ---------------------------------------------------------------

    public void registerSystem(GameSystem mSystem) {
        mSystemsByStage.get(mSystem.getStage()).add(mSystem);
    }

    public void update(double fDeltaTime) {
        runStage(Stage.PRE_UPDATE, fDeltaTime);
        runStage(Stage.UPDATE, fDeltaTime);
        runStage(Stage.PHYSICS, fDeltaTime);
        runStage(Stage.POST_UPDATE, fDeltaTime);
    }

    public void render(double fAlpha) {
        runStage(Stage.RENDER, fAlpha);
    }

    private void runStage(Stage mStage, double fDeltaTime) {
        for (GameSystem mSystem : mSystemsByStage.get(mStage)) {
            mSystem.update(this, fDeltaTime);
        }
    }
```

- [ ] **Step 4: Aggiungere il test in `EcsTest`**

```java
public static void runAllTests() {
    testEntityCreateDestroyGeneration();
    testComponentStoreAddRemove();
    testWorldComponentApi();
    testSystemSchedulerOrder();
    System.out.println("TUTTI I TEST ECS PASSATI");
}
```

Aggiungi in cima al file gli import necessari per la lista di log:

```java
import java.util.ArrayList;
import java.util.List;
```

```java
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
```

- [ ] **Step 5: Compilare ed eseguire**

Run: `javac -d out/production/DukeEngine -sourcepath src src/ecs/EcsTest.java`
Expected: nessun errore.

Run: `java -cp out/production/DukeEngine ecs.EcsTest`
Expected:
```
OK: testEntityCreateDestroyGeneration
OK: testComponentStoreAddRemove
OK: testWorldComponentApi
OK: testSystemSchedulerOrder
TUTTI I TEST ECS PASSATI
```

- [ ] **Step 6: Commit**

```bash
git add src/ecs/Stage.java src/ecs/GameSystem.java src/ecs/World.java src/ecs/EcsTest.java
git commit -m "feat(ecs): stage fissi e scheduler GameSystem su World"
```

---

### Task 5: Query — `each()` single-componente e `view()` multi-componente

**Files:**
- Create: `src/ecs/EntityConsumer.java`
- Create: `src/ecs/EntityBiConsumer.java`
- Create: `src/ecs/View.java`
- Modify: `src/ecs/World.java`
- Modify: `src/ecs/EcsTest.java`

**Interfaces:**
- Consumes: `World`/`ComponentStore` (Task 2-4)
- Produces: `World.each(Class<T>, EntityConsumer<T>): void`; `World.view(Class<A>, Class<B>): View<A,B>`; `View<A,B>.forEach(EntityBiConsumer<A,B>): void`
- Nota: `each()` è necessario a `PhysicsSystem` (Task 7) per scandire le entity con un solo tipo di componente (`PhysicsBodyComponent`) — `view()` richiede sempre due tipi.

- [ ] **Step 1: Creare le functional interface**

```java
package ecs;

@FunctionalInterface
public interface EntityConsumer<T extends Component> {
    void accept(Entity mEntity, T mComponent);
}
```

```java
package ecs;

@FunctionalInterface
public interface EntityBiConsumer<A extends Component, B extends Component> {
    void accept(Entity mEntity, A mA, B mB);
}
```

- [ ] **Step 2: Creare `View<A,B>`**

```java
package ecs;

public class View<A extends Component, B extends Component> {

    private final World mWorld;
    private final ComponentStore<A> mStoreA;
    private final ComponentStore<B> mStoreB;

    View(World mWorld, ComponentStore<A> mStoreA, ComponentStore<B> mStoreB) {
        this.mWorld = mWorld;
        this.mStoreA = mStoreA;
        this.mStoreB = mStoreB;
    }

    public void forEach(EntityBiConsumer<A, B> mConsumer) {
        if (mStoreA.size() <= mStoreB.size()) {
            for (int i = 0; i < mStoreA.size(); i++) {
                int iEntityId = mStoreA.entityIdAt(i);
                if (!mStoreB.has(iEntityId)) continue;
                Entity mEntity = new Entity(iEntityId, mWorld.generationOf(iEntityId));
                mConsumer.accept(mEntity, mStoreA.componentAt(i), mStoreB.get(iEntityId));
            }
        } else {
            for (int i = 0; i < mStoreB.size(); i++) {
                int iEntityId = mStoreB.entityIdAt(i);
                if (!mStoreA.has(iEntityId)) continue;
                Entity mEntity = new Entity(iEntityId, mWorld.generationOf(iEntityId));
                mConsumer.accept(mEntity, mStoreA.get(iEntityId), mStoreB.componentAt(i));
            }
        }
    }
}
```

- [ ] **Step 3: Aggiungere `each()` e `view()` a `World`**

Aggiungi questi metodi in fondo alla classe `World` (prima della parentesi graffa finale):

```java
    // ---------------------------------------------------------------
    // Query
    // ---------------------------------------------------------------

    public <T extends Component> void each(Class<T> mType, EntityConsumer<T> mConsumer) {
        ComponentStore<T> mStore = storeFor(mType);
        for (int i = 0; i < mStore.size(); i++) {
            int iEntityId = mStore.entityIdAt(i);
            Entity mEntity = new Entity(iEntityId, generationOf(iEntityId));
            mConsumer.accept(mEntity, mStore.componentAt(i));
        }
    }

    public <A extends Component, B extends Component> View<A, B> view(Class<A> mTypeA, Class<B> mTypeB) {
        return new View<>(this, storeFor(mTypeA), storeFor(mTypeB));
    }
```

- [ ] **Step 4: Aggiungere i test in `EcsTest`**

```java
public static void runAllTests() {
    testEntityCreateDestroyGeneration();
    testComponentStoreAddRemove();
    testWorldComponentApi();
    testSystemSchedulerOrder();
    testEachSingleComponent();
    testViewIntersection();
    System.out.println("TUTTI I TEST ECS PASSATI");
}
```

```java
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

private static class ViewTestA implements Component {
    final int value;
    ViewTestA(int value) { this.value = value; }
}

private static class ViewTestB implements Component {
    final String label;
    ViewTestB(String label) { this.label = label; }
}
```

- [ ] **Step 5: Compilare ed eseguire**

Run: `javac -d out/production/DukeEngine -sourcepath src src/ecs/EcsTest.java`
Expected: nessun errore.

Run: `java -cp out/production/DukeEngine ecs.EcsTest`
Expected:
```
OK: testEntityCreateDestroyGeneration
OK: testComponentStoreAddRemove
OK: testWorldComponentApi
OK: testSystemSchedulerOrder
OK: testEachSingleComponent
OK: testViewIntersection
TUTTI I TEST ECS PASSATI
```

- [ ] **Step 6: Commit**

```bash
git add src/ecs/EntityConsumer.java src/ecs/EntityBiConsumer.java src/ecs/View.java src/ecs/World.java src/ecs/EcsTest.java
git commit -m "feat(ecs): query each()/view() lazy senza allocazioni per entity"
```

---

### Task 6: Componenti — Transform, ShapeRender, PhysicsBody

**Files:**
- Create: `src/ecs/components/TransformComponent.java`
- Create: `src/ecs/components/ShapeRenderComponent.java`
- Create: `src/ecs/components/PhysicsBodyComponent.java`
- Modify: `src/ecs/EcsTest.java`

**Interfaces:**
- Consumes: `Component` (Task 2), `math.Vector2D`, `math.shape.Shape`, `math.physics.body.RigidBody` (esistenti, invariati)
- Produces: `TransformComponent(vPosition, fRotation, fScale)`; `ShapeRenderComponent(mShape, iColor, bFill)`; `PhysicsBodyComponent(mBody)`
- **Nota importante:** la `Shape` dentro `ShapeRenderComponent` è **sempre local-space, centrata sull'origine (0,0)** — indipendente da un'eventuale `Shape` usata da un `PhysicsBodyComponent` sulla stessa entity (quella è world-space e mutata da `RigidBody.integrate()`). `RenderSystem` (Task 8) applica posizione/rotazione tramite `TransformComponent` e disegna la geometria come se fosse sempre a (0,0) — se passi la stessa istanza `Shape` sia al `RigidBody` che allo `ShapeRenderComponent` ottieni un doppio-transform e il disegno sarà nel posto sbagliato. Per entity con fisica, crea due `Shape` distinte (stessa forma/dimensione, una world-space per `RigidBody`, una local-space centrata a 0,0 per `ShapeRenderComponent`).

- [ ] **Step 1: Creare `TransformComponent`**

```java
package ecs.components;

import ecs.Component;
import math.Vector2D;

public class TransformComponent implements Component {

    public final Vector2D vPosition;
    public double fRotation;
    public double fScale;

    public TransformComponent(Vector2D vPosition, double fRotation, double fScale) {
        this.vPosition = vPosition;
        this.fRotation = fRotation;
        this.fScale = fScale;
    }

    public TransformComponent() {
        this(new Vector2D(0.0, 0.0), 0.0, 1.0);
    }
}
```

- [ ] **Step 2: Creare `ShapeRenderComponent`**

```java
package ecs.components;

import ecs.Component;
import math.shape.Shape;

public class ShapeRenderComponent implements Component {

    public final Shape mShape;
    public int iColor;
    public boolean bFill;

    public ShapeRenderComponent(Shape mShape, int iColor, boolean bFill) {
        this.mShape = mShape;
        this.iColor = iColor;
        this.bFill = bFill;
    }
}
```

- [ ] **Step 3: Creare `PhysicsBodyComponent`**

```java
package ecs.components;

import ecs.Component;
import math.physics.body.RigidBody;

public class PhysicsBodyComponent implements Component {

    public final RigidBody mBody;

    public PhysicsBodyComponent(RigidBody mBody) {
        this.mBody = mBody;
    }
}
```

- [ ] **Step 4: Aggiungere il test in `EcsTest`**

Aggiungi gli import in cima al file:

```java
import ecs.components.PhysicsBodyComponent;
import ecs.components.ShapeRenderComponent;
import ecs.components.TransformComponent;
import math.Vector2D;
import math.physics.body.BodyType;
import math.physics.body.RigidBody;
import math.shape.Circle;
```

```java
public static void runAllTests() {
    testEntityCreateDestroyGeneration();
    testComponentStoreAddRemove();
    testWorldComponentApi();
    testSystemSchedulerOrder();
    testEachSingleComponent();
    testViewIntersection();
    testComponentsHoldData();
    System.out.println("TUTTI I TEST ECS PASSATI");
}
```

```java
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
```

- [ ] **Step 5: Compilare ed eseguire**

Run: `javac -d out/production/DukeEngine -sourcepath src src/ecs/EcsTest.java`
Expected: nessun errore.

Run: `java -cp out/production/DukeEngine ecs.EcsTest`
Expected: tutte le righe `OK:` precedenti più `OK: testComponentsHoldData`, seguite da `TUTTI I TEST ECS PASSATI`.

- [ ] **Step 6: Commit**

```bash
git add src/ecs/components/TransformComponent.java src/ecs/components/ShapeRenderComponent.java src/ecs/components/PhysicsBodyComponent.java src/ecs/EcsTest.java
git commit -m "feat(ecs): componenti Transform/ShapeRender/PhysicsBody"
```

---

### Task 7: PhysicsSystem — ponte verso PhysicsWorld/RigidBody

**Files:**
- Create: `src/ecs/systems/PhysicsSystem.java`
- Modify: `src/ecs/EcsTest.java`

**Interfaces:**
- Consumes: `World.each`/`World.view` (Task 5), `PhysicsBodyComponent`/`TransformComponent` (Task 6), `math.physics.world.PhysicsWorld` (esistente, invariata: `addBody`, `removeBody`, `step`, `getBodyCount`)
- Produces: `PhysicsSystem` implementa `GameSystem`, stage `PHYSICS`; `PhysicsSystem.getPhysicsWorld(): PhysicsWorld`

- [ ] **Step 1: Creare `PhysicsSystem`**

```java
package ecs.systems;

import ecs.Entity;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.PhysicsBodyComponent;
import ecs.components.TransformComponent;
import math.physics.body.RigidBody;
import math.physics.world.PhysicsWorld;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class PhysicsSystem implements GameSystem {

    private final PhysicsWorld mPhysicsWorld;
    private final Map<Entity, RigidBody> mKnownBodies;

    public PhysicsSystem() {
        this(new PhysicsWorld());
    }

    public PhysicsSystem(PhysicsWorld mPhysicsWorld) {
        this.mPhysicsWorld = mPhysicsWorld;
        this.mKnownBodies = new HashMap<>();
    }

    @Override
    public Stage getStage() {
        return Stage.PHYSICS;
    }

    @Override
    public void update(World mWorld, double fDeltaTime) {
        syncKnownBodies(mWorld);
        mPhysicsWorld.step(fDeltaTime);
        syncTransformsFromBodies(mWorld);
    }

    public PhysicsWorld getPhysicsWorld() {
        return mPhysicsWorld;
    }

    private void syncKnownBodies(World mWorld) {
        Set<Entity> mCurrent = new HashSet<>();

        mWorld.each(PhysicsBodyComponent.class, (mEntity, mComponent) -> {
            mCurrent.add(mEntity);
            if (!mKnownBodies.containsKey(mEntity)) {
                mPhysicsWorld.addBody(mComponent.mBody);
                mKnownBodies.put(mEntity, mComponent.mBody);
            }
        });

        mKnownBodies.entrySet().removeIf(mEntry -> {
            if (mCurrent.contains(mEntry.getKey())) return false;
            mPhysicsWorld.removeBody(mEntry.getValue());
            return true;
        });
    }

    private void syncTransformsFromBodies(World mWorld) {
        mWorld.view(TransformComponent.class, PhysicsBodyComponent.class).forEach(
                (mEntity, mTransform, mPhysicsBody) -> {
                    mTransform.vPosition.set(mPhysicsBody.mBody.getPosition());
                    mTransform.fRotation = mPhysicsBody.mBody.getAngle();
                });
    }
}
```

- [ ] **Step 2: Aggiungere il test in `EcsTest`**

Aggiungi l'import in cima al file:

```java
import ecs.systems.PhysicsSystem;
```

```java
public static void runAllTests() {
    testEntityCreateDestroyGeneration();
    testComponentStoreAddRemove();
    testWorldComponentApi();
    testSystemSchedulerOrder();
    testEachSingleComponent();
    testViewIntersection();
    testComponentsHoldData();
    testPhysicsSystemSyncsTransform();
    System.out.println("TUTTI I TEST ECS PASSATI");
}
```

```java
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
```

- [ ] **Step 3: Compilare ed eseguire**

Run: `javac -d out/production/DukeEngine -sourcepath src src/ecs/EcsTest.java`
Expected: nessun errore.

Run: `java -cp out/production/DukeEngine ecs.EcsTest`
Expected: tutte le righe precedenti più `OK: testPhysicsSystemSyncsTransform`, seguite da `TUTTI I TEST ECS PASSATI`.

- [ ] **Step 4: Commit**

```bash
git add src/ecs/systems/PhysicsSystem.java src/ecs/EcsTest.java
git commit -m "feat(ecs): PhysicsSystem — bridge dirty-check verso PhysicsWorld"
```

---

### Task 8: RenderSystem — ponte verso Renderer2D

**Files:**
- Create: `src/ecs/systems/RenderSystem.java`

**Interfaces:**
- Consumes: `World.view` (Task 5), `TransformComponent`/`ShapeRenderComponent` (Task 6), `graphics.renderer2d.Renderer2D` (esistente, invariata)
- Produces: `RenderSystem` implementa `GameSystem`, stage `RENDER`, costruttore `RenderSystem(Renderer2D)`

Nessun test automatizzato per questo task — il progetto tratta il rendering come "test visivo, non automatizzato" (`docs/specs/CODING_STANDARDS.md`, sezione Test) perché `Renderer2D` richiede un `GraphicsContext` JavaFX reale (toolkit inizializzato). La verifica di questo system avviene nel run manuale del Task 9.

- [ ] **Step 1: Creare `RenderSystem`**

```java
package ecs.systems;

import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.ShapeRenderComponent;
import ecs.components.TransformComponent;
import graphics.renderer2d.Renderer2D;
import math.shape.AABB;
import math.shape.Circle;
import math.shape.Polygon;
import math.shape.Shape;

public class RenderSystem implements GameSystem {

    private final Renderer2D mRenderer;

    public RenderSystem(Renderer2D mRenderer) {
        this.mRenderer = mRenderer;
    }

    @Override
    public Stage getStage() {
        return Stage.RENDER;
    }

    @Override
    public void update(World mWorld, double fAlpha) {
        mWorld.view(TransformComponent.class, ShapeRenderComponent.class).forEach(
                (mEntity, mTransform, mShapeRender) -> drawEntity(mTransform, mShapeRender));
    }

    private void drawEntity(TransformComponent mTransform, ShapeRenderComponent mShapeRender) {
        mRenderer.pushTransform();
        mRenderer.translate(mTransform.vPosition.getX(), mTransform.vPosition.getY());
        mRenderer.rotate(mTransform.fRotation);
        mRenderer.scale(mTransform.fScale, mTransform.fScale);
        mRenderer.setFillColor(mShapeRender.iColor);

        drawShape(mShapeRender.mShape);

        mRenderer.popTransform();
    }

    private void drawShape(Shape mShape) {
        switch (mShape.getType()) {
            case CIRCLE -> {
                Circle mCircle = (Circle) mShape;
                mRenderer.fillCircle(
                        mCircle.getCenter().getX(), mCircle.getCenter().getY(), mCircle.getRadius());
            }
            case AABB -> {
                AABB mAabb = (AABB) mShape;
                double fHalfW = mAabb.getWidth() / 2.0;
                double fHalfH = mAabb.getHeight() / 2.0;
                mRenderer.fillRect(
                        mAabb.getCenter().getX() - fHalfW, mAabb.getCenter().getY() - fHalfH,
                        mAabb.getWidth(), mAabb.getHeight());
            }
            case POLYGON -> {
                Polygon mPolygon = (Polygon) mShape;
                int nCount = mPolygon.getVertexCount();
                double[] fXs = new double[nCount];
                double[] fYs = new double[nCount];
                for (int i = 0; i < nCount; i++) {
                    fXs[i] = mPolygon.getVertex(i).getX();
                    fYs[i] = mPolygon.getVertex(i).getY();
                }
                mRenderer.fillPolygon(fXs, fYs);
            }
        }
    }
}
```

- [ ] **Step 2: Compilare (richiede JavaFX sul module-path)**

Run: `javac -d out/production/DukeEngine --module-path "C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\lib" --add-modules javafx.controls -sourcepath src src/ecs/systems/RenderSystem.java`
Expected: nessun errore, nessun warning.

- [ ] **Step 3: Commit**

```bash
git add src/ecs/systems/RenderSystem.java
git commit -m "feat(ecs): RenderSystem — bridge verso Renderer2D"
```

---

### Task 9: Integrazione in PlayState

**Files:**
- Modify: `src/states/PlayState.java` (riscrittura completa del file)

**Interfaces:**
- Consumes: `World`, `PhysicsSystem`, `RenderSystem`, `TransformComponent`, `ShapeRenderComponent`, `PhysicsBodyComponent` (Task 1-8), `Renderer2D`/`Camera2D` (esistenti, invariati)
- Produces: `PlayState` guidato da ECS, nessuna nuova API pubblica (è un `GameState` concreto, stesso contratto di prima)

- [ ] **Step 1: Riscrivere `src/states/PlayState.java`**

```java
package states;

import ecs.World;
import ecs.components.PhysicsBodyComponent;
import ecs.components.ShapeRenderComponent;
import ecs.components.TransformComponent;
import ecs.systems.PhysicsSystem;
import ecs.systems.RenderSystem;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.Renderer2D;
import math.Vector2D;
import math.physics.body.BodyType;
import math.physics.body.RigidBody;
import math.shape.AABB;
import math.shape.Circle;
import math.shape.Polygon;

public class PlayState extends GameState {

    protected Renderer2D mRenderer;
    protected Camera2D mCamera;
    protected World mWorld;

    // Riferimento diretto per far ruotare il quadrato demo (nessun system dedicato, YAGNI):
    protected TransformComponent mSquareTransform;

    /**
     * Costruttore dello state.
     *
     * @param mStateName
     */
    public PlayState(String mStateName) {
        super(mStateName);
    }

    /** Partiremo con l'inizializzazione del livello. */
    @Override
    public void onInitialize() {
        System.out.println("INFO: State " + this.getName() + " - INITIALIZING");
        this.setPhase(StatePhase.INITIALIZING);
        // Passiamo al loading:
        this.onLoading();
        System.out.println("INFO: State " + this.getName() + " - INITIALIZED");
        this.setPhase(StatePhase.INITIALIZED);
    }

    /** Metodo per il loading. */
    @Override
    public void onLoading() {
        System.out.println("INFO: State " + this.getName() + " - START LOADING");
        this.setPhase(StatePhase.LOADING);

        // Renderer 2D immediate-mode + camera mondo:
        this.mRenderer = new Renderer2D(this.mGameCanvas.getGraphicsContext());
        this.mCamera = new Camera2D(0, 0, 1.0);

        // World ECS + system:
        this.mWorld = new World();
        this.mWorld.registerSystem(new PhysicsSystem());
        this.mWorld.registerSystem(new RenderSystem(this.mRenderer));
        this.createDemoEntities();

        // Fine LOADING:
        System.out.println("INFO: State " + this.getName() + " - LOADED");
        this.setPhase(StatePhase.LOADED);
    }

    /** Entity demo: quadrato rotante (solo visuale), cerchio dinamico (cade per gravita'),
     * triangolo statico — dimostra il bridge fisica-transform-rendering via ECS. */
    private void createDemoEntities() {
        // Quadrato rosso rotante al centro del mondo — nessuna fisica:
        var mSquare = this.mWorld.createEntity();
        this.mSquareTransform = new TransformComponent(new Vector2D(0, 0), 0.0, 1.0);
        this.mWorld.addComponent(mSquare, this.mSquareTransform);
        this.mWorld.addComponent(mSquare, new ShapeRenderComponent(
                new AABB(new Vector2D(0, 0), 80, 80), 0xFFE74C3C, true));

        // Cerchio verde — dinamico, cade per gravita':
        var mFallingCircle = this.mWorld.createEntity();
        RigidBody mCircleBody = new RigidBody(
                new Circle(new Vector2D(-150, -100), 50), BodyType.DYNAMIC,
                1.0, 1.0, 0.4, 0.2, 0.1, 0.1);
        this.mWorld.addComponent(mFallingCircle, new TransformComponent());
        this.mWorld.addComponent(mFallingCircle, new PhysicsBodyComponent(mCircleBody));
        this.mWorld.addComponent(mFallingCircle, new ShapeRenderComponent(
                new Circle(new Vector2D(0, 0), 50), 0xFF2ECC71, true));

        // Triangolo blu a destra — statico, solo visuale:
        var mTriangle = this.mWorld.createEntity();
        this.mWorld.addComponent(mTriangle, new TransformComponent(new Vector2D(150, 0), 0.0, 1.0));
        this.mWorld.addComponent(mTriangle, new ShapeRenderComponent(
                new Polygon(new Vector2D[]{
                        new Vector2D(0, -40),
                        new Vector2D(40, 40),
                        new Vector2D(-40, 40)
                }), 0xFF3498DB, true));
    }

    /** Gestione degli inputs. */
    public void onHandleInputs(double fDeltaTime) {
        // Nessun input nella demo.
    }

    /** Metodo obbligatorio per l'update. */
    @Override
    public void onUpdate(double fDeltaTime) {
        this.mSquareTransform.fRotation += fDeltaTime;
        this.mWorld.update(fDeltaTime);
    }

    /** Metodo per il rendering — World disegna le entity via RenderSystem, HUD fuori dalla camera. */
    @Override
    public void onRender(double fAlpha) {
        this.mRenderer.begin(0xFF1A1A2E);

        this.mRenderer.pushCamera(this.mCamera);
            this.mWorld.render(fAlpha);
        this.mRenderer.popCamera();

        // HUD in coordinate schermo, non risente della camera:
        this.mRenderer.setFillColor(0xFFFFFFFF);
        this.mRenderer.setFont("Arial", 14);
        this.mRenderer.drawText("DukeEngine — ECS demo", 16, 24);

        this.mRenderer.end();
    }
}
```

- [ ] **Step 2: Compilare l'intero grafo raggiungibile da `Main`**

Run: `javac -d out/production/DukeEngine --module-path "C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\lib" --add-modules javafx.controls -sourcepath src src/Main.java`
Expected: nessun errore, nessun warning.

- [ ] **Step 3: Eseguire l'app e osservare a video**

Run: `java --module-path "C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\lib" --add-modules javafx.controls,javafx.graphics -cp out/production/DukeEngine Main`

Expected (visivo, nessuna eccezione in console):
- Quadrato rosso al centro che ruota nel tempo
- Cerchio verde che cade dall'alto-sinistra per gravità (eventualmente rimbalza/frena secondo `fRestitution`/`fFriction`)
- Triangolo blu statico a destra
- Testo HUD "DukeEngine — ECS demo" in alto a sinistra, fisso (non ruota/non si muove con la camera)

- [ ] **Step 4: Commit**

```bash
git add src/states/PlayState.java
git commit -m "feat(ecs): PlayState guidato da World ECS con entity demo"
```

---

### Task 10: Verifica finale e aggiornamento CLAUDE.md

**Files:**
- Modify: `CLAUDE.md`

**Interfaces:**
- Consumes: tutto quanto sopra
- Produces: nessuna nuova API — solo verifica end-to-end e documentazione allineata

- [ ] **Step 1: Rieseguire l'intera suite `EcsTest`**

Run: `javac -d out/production/DukeEngine -sourcepath src src/ecs/EcsTest.java && java -cp out/production/DukeEngine ecs.EcsTest`
Expected: tutte le 8 righe `OK:` (una per test da Task 1 a Task 7) seguite da `TUTTI I TEST ECS PASSATI`, nessuna eccezione.

- [ ] **Step 2: Compilare l'intero `src/` a tappeto**

Run (da Git Bash / Bash tool): `javac -d out/production/DukeEngine --module-path "C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\lib" --add-modules javafx.controls -sourcepath src $(find src -name "*.java")`

(oppure, se preferisci evitare il glob da riga di comando: IntelliJ → Build → Rebuild Project)

Expected: 0 errori. I due bug storici in `math/collision` risultano già fissati (sessione 2026-07-09) — se ricompaiono un errore di compilazione qui è un regressione da investigare, non da ignorare.

- [ ] **Step 3: Aggiornare la sezione "Struttura Packages" di `CLAUDE.md`**

Nel blocco packages di `CLAUDE.md`, aggiungi una nuova voce `ecs/` subito dopo `graphics/` (segui lo stile delle voci esistenti):

```
├── ecs/                            # Entity-Component-System
│   ├── Entity.java / Component.java / ComponentStore.java
│   ├── World.java                 # registry entity/componenti + scheduler stage
│   ├── Stage.java / GameSystem.java
│   ├── View.java / EntityConsumer.java / EntityBiConsumer.java
│   ├── components/                # TransformComponent, ShapeRenderComponent, PhysicsBodyComponent
│   ├── systems/                   # PhysicsSystem (bridge math.physics), RenderSystem (bridge Renderer2D)
│   └── EcsTest.java                # test manuali (no JUnit)
```

- [ ] **Step 4: Commit**

```bash
git add CLAUDE.md
git commit -m "docs: aggiorna struttura packages con ecs/"
```

---

## Follow-up (fuori da questo piano)

Come da spec (sezione "Follow-up pianificato"): una volta chiuso questo piano e verificato il run demo, pianificare una sessione separata di **benchmark comparativo tra le implementazioni di broadphase** (`BruteForceBroadphase`, `SpatialGridBroadphase`, `SweepAndPruneBroadphase`) usando entity gestite via ECS a scala realistica.
