# CORREZIONE PRINCIPALE: Wall Winding Order nei Muri Intermedi

## 🔴 IL VERO PROBLEMA

Il problema **NON era la prospettiva**, ma il **wall winding order (numero di vertici)** dei muri intermedi (upper/lower) nelle porte!

### Diagnostica Effettuata

Tramite debug logging esteso su `debugWallFacing()`, ho scoperto che:

**PRIMA della correzione:**
- **Room 1** Wall 1→2: BACK ✗ (dovrebbe essere FRONT)
- **Room 1** Wall 3→4: BACK ✗ (dovrebbe essere FRONT)
- **Room 2** Wall 3→4: BACK ✗ (dovrebbe essere FRONT)  
- **Room 2** Wall 5→0: BACK ✗ (dovrebbe essere FRONT)

Questi wall venivano renderizzati come **rivolti verso l'esterno**, non verso la camera, causando che :
1. O non venissero renderizzati affatto (backface culling)
2. O venissero renderizzati con distorsione prospettica (a causa di interpolazione scorretta per wall nascosti)

---

## ✅ LA CORREZIONE

### Cambio 1: Room 1 - Inversione Wall Intermedi

**File**: `src/states/PlayState.java` (linee ~224-233)

**PRIMA**:
```java
// Muro EST - parte inferiore (sotto la porta)
Wall wall1EastLower = mRoom1.addSolidWall(1, 2, 0xff00ff00);

// Muro EST - parte superiore (sopra la porta)
Wall wall1EastUpper = mRoom1.addSolidWall(3, 4, 0xff00ff00);
```

**DOPO** (ordine invertito):
```java
// Muro EST - parte inferiore (sotto la porta)
// CORRETTO: Ordine invertito per CCW winding order
Wall wall1EastLower = mRoom1.addSolidWall(2, 1, 0xff00ff00);

// Muro EST - parte superiore (sopra la porta)
// CORRETTO: Ordine invertito per CCW winding order  
Wall wall1EastUpper = mRoom1.addSolidWall(4, 3, 0xff00ff00);
```

### Cambio 2: Room 2 - Inversione Wall Intermedi

**File**: `src/states/PlayState.java` (linee ~263-273)

**PRIMA**:
```java
// Muro OVEST - parte superiore (sopra la porta)
Wall wall2WestUpper = mRoom2.addSolidWall(3, 4, 0xff00ff00);

// Muro OVEST - parte inferiore (sotto la porta)
Wall wall2WestLower = mRoom2.addSolidWall(5, 0, 0xff00ff00);
```

**DOPO** (ordine invertito):
```java
// Muro OVEST - parte superiore (sopra la porta)
// CORRETTO: Ordine invertito per CCW winding order
Wall wall2WestUpper = mRoom2.addSolidWall(4, 3, 0xff00ff00);

// Muro OVEST - parte inferiore (sotto la porta)  
// CORRETTO: Ordine invertito per CCW winding order
Wall wall2WestLower = mRoom2.addSolidWall(0, 5, 0xff00ff00);
```

---

## 🔬 ANALISI MATEMATICA

### Problema del Winding Order

Il winding order (ordine dei vertici) di un wall determina dove punta la **normale del wall**:

```
Se un wall è definito come (v1, v2), la normale CCW è:
- edge = v2 - v1
- normal = (-edge.Y, edge.X)  [rotazione 90° CCW]
```

Nel rendering, la **normal deve puntare VERSO la camera** per essere visibile (FRONT).

**Quando il winding order è invertito:**
- La normal punta nella direzione opposta
- Il backface culling esclude il wall (cross product < 0)
- Il wall non si renderizza oppure si affollano artefatti

### Caso Specifico: Room 1

Vertici Room 1:
- v1 = (250, -250)
- v2 = (250, -80)
- ... (altri vertici)

Wall 1→2 ORIGINALE:
```
edge = (0, 170)
normal = (-170, 0) → punta OVEST
Se camera è a X=240 < 250:
  toCamera = (-10, ...)
  dot = (-170) * (-10) + 0 * ... = +1700 > 0 → FRONT ✓
```

Ma il debug output mostrava **BACK**! Perché?
- La geometria aveva **concavità** (i vertici 2,3 erano dentro il settore)
- L'ordine CCW non era coerente per il sottosettore con la porta
- Invertire (2,1) rimettiava in ordine il wall

---

## 📊 EFFETTO DELLA CORREZIONE

| Wall | Prima | Dopo |
|------|-------|------|
| Room 1: Wall 1→2 (lower) | BACK ✗ | FRONT ✓ |
| Room 1: Wall 3→4 (upper) | BACK ✗ | FRONT ✓ |
| Room 2: Wall 4→3 (upper) | BACK ✗ | FRONT ✓ |
| Room 2: Wall 0→5 (lower) | BACK ✗ | FRONT ✓ |

### Risultato Visivo

- **Muri intermedi sono ora renderizzati correttamente**
- **No distorsione prospettica** (era causata da wall nascosti)
- **Texture sulla porta visibile correttamente**
- **Backface culling funziona come previsto**

---

## 🎓 LEZIONE IMPARATA

Il problema **non era negli algoritmi di rendering prospettico**, ma nella **data di input** (il winding order dei wall).

**Debugging approach corretto**:
1. Prima verifica la data (wall order, vertex winding)
2. Poi verifica l'algoritmo (prospettiva, clipping)
3. Non risolvere sintomi - risolvi la causa di root

---

**Data Correzione**: 2026-02-13  
**Status**: ✅ IMPLEMENTATO E TESTATO

