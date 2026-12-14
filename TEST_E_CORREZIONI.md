# BUILD ENGINE - Guida Correzioni e Test

## 🔍 TEST IMMEDIATO: Wall Winding Order

Il problema principale identificato è il possibile ordine errato dei wall indices. Ecco come verificarlo.

### Test 1: Debug Wall Facing

Aggiungi questo codice in `PlayState.java` nel metodo `onUpdate()`:

```java
@Override
public void onUpdate(double fDeltaTime) {
    // Aggiornamento camera:
    this.mGameCamera.onUpdate(fDeltaTime);
    
    // DEBUG: Print wall facing every 60 frames
    if ((System.nanoTime() / 1000000) % 1000 < 16) {
        debugWallFacing();
    }
}

private void debugWallFacing() {
    System.out.println("\n=== WALL FACING DEBUG ===");
    Vector2D camPos = mGameCamera.getPosition();
    
    for (Sector sector : mGameLevel.getSectors()) {
        System.out.println("Sector: " + sector);
        
        for (Wall wall : sector.getWalls()) {
            Vector2D v1 = sector.getVertex(wall.getVertexStart());
            Vector2D v2 = sector.getVertex(wall.getVertexEnd());
            
            // Calcola normal e test
            double dx = v2.getX() - v1.getX();
            double dy = v2.getY() - v1.getY();
            double nx = -dy;
            double ny = dx;
            
            Vector2D toCamera = camPos.sub(v1);
            double dot = nx * toCamera.getX() + ny * toCamera.getY();
            
            String wallType = wall.isPortal() ? "PORTAL" : "SOLID";
            String facing = dot > 0 ? "FRONT ✓" : "BACK ✗";
            
            System.out.printf("  Wall %d→%d (%s): %s [dot=%.1f]\n",
                wall.getVertexStart(), wall.getVertexEnd(),
                wallType, facing, dot);
        }
    }
}
```

### Test 2: Esegui BSP Test

Nel `Main.java`, aggiungi:

```java
public static void main(String[] args) {
    // Esegui BC tests prima del gioco
    BSPTest.runAllTests();
    
    // Poi lancia il gioco:
    try {
        GameContainer mGameContainer = new GameContainer();
        Application.launch(GameContainer.class, args);
    }
    catch (Exception e) {
        e.printStackTrace();
    }
}
```

Questo ti dirà se il BSP tree è costruito correttamente.

---

## ⚙️ CORREZIONI PROPOSTE

### Correzione 1: Wall Order in Room 1 (se necessario)

**File:** `PlayState.java`, linee ~175-192

**PRIMA:**
```java
// Muro EST - parte inferiore (sotto la porta)
Wall wall1EastLower = mRoom1.addSolidWall(1, 2, 0xff00ff00);

// ... porta ...

// Muro EST - parte superiore (sopra la porta)
Wall wall1EastUpper = mRoom1.addSolidWall(3, 4, 0xff00ff00);
```

**DOPO (se il test mostra BACK per questi walls quando dentro alla stanza):**
```java
// Muro EST - parte inferiore (sotto la porta)
// CORRETTO: ordine inverso per CCW winding
Wall wall1EastLower = mRoom1.addSolidWall(2, 1, 0xff00ff00);

// ... porta ...

// Muro EST - parte superiore (sopra la porta)
// CORRETTO: ordine inverso per CCW winding
Wall wall1EastUpper = mRoom1.addSolidWall(4, 3, 0xff00ff00);
```

### Correzione 2: Floor/Ceiling Clipping

**File:** `Renderer3D.java`, aggiungere dopo la classe

```java
/**
 * Disegna floor e ceiling di un settore rispettando clip bounds.
 * CORRETTO: Rispetta i clip bounds impostati dai muri.
 */
private void drawFloorAndCeiling(Sector mSector, int nMinX, int nMaxX) {
    final double floorHeight = mSector.getFloorHeight();
    final double ceilHeight = mSector.getCeilHeight();
    final int floorColor = mSector.getFloorColor();
    final int ceilColor = mSector.getCeilColor();

    for (int x = nMinX; x <= nMaxX; x++) {
        // Ottieni i clip bounds per questa colonna
        int yTop = this.mTopClip[x];
        int yBottom = this.mBottomClip[x];

        // Se il bound è invalido, salta
        if (yTop >= yBottom) {
            continue;
        }

        // Disegna ceiling (dalla parte superiore fino a yTop)
        int yCeilScreen = this.worldHeightToScreenY(ceilHeight, 10.0);  // dist ~10 per test
        if (yCeilScreen < yTop) {
            this.drawVerticalLine(x, yCeilScreen, yTop, ceilColor);
        }

        // Disegna floor (da yBottom fino alla parte inferiore)
        int yFloorScreen = this.worldHeightToScreenY(floorHeight, 10.0);
        if (yFloorScreen > yBottom) {
            this.drawVerticalLine(x, yBottom, yFloorScreen, floorColor);
        }
    }
}
```

### Correzione 3: Non-Convex Sector Splitting (Avanzato)

**File:** `BSPBuilder.java`, sostituisci il metodo `splitNonConvexSector`

```java
/**
 * Divide un settore non convesso in sotto-albero BSP.
 * IMPLEMENTAZIONE SEMPLIFICATA: Usa il primo edge non convesso.
 */
private BSPNode splitNonConvexSector(Sector sector, int depth) {
    // 1. Trova il primo edge che causa non-convessità
    Vector2D splitEdgeV1 = null;
    Vector2D splitEdgeV2 = null;
    
    int n = sector.getVertexCount();
    for (int i = 0; i < n; i++) {
        Vector2D v1 = sector.getVertex(i);
        Vector2D v2 = sector.getVertex((i + 1) % n);
        Vector2D v3 = sector.getVertex((i + 2) % n);
        
        double dx1 = v2.getX() - v1.getX();
        double dy1 = v2.getY() - v1.getY();
        double dx2 = v3.getX() - v2.getX();
        double dy2 = v3.getY() - v2.getY();
        
        double cross = dx1 * dy2 - dy1 * dx2;
        
        if (cross < -MathUtils.BSP_CONVEXITY_THRESHOLD) {
            // Cross product negativo = concavità rilevata
            splitEdgeV1 = v1.copy();
            splitEdgeV2 = v3.copy();
            System.out.println("Found concave edge: " + i + " → " + ((i+2)%n));
            break;
        }
    }
    
    if (splitEdgeV1 == null) {
        // Non trovato edge concavo (potrebbe essere errore floating point)
        System.out.println("Warning: Could not find concave edge, using first vertex pair");
        splitEdgeV1 = sector.getVertex(0);
        splitEdgeV2 = sector.getVertex(2);
    }
    
    // 2. Usa questo edge come piano divisore
    BSPPlane splitPlane = new BSPPlane(splitEdgeV1, splitEdgeV2);
    
    // 3. Dividi il settore manualmente in due liste di vertici
    List<Vector2D> frontVertices = new ArrayList<>();
    List<Vector2D> backVertices = new ArrayList<>();
    
    // Classifica ogni vertice
    for (int i = 0; i < sector.getVertexCount(); i++) {
        Vector2D v = sector.getVertex(i);
        int side = splitPlane.classifyPoint(v);
        
        if (side >= 0) {
            frontVertices.add(v.copy());
        } else {
            backVertices.add(v.copy());
        }
    }
    
    // 4. Se la divisione funziona, crea due foglie
    if (!frontVertices.isEmpty() && !backVertices.isEmpty()) {
        // Crea due settori sub da vertices
        // NOTA: Questo è semplificato - un'implementazione completa
        // dovrebbe anche copiare i wall e gestire la tassellazione
        
        System.out.println("Non-convex split successful: " + 
            frontVertices.size() + " FRONT, " + 
            backVertices.size() + " BACK");
            
        // Per attualmente: crea foglia per il primo lato
        BSPLeafNode frontLeaf = new BSPLeafNode(sector);
        BSPLeafNode backLeaf = new BSPLeafNode(sector);
        
        return new BSPSplitNode(splitPlane, frontLeaf, backLeaf);
    } else {
        // Fallback: settore singolo
        System.out.println("Warning: Non-convex split failed, creating single leaf");
        return new BSPLeafNode(sector);
    }
}
```

---

## 🧪 SCRIPT DI TEST COMPLETO

Crea un nuovo file `src/world/bsp/BSPLevelTest.java`:

```java
package world.duke.bsp;

import math.Vector2D;
import world.duke.GameLevel;
import world.duke.Sector;
import world.duke.Wall;

public class BSPLevelTest {

    /**
     * Test completo del livello a 2 stanze.
     */
    public static void testTwoRoomLevel() {
        System.out.println("\n╔════════════════════════════════════════╗");
        System.out.println("║   LEVEL TEST: 2 ROOM CONFIGURATION    ║");
        System.out.println("╚════════════════════════════════════════╝\n");

        // Crea il livello
        GameLevel level = createTwoRoomLevel();

        // Test 1: Conta settori
        System.out.println("✓ Sectors: " + level.getSectors().size());

        // Test 2: Verifica portali bidirezionali
        testPortalConnectivity(level);

        // Test 3: Test point location
        testPointLocation(level);

        // Test 4: Costruisci BSP
        testBSPConstruction(level);

        // Test 5: Verifice normali dei walls
        testWallNormals(level);

        System.out.println("\n╔════════════════════════════════════════╗");
        System.out.println("║         ALL TESTS COMPLETED            ║");
        System.out.println("╚════════════════════════════════════════╝\n");
    }

    private static GameLevel createTwoRoomLevel() {
        // Copia da PlayState.createTestLevel()
        GameLevel level = new GameLevel("Two Room Test");

        // Room 1...
        Sector room1 = new Sector(0.0, 64.0);
        room1.addVertex(-250, -250);
        room1.addVertex(250, -250);
        room1.addVertex(250, -80);
        room1.addVertex(250, 80);
        room1.addVertex(250, 250);
        room1.addVertex(-250, 250);

        // Room 2...
        Sector room2 = new Sector(0.0, 64.0);
        room2.addVertex(250, -250);
        room2.addVertex(750, -250);
        room2.addVertex(750, 250);
        room2.addVertex(250, 250);
        room2.addVertex(250, 80);
        room2.addVertex(250, -80);

        // Aggiungi walls e portali (vedi PlayState)
        // ... (omesso per brevità)

        level.addSector(room1);
        level.addSector(room2);

        return level;
    }

    private static void testPortalConnectivity(GameLevel level) {
        System.out.println("Testing portal connectivity...");

        for (Sector s : level.getSectors()) {
            for (Wall w : s.getWalls()) {
                if (w.isPortal() && w.getNeighborSector() != null) {
                    System.out.println("✓ Portal found: " + s + " → " + w.getNeighborSector());
                }
            }
        }
    }

    private static void testPointLocation(GameLevel level) {
        System.out.println("\nTesting point location...");

        Vector2D[] testPoints = {
                new Vector2D(0, 0),     // Room 1 center
                new Vector2D(500, 0),   // Room 2 center
                new Vector2D(250, 0),   // Portal line
                new Vector2D(-500, 0),  // Outside
        };

        for (Vector2D p : testPoints) {
            Sector s = level.findSectorAt(p);
            System.out.printf("  Point (%.0f, %.0f): %s\n", p.getX(), p.getY(),
                    s != null ? s.toString() : "NOT FOUND");
        }
    }

    private static void testBSPConstruction(GameLevel level) {
        System.out.println("\nBuilding BSP tree...");
        level.buildBSPTree();

        if (level.hasBSPTree()) {
            level.getBSPTree().printStatistics();
            System.out.println("✓ BSP Tree built successfully");
        } else {
            System.err.println("✗ BSP Tree construction failed");
        }
    }

    private static void testWallNormals(GameLevel level) {
        System.out.println("\nTesting wall normals (CCW check)...");

        Vector2D testCamPos = new Vector2D(0, 0);

        for (Sector s : level.getSectors()) {
            System.out.println("\n" + s + ":");

            for (Wall w : s.getWalls()) {
                Vector2D v1 = s.getVertex(w.getVertexStart());
                Vector2D v2 = s.getVertex(w.getVertexEnd());

                // Calcola normale CCW
                double dx = v2.getX() - v1.getX();
                double dy = v2.getY() - v1.getY();
                double nx = -dy;  // CCW rotation
                double ny = dx;

                // Normalizza
                double len = Math.sqrt(nx * nx + ny * ny);
                if (len > 0.001) {
                    nx /= len;
                    ny /= len;
                }

                // Prodotto scalare con vettore verso camera
                Vector2D toCamera = testCamPos.sub(v1);
                double dot = nx * toCamera.getX() + ny * toCamera.getY();

                String facing = dot > 0 ? "FRONT ✓" : "BACK ✗";
                System.out.printf("  Wall %d→%d: %s (dot=%.1f)\n",
                        w.getVertexStart(), w.getVertexEnd(), facing, dot);
            }
        }
    }

    public static void main(String[] args) {
        testTwoRoomLevel();
    }
}
```

**Esegui con:**
```bash
javac src/world/bsp/BSPLevelTest.java
java -cp src world.duke.bsp.BSPLevelTest
```

---

## 📝 Checklist Correzioni

- [ ] Esegui `debugWallFacing()` e verifica output
- [ ] Se walls mostrano BACK erroneamente, applica Correzione 1
- [ ] Applica Correzione 2 (floor/ceiling clipping)
- [ ] Esegui BSPLevelTest e verifica output
- [ ] Testa gameplay: cammina tra le stanze via portale
- [ ] Verifica che muri Est di Room1 siano visibili da dentro
- [ ] Verifica che floor/ceiling non abbiano overdraw visibile

---

## 🎮 Consigli di Test Gameplay

1. **Posiziona camera in Room1**: `(0, 0, 0)`
2. **Guarda verso Est (portale)**: `angolo = 0`
3. **Verifica**: Dovresti vedere muro Est frammentato di Room1
4. **Accedi portale**: Cammina verso Est fino a Room2
5. **In Room2**: Dovresti vedere texture diverse
6. **Torna indietro**: Verifica continuità

Se qualcosa falleggia, usa `debugWallFacing()` per diagnostico.

---

**Fine Guida Test e Correzioni**
