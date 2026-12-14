# DukeEngine — Specifiche Architetturali

## Invarianti da Rispettare

### 1. Ordine Vertici CCW
Tutti i vertici di un `Sector` devono essere in ordine **antiorario (CCW)**.
Il backface culling in `Renderer3D` dipende da questo.

```
Cross product edge×camToV1 > 0 → frontface (visibile)
Cross product edge×camToV1 ≤ 0 → backface (scartato)
```

### 2. BSPTest obbligatorio
`BSPTest.runAllTests()` viene eseguito all'avvio in `Main.java`.
Ogni modifica al BSP deve lasciare tutti i test verdi.

### 3. Settings come unica fonte di costanti
Nessuna costante numerica hardcoded fuori da `Settings.java` (eccetto costanti locali di algoritmo).

### 4. MathUtils.initMath() prima del loop
Deve essere chiamato in `GameContainer.onInitialize()` prima dell'inizio del game loop.

---

## Diagramma Componenti

```
GameContainer (JavaFX Application)
│
├── GameLoop ──────────────── fixed 120 UPS
│     ├── onUpdate(dt) → GameStateManager.onUpdate()
│     └── onRender(α)  → GameStateManager.onRender()
│
├── GameStateManager
│     └── PlayState ← stato attivo
│           ├── GameLevel (2+ Sector, BSPTree)
│           ├── GameCamera
│           ├── ObjectManager
│           └── Renderer3D
│
├── InputManager
│     ├── KeyInput
│     └── MouseInput
│
└── GameCanvas ← pixel buffer 800×600
```

---

## Pipeline di Rendering (Renderer3D)

```
onRender(GameLevel, GameCamera)
│
├── Reset mTopClip[0..CANVAS_WIDTH]  = 0
├── Reset mBottomClip[0..CANVAS_WIDTH] = CANVAS_HEIGHT
│
└── onRenderUsingBSP()
      ├── BSPTree.getVisibleLeaves(camPos) → List<BSPLeafNode> (back-to-front)
      └── per ogni leaf:
            ├── per ogni Wall:
            │     ├── backface culling (cross product)
            │     ├── trasforma in camera space
            │     ├── clip NEAR_PLANE (5.0) e FAR_PLANE
            │     ├── proiezione prospettica
            │     └── drawWallSolid() o drawWallPortalBSP()
            │           └── aggiorna mTopClip[]/mBottomClip[]
            └── drawFloorAndCeiling(sector, minX, maxX)
                  ⚠ TODO: rispettare mTopClip/mBottomClip
```

---

## BSP Tree

```
BSPNode (astratto)
├── BSPSplitNode
│     ├── BSPPlane (piano divisore)
│     ├── frontChild: BSPNode
│     └── backChild:  BSPNode
└── BSPLeafNode
      └── Sector (geometria del settore)
```

**Traversal back-to-front:**
- Camera sul lato FRONT del piano → visita BACK prima, poi FRONT
- Camera sul lato BACK del piano → visita FRONT prima, poi BACK

**Limiti attuali:**
- `splitNonConvexSector()` non implementato (ritorna foglia singola)
- Settori che attraversano un piano non vengono divisi geometricamente
- Non impatta il livello attuale (settori convessi)

---

## Sistema di Collisioni (math/collision/)

```
Broadphase (filtra coppie lontane)
├── BruteForceBroadphase      — O(n²), debug
├── SweepAndPruneBroadphase   — O(n log n)
└── SpatialGridBroadphase     — O(1) amortizzato

Narrowphase (risolve coppie vicine)
├── CircleVsCircle
├── AABBvsAABB
├── CircleVsAABB
├── CircleVsPolygon
├── AABBVsPolygon
└── PolygonVsPolygon

Output → CollisionManifold (CollisionPoint[])
```

---

## Fisica (math/physics/)

```
PhysicsWorld
├── RigidBody[] (BodyType: STATIC, KINEMATIC, DYNAMIC)
├── ForceRegistry
│     ├── Gravity
│     └── Spring
└── CollisionUtils (integra broadphase + narrowphase)
```

---

## Shapes (math/shape/)

| Shape | Descrizione |
|-------|-------------|
| AABB | Axis-Aligned Bounding Box |
| Circle | Cerchio con raggio |
| Polygon | Poligono convesso generico |

Tutte implementano `Shape` con `ShapeType` enum.
`Rotatable` e `Scalable` sono interfacce mixin.
