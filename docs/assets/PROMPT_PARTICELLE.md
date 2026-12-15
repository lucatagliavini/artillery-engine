# Prompt per i fogli delle particelle

File in `resources/textures/particles/`. Basta sostituire il PNG con lo stesso nome e riavviare: niente codice da toccare.

**Regole comuni** (già nei prompt)
- 1024×1024, griglia 3×3, 9 forme diverse, sfondo **nero puro**, nessuna linea o scritta, margine nero attorno a ogni forma.
- **Scala di grigi**: il motore usa solo la luminosità. Nero = trasparente, bianco = parte più calda o più densa.
  I colori si scelgono in `ParticleSprites.Art` (per il fuoco: da ambra a giallo).

| File | Uso | Stato |
|---|---|---|
| `fire.png` | palla di fuoco delle esplosioni | generato dall'utente (2026-12-15), resa da ritoccare più avanti |
| `flame.png` | fiammella di braci e lava | provvisorio, generato dal codice |
| `smoke_haze.png` | velo di fumo sfilacciato | provvisorio, generato dal codice |
| `smoke_wisp.png` | filo di fumo delle braci | provvisorio, generato dal codice |
| `smoke.png` | fumo denso e polvere | va bene così |

## 1. `fire.png`: palla di fuoco

> Sprite sheet for a 2D game, 1024x1024, strict 3x3 grid of 9 different fireball puffs, one centered in each cell, seen from the side. Grayscale only, on a pure black #000000 background. Each puff is a soft, irregular burst of fire: a small white-hot core, light gray billowing lobes, then short wispy flame licks that fade smoothly to black. Soft, semi-transparent edges, low contrast inside the puff, no dark holes, no hard outlines, because many copies will be overlapped and added together. All 9 have clearly different silhouettes: some round, some stretched, some with two or three lobes. No spiral or pinwheel shapes. Each puff fills about 75% of its cell, with empty black margin on every side. No grid lines, no borders, no text, no sparks, no smoke, no color.

## 2. `flame.png`: fiammella

> Sprite sheet for a 2D game, 1024x1024, strict 3x3 grid of 9 different small upright flames, like a candle or a burning gas bubble, one in each cell, side view. Grayscale only, on a pure black #000000 background. Every flame stands vertically: narrow rounded base, wider belly in the lower third, tapering to one thin curved tip pointing up. White-hot in the lower center, light gray body, darker gray soft edges fading to black. The base sits at exactly the same height in all 9 cells, horizontally centered, about 12% above the bottom edge of the cell; the tip reaches about 10% below the top edge. The 9 flames look like frames of the same flickering flame: tip leaning left, straight or right, some taller, some shorter, some with a small second tongue. No candle, no wick, no ground, no sparks, no smoke, no grid lines, no borders, no text, no color.

## 3. `smoke_haze.png`: velo di fumo

> Sprite sheet for a 2D game, 1024x1024, strict 3x3 grid of 9 different torn smoke clouds, one centered in each cell. Grayscale only, on a pure black #000000 background. BRIGHT, clearly visible light gray smoke, well exposed, not dark, not faint. Each cloud has a broad, soft, light gray body (about 60-75% brightness) covering the center of its cell, fading smoothly to black at the edges. Dissipating smoke torn by the wind: ragged stretched outline, one or two soft irregular gaps where the black shows through, never at the center of the cell. Large, blurry, soft shapes that stay readable when scaled down to 128 pixels. No thin lines, no filaments, no sharp folds, no fabric or veil look, no round cauliflower puffs. Irregular asymmetric silhouettes, all clearly different. Each cloud fills about 80% of its cell, with empty black margin on every side. No grid lines, no borders, no text, no fire, no color.

## 4. `smoke_wisp.png`: filo di fumo

> Sprite sheet for a 2D game, 1024x1024, strict 3x3 grid of 9 different thin rising smoke trails, like smoke from a snuffed candle or a dying ember, one in each cell, side view. Grayscale only, on a pure black #000000 background. Each trail starts as a narrow light gray thread at the bottom center, about 12% above the bottom edge of the cell, then rises, sways into gentle S-curves and slowly widens and splits into two or three faint curling ribbons that fade completely to black before reaching the top. The starting point is at the same position in all 9 cells; the curves are all different. Soft translucent edges, empty black margin on every side. No ember, no flame, no ground, no grid lines, no borders, no text, no color.
