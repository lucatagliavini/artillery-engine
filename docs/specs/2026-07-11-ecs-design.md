# ECS — Spec di Design

**Data:** 2026-07-11
**Progetto:** DukeEngine
**Stato:** Approvato — in attesa di implementazione

---

## 1. Obiettivo

Introdurre un Entity-Component-System completo ("da manuale") per sostituire l'assenza totale
di un concetto di "game object" nel motore (il vecchio `GameObject`/`ObjectManager` è stato
eliminato nella sessione 2026-07-09). L'ECS deve permettere di comporre entità (player, nemici,
proiettili, pickup, ecc.) da componenti dati puri, elaborati da system disaccoppiati, e fare da
ponte tra il sistema fisico esistente (`math.physics`) e il rendering (`Renderer2D`) senza
riscrivere nessuno dei due.

---

## 2. Scope

### Incluso

- `Entity` — id + generation, nessuno stato oltre l'identità
- `Component` — interfaccia marker, dati puri
- `ComponentStore<T>` — storage sparse-set per tipo di componente
- `World` — registry entity/componenti, alloc/dealloc con riciclo id
- `System` + `Stage` (enum: `PRE_UPDATE`, `UPDATE`, `PHYSICS`, `POST_UPDATE`, `RENDER`) — scheduler a stage fissi, ordine di registrazione dentro stage
- `View`/query multi-componente (`world.view(A.class, B.class)`), iterazione lazy senza allocazioni per entity
- Componenti iniziali: `TransformComponent`, `ShapeRenderComponent`, `PhysicsBodyComponent`
- System iniziali: `PhysicsSystem` (bridge verso `PhysicsWorld`/`RigidBody` esistenti, dirty-check scan per sync), `RenderSystem` (bridge verso `Renderer2D`)
- Riscrittura `PlayState` per usare `World` al posto delle shape demo hardcoded
- Test manuali stile `EcsTest.runAllTests()` (no librerie esterne)

### Escluso (YAGNI — rimandato a piani successivi)

- Serializzazione / prefab / scene loading da file
- Query cache precompilate per performance estrema
- Query spaziali su entity ECS (es. "entity entro raggio R") — concettualmente diverse dalle query per componente, non richieste ora
- Parallelizzazione system (multithread) — vietato senza discussione esplicita (CLAUDE.md)
- Pooling avanzato oltre lo swap-remove nativo dello sparse-set
- Editor/tooling visuale per entity
- Migrazione della collision broadphase (`SpatialGridBroadphase`, `BruteForceBroadphase`, ecc.) a query ECS-native — `PhysicsWorld` resta black-box invariato, il bridge è solo `PhysicsBodyComponent`

### Follow-up pianificato (non in questo piano, ma da tracciare)

Una volta completato l'ECS e verificato il primo test end-to-end con entity reali (demo in
`PlayState`), fare un **benchmark comparativo tra le implementazioni di broadphase**
(`BruteForceBroadphase`, `SpatialGridBroadphase`, `SweepAndPruneBroadphase`) con entity
gestite via ECS, per capire quale usare di default a scala realistica. Da pianificare come
sessione/piano separato dopo la chiusura di questo.

---

## 3. Struttura Package

```
src/
└── ecs/
    ├── Entity.java                    ← record(id, generation)
    ├── Component.java                 ← interfaccia marker
    ├── ComponentStore.java            ← sparse-set generico
    ├── World.java                     ← registry + scheduler entrypoint
    ├── System.java                    ← interfaccia (getStage, update)
    ├── Stage.java                     ← enum ordine fisso
    ├── View.java                      ← iteratore lazy multi-componente
    ├── components/
    │   ├── TransformComponent.java
    │   ├── ShapeRenderComponent.java
    │   └── PhysicsBodyComponent.java
    ├── systems/
    │   ├── PhysicsSystem.java
    │   └── RenderSystem.java
    └── EcsTest.java                   ← test manuali (no JUnit)
```

Classi esistenti toccate:

| File | Modifica |
|------|----------|
| `states/PlayState.java` | Riscritto: possiede `World`, crea entity demo invece di shape hardcoded, `onUpdate`→`World.update(dt)`, `onRender`→`World.render(alpha)` |

Nessuna modifica a `math/physics/**` o `graphics/renderer2d/**` — riusati com'è tramite i componenti-ponte.

---

## 4. Design dettagliato

### 4.1 Entity

```java
public record Entity(int id, int generation) {}
```

Il `generation` incrementa ogni volta che uno slot id viene riciclato dopo `destroyEntity()`.
Un `Entity` "vecchio" tenuto per errore non punta silenziosamente a un'entity diversa nata
nello stesso slot: `World` confronta id+generation prima di ogni operazione.

### 4.2 Component

```java
public interface Component {}
```

Nessun metodo. Dati puri, naming coerente col resto del progetto (`mCampo`, `fCampo`, `vCampo`).

### 4.3 ComponentStore\<T extends Component\>

Sparse-set per tipo:

- `int[] sparse` — indicizzato per `entity.id()`, valore = indice nel dense array o `-1`
- `T[] dense` + `int[] denseToEntity` — array paralleli, sempre compatti
- `add`/`remove`/`get`/`has` in O(1); `remove` fa swap-with-last per restare denso
- iterazione = scan diretto di `dense[]`, cache-friendly, nessun boxing oltre l'oggetto componente

### 4.4 World

Possiede:

- allocatore id entity (free-list + generation, riciclo slot)
- `Map<Class<? extends Component>, ComponentStore<?>>` — uno store per tipo, creato lazy al primo `addComponent`
- lista di `System` bucket per `Stage`

API principale:

```java
Entity createEntity();
void destroyEntity(Entity e);
<T extends Component> void addComponent(Entity e, T component);
<T extends Component> void removeComponent(Entity e, Class<T> type);
<T extends Component> T getComponent(Entity e, Class<T> type);
boolean hasComponent(Entity e, Class<? extends Component> type);
<A extends Component, B extends Component> View<A,B> view(Class<A> a, Class<B> b);
void registerSystem(System system);
void update(double fDeltaTime);   // esegue PRE_UPDATE→UPDATE→PHYSICS→POST_UPDATE
void render(double fAlpha);        // esegue solo Stage.RENDER
```

### 4.5 Stage e System

```java
public enum Stage { PRE_UPDATE, UPDATE, PHYSICS, POST_UPDATE, RENDER }

public interface System {
    Stage getStage();
    void update(World mWorld, double fDeltaTime);
}
```

Nessun dependency graph: dentro uno stage i system girano nell'ordine di `registerSystem()`.
`World.update(dt)` itera gli stage in ordine fisso, dentro ogni stage itera i system registrati.

### 4.6 View / Query

```java
world.view(TransformComponent.class, ShapeRenderComponent.class)
     .forEach((entity, transform, shape) -> { ... });
```

Implementazione: sceglie lo store più piccolo tra i tipi richiesti, itera il suo `dense[]`,
per ogni entity verifica `hasComponent` sugli altri store (O(1) su sparse-set). Iterator lazy,
nessuna lista materializzata.

Nota: query per componente ≠ query spaziale. `SpatialGridBroadphase` e affini restano
concetto separato, interno a `PhysicsWorld` — vedi 4.7.

### 4.7 PhysicsSystem (bridge)

Possiede un `PhysicsWorld` interno (non condiviso, non esposto). Tiene `Set<Entity> mKnownBodies`.

Ad ogni `update(world, dt)`:

1. Dirty-check scan: per ogni entity in `view(PhysicsBodyComponent.class)` non ancora in
   `mKnownBodies`, chiama `physicsWorld.addBody(component.mBody)` e la aggiunge al set.
   (Simmetrico per rimozione: entity in `mKnownBodies` non più presenti nella view →
   `physicsWorld.removeBody(...)`.)
2. `physicsWorld.step(dt)` — pipeline fisica invariata (forze, integrazione, broadphase,
   narrowphase, solver).
3. Per ogni entity con `PhysicsBodyComponent`+`TransformComponent`, sincronizza
   `transform.vPosition = body.getPosition()`, `transform.fRotation = body.getAngle()`.
   `RigidBody` resta source-of-truth per i corpi fisici; `TransformComponent` si allinea dopo.

### 4.8 RenderSystem (bridge)

Riceve `Renderer2D` dal costruttore (stesso pattern usato oggi in `PlayState`). Ad ogni
`update(world, alpha)` (chiamato da `World.render`, non da `World.update`):

- itera `view(TransformComponent.class, ShapeRenderComponent.class)`
- per ogni entity: `renderer.pushTransform()` → applica posizione/rotazione/scala dal
  `TransformComponent` → `setFillColor(shape.iColor)` → disegna in base a `shape.mShape.getType()`
  (`CIRCLE`→`fillCircle`, `POLYGON`/`AABB`→`fillPolygon`) → `renderer.popTransform()`

### 4.9 Integrazione PlayState

`PlayState` guadagna campo `mWorld: World`. In `onLoading()`: crea `World`, registra
`PhysicsSystem` e `RenderSystem`, crea 2-3 entity demo (es. il quadrato rotante attuale come
entity con `TransformComponent`+`ShapeRenderComponent`; almeno un'entity con anche
`PhysicsBodyComponent` per dimostrare il bridge fisica→transform in run reale).

`onUpdate(dt)` → `mWorld.update(dt)`.
`onRender(alpha)` → `mRenderer.begin(...)` → `mWorld.render(alpha)` → HUD disegnata come oggi
(fuori dal blocco World, in coordinate schermo) → `mRenderer.end()`.

---

## 5. Testing

Niente JUnit (CLAUDE.md: nessuna libreria esterna oltre JavaFX). Pattern coerente col progetto
(stile `BSPTest`, già rimosso ma riusabile come convenzione): `ecs/EcsTest.java` con metodi
`testXxx()` richiamati da `runAllTests()`, assert manuali
(`if (cond) throw new AssertionError(...)`).

Copertura minima:

- create/destroy entity + verifica generation su slot riciclato
- add/remove componente su `ComponentStore` (sparse-set integrità dopo swap-remove)
- `view()` su 2+ componenti, verifica intersezione corretta
- ordine di esecuzione stage nello scheduler
- `PhysicsSystem`: entity con `PhysicsBodyComponent` finisce in `PhysicsWorld`, transform si
  aggiorna dopo `step()`

Verifica finale: run reale JavaFX con `PlayState` riscritto (visivo, non automatizzato — come
da convenzione "test di rendering: visivo" in `CODING_STANDARDS.md`).

---

## 6. Rischi / punti aperti

- `PhysicsSystem` fa una scan O(n) su `view(PhysicsBodyComponent.class)` ogni `update()` per il
  dirty-check — accettabile a scala demo/piccola, da rivalutare nel benchmark broadphase
  pianificato come follow-up (sezione 2).
- Nessun limite dichiarato su generation overflow (`int` di `Entity.generation`) — non
  rilevante a questa scala, non gestito esplicitamente.
