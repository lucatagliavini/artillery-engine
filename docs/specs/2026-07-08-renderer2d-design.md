# Renderer2D — Spec di Design

**Data:** 2026-07-08  
**Progetto:** DukeEngine  
**Stato:** Approvato — in attesa di implementazione

---

## 1. Obiettivo

Introdurre un renderer 2D immediate-mode che usa `GraphicsContext` di JavaFX come backend.
Sostituisce il pipeline basato su pixel buffer (`Renderer3D`, `RendererPseudo3D`) per tutti gli usi 2D:
HUD/UI overlay, game state 2D puri (menu, editor), debug overlay.

Il renderer 3D BSP (`Renderer3D`) è **deprecato** e non sarà esteso.

---

## 2. Scope

### Incluso

- Classe `Renderer2D` — API immediate-mode per tutte le primitive 2D
- Classe `Camera2D` — camera mondo 2D (posizione, zoom, rotazione)
- Getter `GameCanvas.getGraphicsContext()` — espone `GraphicsContext` all'esterno
- Cache lazy `Texture → WritableImage` interna a `Renderer2D`
- Annotazioni `@Deprecated` su classi 3D non più usate

### Escluso (YAGNI)

- Z-ordering / named render layers
- Particle systems
- Sprite animation
- Batch renderer
- 9-slice / NinePatch
- Asset manager centralizzato

---

## 3. Struttura Package

```
src/
└── graphics/
    └── renderer2d/
        ├── Renderer2D.java     ← renderer principale
        └── Camera2D.java       ← camera mondo 2D
```

Classi esistenti toccate:

| File | Modifica |
|------|----------|
| `core/GameCanvas.java` | Aggiunto `getGraphicsContext()` |
| `graphics/Renderer3D.java` | Annotazione `@Deprecated` |
| `graphics/renderer/RendererPseudo3D.java` | Annotazione `@Deprecated` |
| `graphics/renderer/GameManager.java` | Annotazione `@Deprecated` |
| `graphics/renderer/SimpleGameManager.java` | Annotazione `@Deprecated` |

`Texture.java` rimane invariata — ancora usata per asset loading e sampling.

---

## 4. `Camera2D`

### Responsabilità

Rappresenta una camera mondo 2D. Calcola la trasformazione da world space a screen space
e la applica al `GraphicsContext`.

### Campi

```java
package graphics.renderer2d;

public class Camera2D {
    protected Vector2D vPosition;   // centro del mondo inquadrato (pixel mondo)
    protected double   fZoom;       // fattore di scala (1.0 = nessuno zoom)
    protected double   fAngle;      // rotazione in radianti
}
```

### API pubblica

```java
// Costruttori
Camera2D()                                  // posizione (0,0), zoom 1.0, angolo 0.0
Camera2D(double x, double y)
Camera2D(double x, double y, double zoom)

// Proprietà
void   setPosition(double x, double y)
void   setZoom(double zoom)                 // zoom > 0, clamp a MIN_ZOOM = 0.01
void   setAngle(double angleRadians)
void   translate(double dx, double dy)      // muove la camera nel mondo
void   zoom(double factor)                  // moltiplica fZoom per factor

Vector2D getPosition()
double   getZoom()
double   getAngle()

// Trasformazione
void applyTransform(GraphicsContext gc, double viewportW, double viewportH)
```

### Algoritmo `applyTransform`

```
1. gc.translate(viewportW / 2,  viewportH / 2)   → centro schermo = origine
2. gc.scale(fZoom, fZoom)
3. gc.rotate(Math.toDegrees(fAngle))              → GC usa gradi
4. gc.translate(-vPosition.x, -vPosition.y)       → sposta mondo
```

---

## 5. `Renderer2D`

### Responsabilità

API immediate-mode per disegnare su un `GraphicsContext`. Gestisce:
- clear del frame
- transform stack (incluso camera)
- stato colore / font / alpha
- tutte le primitive di disegno
- cache lazy da `Texture` a `WritableImage`

### Costruttore

```java
public Renderer2D(GraphicsContext gc)
```

Riceve il GC da `GameCanvas.getGraphicsContext()`. Non alloca pixel buffer.

### Stato interno

| Campo | Tipo | Default |
|-------|------|---------|
| `mGC` | `GraphicsContext` | dal costruttore |
| `mFillColor` | `Color` | `Color.WHITE` |
| `mStrokeColor` | `Color` | `Color.WHITE` |
| `mStrokeWidth` | `double` | `1.0` |
| `mFont` | `Font` | `Font.getDefault()` |
| `nSaveDepth` | `int` | `0` |
| `mTextureCache` | `IdentityHashMap<Texture, WritableImage>` | vuota |

`mFillColor` e `mStrokeColor` sono `javafx.scene.paint.Color` costruiti da ARGB int.  
Il campo `nSaveDepth` conta i `GC.save()` aperti — usato per assertion in `end()`.

### Lifecycle

```java
void begin(int argbBackground)
```
- `GC.clearRect(0, 0, canvasW, canvasH)`
- `GC.setFill(Color da argbBackground)` + `GC.fillRect(...)`
- `nSaveDepth` deve essere 0 all'ingresso (assertion)

```java
void end()
```
- Assertion: `nSaveDepth == 0` — tutti i push/pop bilanciati

---

### Transform Stack

```java
void pushTransform()        // GC.save() + nSaveDepth++
void popTransform()         // GC.restore() + nSaveDepth--
void pushCamera(Camera2D c) // GC.save() + camera.applyTransform() + nSaveDepth++
void popCamera()            // alias di popTransform()

void translate(double dx, double dy)
void scale(double sx, double sy)
void rotate(double angleRadians)    // converte in gradi internamente
```

`pushCamera` e `popCamera` sono alias semantici di `pushTransform`/`popTransform`:
la distinzione è solo leggibilità nel codice chiamante.

---

### Stato Colore e Stile

```java
void setFillColor(int argb)       // 0xAARRGGBB → Color
void setStrokeColor(int argb)     // 0xAARRGGBB → Color
void setStrokeWidth(double w)     // w > 0
void setAlpha(double alpha)       // [0.0 .. 1.0] → GC.setGlobalAlpha()
void setBlendMode(javafx.scene.effect.BlendMode mode)
```

Conversione ARGB int → Color (helper privato statico):
```java
private static Color colorFromARGB(int argb) {
    double a = ((argb >> 24) & 0xFF) / 255.0;
    double r = ((argb >> 16) & 0xFF) / 255.0;
    double g = ((argb >>  8) & 0xFF) / 255.0;
    double b = ((argb      ) & 0xFF) / 255.0;
    return new Color(r, g, b, a);
}
```

Ogni `setFillColor()` crea un `Color` e chiama `GC.setFill()` immediatamente.
Nessun lazy update — il GC è l'unica fonte di verità per lo stato.

---

### Primitive Geometriche

```java
// Rettangoli
void fillRect(double x, double y, double w, double h)
void strokeRect(double x, double y, double w, double h)
void fillRoundRect(double x, double y, double w, double h, double arcW, double arcH)
void strokeRoundRect(double x, double y, double w, double h, double arcW, double arcH)

// Cerchi / Ellissi
void fillCircle(double cx, double cy, double r)
void strokeCircle(double cx, double cy, double r)
void fillOval(double x, double y, double w, double h)
void strokeOval(double x, double y, double w, double h)

// Linee
void drawLine(double x1, double y1, double x2, double y2)
void drawPolyline(double[] xs, double[] ys)

// Poligoni
void fillPolygon(double[] xs, double[] ys)
void strokePolygon(double[] xs, double[] ys)
```

`fillCircle(cx, cy, r)` → `GC.fillOval(cx - r, cy - r, r*2, r*2)` internamente.

---

### Testo

```java
void setFont(String family, double size)
void setFont(javafx.scene.text.Font font)    // override diretto
void setTextAlign(javafx.scene.text.TextAlignment align)
void setTextBaseline(javafx.geometry.VPos baseline)

void drawText(String text, double x, double y)
void drawTextCentered(String text, double cx, double cy)
```

`drawTextCentered` usa `GC.getFont()` + `Text` node per misurare bounds,
poi offset x e y prima di chiamare `GC.fillText()`.

---

### Texture e Sprite

```java
void drawTexture(Texture tex, double x, double y)
void drawTexture(Texture tex, double x, double y, double w, double h)
void drawTextureRegion(
    Texture tex,
    double srcX, double srcY, double srcW, double srcH,
    double dstX, double dstY, double dstW, double dstH
)
```

**Cache lazy:**

```
mTextureCache: IdentityHashMap<Texture, WritableImage>

drawTexture(tex, ...):
  img = mTextureCache.get(tex)
  if (img == null):
    img = new WritableImage(tex.getWidth(), tex.getHeight())
    img.getPixelWriter().setPixels(0, 0, w, h,
        PixelFormat.getIntArgbPreInstance(),
        tex.getPixels(), 0, tex.getWidth())
    mTextureCache.put(tex, img)
  GC.drawImage(img, ...)
```

I `Texture` di asset non vengono modificati a runtime → il cache hit è garantito
da ogni frame successivo al primo. Se una `Texture` viene generata proceduralmente
e aggiornata, il chiamante deve invocare `renderer.invalidateTexture(tex)` per forzare
la rigenerazione.

```java
void invalidateTexture(Texture tex)   // rimuove da mTextureCache
void clearTextureCache()              // svuota tutta la cache
```

---

## 6. Integrazione con GameCanvas e GameContainer

### `GameCanvas` — modifiche necessarie

**Aggiunta getter:**
```java
public GraphicsContext getGraphicsContext() {
    return this.mGC;
}
```

**`onRender()` deve essere svuotata** — attualmente chiama `GC.drawImage(mWritableImage, ...)`
che scriverebbe il pixel buffer vuoto/nero sopra tutto ciò che `Renderer2D` ha disegnato.
Con il pixel buffer deprecato, `onRender()` diventa:
```java
public void onRender() {
    // Pixel buffer deprecato — Renderer2D.begin() gestisce il clear del frame.
    // Il GC riceve le chiamate di disegno direttamente dai GameState.
}
```

`clearCanvas()` (che chiama `Texture.clear()`) diventa anch'essa no-op di fatto:
non causa danni poiché la Texture non viene più visualizzata, ma può essere lasciata
per non rompere la compilazione.

### `GameState` — cambio firma `onRender`

La firma attuale `onRender(Texture mTexture, double fAlpha)` passa la Texture
come target di disegno — pattern del pixel buffer. Con `Renderer2D` il target
non è più la Texture ma il `GraphicsContext`.

**Nuova firma:**
```java
public abstract void onRender(double fAlpha);
```

Il campo `mTexture` in `GameState` diventa inutilizzato e può essere rimosso.
`GameStateManager` deve essere aggiornato per chiamare `state.onRender(fAlpha)`
senza il parametro Texture.

### `GameContainer.onRender()` — semplificazione

```java
// PRIMA (con pixel buffer):
public void onRender(double fAlpha) {
    this.mGameCanvas.clearCanvas();
    this.mGameStateManager.onRender(fAlpha);
    this.mGameCanvas.onRender();   // ← flushed pixel buffer al GC
}

// DOPO (con Renderer2D):
public void onRender(double fAlpha) {
    this.mGameStateManager.onRender(fAlpha);
    // Renderer2D.begin()/end() gestisce clear e draw internamente
}
```

### Pattern d'uso in `PlayState`

`GameState` espone già `mGameCanvas` (assegnato in `setGameContainer()`).
`Renderer2D` viene creato in `onLoading()` usando questo campo:

```java
// onLoading():
this.mRenderer = new Renderer2D(this.mGameCanvas.getGraphicsContext());
this.mCamera = new Camera2D(0, 0, 1.0);

// onRender(double fAlpha):
mRenderer.begin(0xFF1A1A2E);

  mRenderer.pushCamera(mCamera);
    // disegna mondo
    mRenderer.setFillColor(0xFF00FF00);
    mRenderer.fillCircle(player.x, player.y, 16);
  mRenderer.popCamera();

  // HUD (coordinate schermo)
  mRenderer.setFillColor(0xFFFFFFFF);
  mRenderer.setFont("Arial", 14);
  mRenderer.drawText("SCORE: " + mScore, 16, 24);

mRenderer.end();
```

---

## 7. Classi Deprecate

Le seguenti classi vengono annotate con `@Deprecated` e non estese:

```
graphics/Renderer3D.java
graphics/renderer/RendererPseudo3D.java
graphics/renderer/GameManager.java
graphics/renderer/SimpleGameManager.java
```

Non vengono eliminate in questa fase — rimangono nel sorgente per riferimento storico.
`PlayState.java` va aggiornato per rimuovere i riferimenti a queste classi
e usare `Renderer2D` invece.

---

## 8. Convenzioni di Codice

- Package: `graphics.renderer2d`
- Naming: rispetta convenzioni progetto (`mField`, `fFloat`, `vVector`, `nInt`)
- Colori: sempre `int ARGB` (0xAARRGGBB) nelle API pubbliche
- Angoli: sempre radianti nelle API pubbliche, conversione a gradi interna per GC
- Nessuna dipendenza verso `core` o `states` — il renderer non conosce il GameContainer

---

## 9. Testing

Test visivi — nessun framework automatizzato disponibile.

Checklist manuale da verificare prima di considerare l'implementazione completa:

- [ ] `begin()` + `end()` pulisce il frame correttamente
- [ ] `pushCamera` / `popCamera` bilanciati non modificano lo stato dopo pop
- [ ] `fillRect` in world space con Camera2D traslata/zoomata = posizione corretta
- [ ] `drawTexture` produce immagine corretta al primo uso e da cache nei frame successivi
- [ ] `invalidateTexture` + ridisegno aggiorna l'immagine
- [ ] `setAlpha(0.5)` produce trasparenza visibile su forme e testo
- [ ] push/pop sbilanciati → `AssertionError` in `end()` (run con `-ea`)
- [ ] HUD in coordinate schermo non risente della Camera2D attiva

---

## 10. Priorità di Implementazione

| Ordine | File / Feature | Modifica |
|--------|---------------|----------|
| 1 | `core/GameCanvas.java` | Aggiunto `getGraphicsContext()`; svuotato `onRender()` |
| 2 | `states/GameState.java` | Firma `onRender(Texture, double)` → `onRender(double)`; rimosso `mTexture` |
| 3 | `states/GameStateManager.java` | Aggiornata chiamata a `state.onRender(fAlpha)` |
| 4 | `core/GameContainer.java` | Rimossa chiamata `clearCanvas()` e `mGameCanvas.onRender()` da `onRender()` |
| 5 | `graphics/renderer2d/Camera2D.java` | Nuova classe — nessuna dipendenza |
| 6 | `graphics/renderer2d/Renderer2D.java` | Lifecycle + transform stack (begin/end/push/pop) |
| 7 | `graphics/renderer2d/Renderer2D.java` | Forme geometriche (fillRect, circles, lines, polygons) |
| 8 | `graphics/renderer2d/Renderer2D.java` | Stato colore / alpha / blendMode |
| 9 | `graphics/renderer2d/Renderer2D.java` | Testo (setFont, drawText, drawTextCentered) |
| 10 | `graphics/renderer2d/Renderer2D.java` | Texture cache (drawTexture, invalidateTexture) |
| 11 | Classi 3D | Annotazioni `@Deprecated` su Renderer3D, RendererPseudo3D, GameManager, SimpleGameManager |
| 12 | `states/PlayState.java` | Rimosso Renderer3D, aggiunto Renderer2D + Camera2D |
