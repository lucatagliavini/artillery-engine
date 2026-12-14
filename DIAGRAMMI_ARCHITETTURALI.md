# Diagrammi Architetturali - Build Engine

## 1. Struttura BSP Tree per il Livello 2-Stanze

### 1.1 Albero BinarioStructure

```
                    ┌─── ROOT ───┐
                    │ BSPSplitNode│
                    │ plane: V(250,Δy)
                    └─────┬──────┘
                         /  \
                    BACK /    \ FRONT
                        /      \
                ┌──────────┐  ┌──────────┐
                │ BACK     │  │ FRONT    │
                │ LEAF     │  │ LEAF     │
                │ Room 1   │  │ Room 2   │
                └──────────┘  └──────────┘
```

**Spiegazione:**
- ROOT: Piano verticale a x=250 (confine tra stanze)
- BACK: Tutto con x < 250 → Room 1
- FRONT: Tutto con x > 250 → Room 2

### 1.2 Traversal Back-to-Front

**Scenario: Camera in Room1 (x=0)**

```
Camera position: (0, 0)
testPoint(camera) su plane x=250:
  → test = a*0 + b*0 + c = c = -(250*a + 0*b)
  → result < 0 → BACK (camera sul lato negativo)

traverseOrder:
  1. FRONT first (Room 2, più lontano)
  2. BACK second (Room 1, più vicino)
  
Risultato: Renderizza Room2 prima, poi Room1
→ ✅ Corretto per painter's algorithm!
```

**Scenario: Camera in Room2 (x=500)**

```
Camera position: (500, 0)
testPoint(camera) su plane x=250:
  → test = a*500 + b*0 + c > 0 → FRONT

traverseOrder:
  1. BACK first (Room 1, più lontano)
  2. FRONT second (Room 2, più vicino)
  
Risultato: Renderizza Room1 prima, poi Room2
→ ✅ Corretto per painter's algorithm!
```

---

## 2. Struttura Geometrica del Livello

### 2.1 Vista Top-Down

```
        Y
        ↑
    250 +─────────────────────────────────────+
        │ ROOM1       PORTAL        ROOM2     │
        │  ╔════════════════════════╗         │
        │  ║                        ║         │
        │  ║ (-250,250)        (250,250)     │
        │  ║      ╔═══════════╗    ║         │
        │ 80 ║      ║ DOOR    ║    ║      ║  +80
        │  ║      ║         ║    ║         │
        │  0 ║─────╫─────────╫────║─────────+ 0  ← Asse X camera
        │  ║      ║         ║    ║         │
        │-80 ║      ║ DOOR   ║    ║      ║ -80
        │  ║      ╚═══════╗═╝    ║         │
        │  ║ (-250,-250)      (250,-250)    │
        │  ╚════════════════════════════════╝
     -250 +─────────────────────────────────────+
        │         (750,-250)
        +────────────────────────────────────────────────────→ X
       -250    0    250                  500   750
```

### 2.2 Wall Order Detail (CCW)

**Room 1 - Walls:**
```
Vertex layout:
  (5)─────────────(4)
   │             │
   │ ROOM 1      │
   │             │
   │    (0,0)    │
   │             │
  (0)─────────────(1)
     (-250,-250) (250,-250)

Wall ordem (CCW):
  0: (0)→(1) South [✓ bottom edge, left-to-right]
  1: (1)→(2) East-lower [↑ upward, left side of door]
  2: PORTAL (2)→(3)
  3: (3)→(4) East-upper [↑ upward, right side of door]
  4: (4)→(5) North [✓ top edge, right-to-left] 
  5: (5)→(0) West [✓ left edge, top-to-bottom]

Status:
  ✓ Walls 0,4,5 definitely correct (edges)
  ⚠️ Walls 1,3 need to be VERIFIED (door area)
```

---

## 3. Pipeline di Rendering Dettagliato

### 3.1 Flusso Dati

```
GameLevel
  ├─ BSPTree
  │  ├─ root: BSPSplitNode (plane to split rooms)
  │  └─ Leaf nodes with sectors
  │
  └─ Sectors[]
     ├─ Room1
     │  ├─ vertices[] (6 vertici)
     │  ├─ walls[] (6 walls)
     │  └─ floor/ceil heights
     │
     └─ Room2
        ├─ vertices[] (6 vertici)
        ├─ walls[] (6 walls)
        └─ floor/ceil heights
        
                ↓
        
    Renderer3D.onRender()
        ↓
    getVisibleLeaves() [via BSP back-to-front]
        ↓
    for each leaf in order:
        ├─ onRenderLeaf()
        │  ├─ for each wall:
        │  │  ├─ Backface cull
        │  │  ├─ Transform to camera space
        │  │  ├─ Clip to near/far plane
        │  │  ├─ Project to screen
        │  │  └─ drawWall()
        │  │     ├─ if SOLID: drawWallSolid()
        │  │     └─ if PORTAL: drawWallPortalBSP()
        │  │
        │  └─ drawFloorAndCeiling()
        │
        └─ next leaf
```

### 3.2 Rendering Colone Muri

```
Per ogni wall visibile da sinistra a destra:

                X-Screen
                   ↓
        ┌──────────────────┐
      0 │ ░░░░░░░░░░░░░░░░│ Sky (top clip)
        │ ░░░░░░░░░░░░░░░░│
        │ ┌─ Ceiling ───────┐
    Y   │ │  (drawn here)  │
        │ │                │
   100  │ ├─ Wall ─ ┐ │ (textured scanlines)
        │ │         │ │               ↓
        │ │   Portale? │  ↓ (draw portal edges if tall diff)
        │ │         │ │
    200 │ ├─ Floor ──┤ │  (drawn up to bottom clip)
        │ │          │ │
        │ └──────────────┘
        │ ░░░░░░░░░░░░░░░░│ Below (bottom clip)
      H │ ░░░░░░░░░░░░░░░░│
        └──────────────────┘

mTopClip[x] = y minimo disponibile (clipping superiore)
mBottomClip[x] = y massimo disponibile (clipping inferiore)

Clipping: Nessun pixel viene disegnato sopra mTopClip o sotto mBottomClip
→ ✅ Painter's algorithm: prima disegna lontano, poi vicino
→ No overdraw invisibile grazie al clipping!
```

---

## 4. Sequenza di Rendering Esempio

**Setup:**
- Camera in Room1 at (0, 0), guardando Est (verso Room2)
- FOV: 90°, viewport: 800x600

**Step 1: BSP Traversal**
```
getVisibleLeaves(camera):
  testPoint(0, 0) on plane x=250:
    → result < 0 (BACK)
  
  Traversal order:
    1. traverseFRNT(node.front) → Room2 leaf
    2. traverseBACK(node.back) → Room1 leaf
    
  Result: [Room2_leaf, Room1_leaf]
```

**Step 2: Render Room2 (first = farthest)**
```
renderLeaf(Room2):
  for wall in Room2.walls:
    
    Wall: (250,-250)→(250,750)  [Est side, right edge]
      ├─ Backface cull: edge=(0,500), toCamera=(-250,-250)
      │  cross = 0*(-250) - 500*(-250) = 125000 > 0 ✓ FRONT
      │
      ├─ Camera-space transform: rotate/translate
      ├─ Clip: NEAR/FAR plane check
      ├─ Project: stereo point projection
      └─ drawWallSolid(): trace scanlines
      
    ... (altri walls)
    
  renderFloorAndCeiling(): disegna floor pattern
```

**Step 3: Render Room1 (second = nearest)**
```
renderLeaf(Room1):
  for wall in Room1.walls:
    
    Wall: (250,-80)→(250,80)  [East-lower, sotto porta]
      ├─ Backface cull: edge=(0,160), toCamera=(250,-80)
      │  cross = 0*(250) - 160*(-80)? 
      │  = -160 < 0 ✗ BACKFACE? ← PROBLEMA SE QUI!
      │
      ├─ (Skipped se backface)
      
    Wall: PORTAL (250,-80)→(250,80)
      ├─ Backface cull: come sopra
      ├─ drawWallPortalBSP(): 
      │  ├─ room1.ceil (64) vs room2.ceil (64): no upper wall
      │  ├─ room1.floor (0) vs room2.floor (0): no lower wall
      │  → Porta completamente aperta (no draw)
      
    ... (altri walls)
```

**Step 4: Output**
```
Frame buffer contiene:
  1. Room2 walls (scena lontana)
  2. Room1 walls rendered on top (scena vicina)
  3. Portale trasparente (no walls se stesse altezze)
  
Risultato: ✅ Rendering corretto con prospettiva!
```

---

## 5. Diagramma Errors Potenziali

### 5.1 Backface Culling Error

```
Se wall 1→2 in Room1 ha ordine sbagliato:

CURRENT (possibly wrong):           CORRECT:
  (1,2): (250,-250)→(250,-80)        (2,1): (250,-80)→(250,-250)
  edge = (0, 170)                    edge = (0, -170)
  normal = (-1, 0)                   normal = (1, 0)
  
  camera = (0,0)                     camera = (0,0)
  toCamera = (-250, -250)            toCamera = (-250, -250)
  dot(normal, toCamera):             dot(normal, toCamera):
    (-1)*(-250) + 0*(-250) = 250      1*(-250) + 0*(-250) = -250
    ✓ Positive → FRONT               ✗ Negative → BACK???
    
  Risultato: Wall appare se visto         Risultato: Wall hidden!
             da dentro Room1 ✗            ↓ PROBLEMA se questo è corretto
```

### 5.2 Floor/Ceiling Clipping Error

```
CURRENT (possible bug):
  drawFloorAndCeiling() disegna SEMPRE
  da y=0 a y=screenHeight
  
  Con clip bounds mTopClip, mBottomClip impostati da muri:
    ┌──────────────────┐
    │ sky (overdraw)   │ ← mTopClip[x] = 100
    ├──────────────────┤
    │ wall (correct)   │
    ├──────────────────┤
    │ floor drawn here │ ← In cima a clip (overdraw?)
    │ (hidden by wall) │
    └──────────────────┘

CORRECTED:
  drawFloorAndCeiling() respecta clip bounds
    ┌──────────────────┐
    │ sky              │
    ├──────────────────┤
    │ wall             │
    ├──────────────────┤
    │ floor (only here)│ ← mBottomClip[x] = 300
    └──────────────────┘
```

---

## 6. Mappa di Debug Visivo

Aggiungi questo visual debug al renderer:

```java
private void drawDebugVisualization(GameLevel level) {
    // Draw BSP plane (X line) in world space
    // Draw sector boundaries
    // Draw clip bounds as overlay
    // Draw wall normals as arrows
    
    // In camera space (screen overlay):
    drawText(10, 10, "Room: " + mLastValidSector);
    drawText(10, 30, "Camera: " + mGameCamera.getPosition());
    drawText(10, 50, "Top clip range: " + mTopClip[0] + "-" + mTopClip[mTexture.getWidth()-1]);
}
```

---

## 7. Checklist di Verifica Visiva

Quando debughi il rendering, verifica:

- [ ] Muri Est di Room1 visibili quando guardi verso Est?
- [ ] Portale visibile (no muri portale, solo frame)?
- [ ] Quando accedi Room2, texture cambiano?
- [ ] Floor pattern è continuo o ha artefatti?
- [ ] Ceiling è visibile quando guardi verso l'alto?
- [ ] Nessun flickering o clipping strano?
- [ ] Movimento camera smooth o glitchy?

---

**Fine Diagrammi Architetturali**
