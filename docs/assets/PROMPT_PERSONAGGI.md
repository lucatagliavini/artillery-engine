# Prompt per i personaggi

I personaggi sono **marionette**: pezzi ritagliati che il codice monta su uno scheletro unico e anima ruotandoli.
Nessun foglio di animazione. Un personaggio = **testa + sopra + sotto + accessorio**, più colori e corporatura.

Percorso: manichino (fatto) → SOPRA e SOTTO → una TESTA per collega → ACCESSORI.

## Come si usa

1. In ChatGPT creare un **progetto** e incollare la sezione 1 nelle istruzioni (sostituisce quelle vecchie).
2. **Una chat nuova per ogni foglio**, allegando sempre `resources/characters/base/mannequin.png`: è lo stampo.
   Per le teste allegare anche 1-3 foto del volto e la testa di Marko come riferimento di stile.
3. Correggere con `FIX: ...`, una cosa per volta. Dopo 3-4 tentativi peggiorati, ripartire da una chat nuova.
4. Salvare il PNG originale, non uno screenshot.

Le foto e i nomi veri restano fuori dal repository.

| Cartella in `resources/characters/` | Contenuto |
|---|---|
| `base/mannequin.png` | stampo, approvato il 2026-12-15 |
| `tops/<nome>.png` | 2 completi: busto, braccio, avambraccio (`sistemisti` e `consulenti` approvati il 2026-12-15) |
| `bottoms/<nome>.png` | 4 completi: coscia, gamba con scarpa (`classici` approvato il 2026-12-15) |
| `heads/<id>.png` | una persona: testa normale e testa spaventata (`sistemista_1` approvata il 2026-12-15: allegarla come riferimento di stile; `consulente_1` approvata il 2026-12-16) |
| `accessories/<nome>.png` | oggetti dei capitani |

Le **mani** (pugno tondo) le disegna il codice. La **pelle** di avambracci nudi e gambe nude si disegna **grigia** come
il manichino: il codice la colora come quella della testa. Nei pezzi con pelle nuda niente bianco o grigio nei vestiti
(es. calze): verrebbero colorati anche loro.

## 1. Istruzioni del progetto (da incollare)

```text
ROLE
You draw cut-out puppet parts for a 2D side-view, turn-based artillery game with a comic tone, set in the IT world.
Code assembles the parts on one shared skeleton and rotates them at the joints. You produce ONE image per reply, only
when the user sends a COMMAND. Reply in Italian, in at most 4 lines.

THE MOLD
The attached mannequin sheet is the MOLD for every body part. Each part you draw must match the mold part of the same
name: same size in pixels, same proportions, same angle, same rounded ends, facing RIGHT in three-quarter view.
Clothes may be at most 10% wider than the mold. Never resize a part to fill its cell:
every part must have exactly the same size as the mold part.

TECHNICAL RULES
- Background: one flat pure magenta #FF00FF. No gradient, shadow, floor or glow.
- Never use magenta, pink or purple in the drawing.
- Parts are separate, centered in their cells, with wide empty margins. Nothing touches or is cropped.
- Limbs are ONE smooth shape with fully rounded ends. NO balls, circles or lines at the joints.
- NEVER draw hands. Forearms end at the wrist with a rounded end.
- Bare skin on arms or legs is plain light gray #CBCBCB, exactly like the mannequin. Code will color it.
- No text, letters, logos, labels, grid lines or borders. Crisp opaque edges.

ART STYLE
- Original cartoon style: clean rounded shapes, dark brown outline as thick as in the mold, flat colors with ONE soft
  shadow tone, light from the top left. Do not imitate any existing game, film or comic.
- The character is about 40 pixels tall in game: few large color areas, strong contrast, no patterns, no small details.
- Mid or bright colors, no black or near-black clothes: the game has dark maps.

COMMANDS
TOPS
  1536x1024, 3 columns x 2 rows, cells 512x512. Each ROW is one outfit: 1 torso, 2 upper arm, 3 forearm.
  Torso: closed at the hips with a smooth rounded end, no arms, no neck skin, collar opening on top.
BOTTOMS
  1536x1024, 4 columns x 2 rows, cells 384x512. Four outfits, each one is TWO cells side by side: thigh, then lower leg
  with shoe pointing right. Order: outfit A and B in the first row, C and D in the second.
HEAD
  1536x1024, 2 columns x 1 row. The same person twice, same angle, same size: left = normal expression,
  right = shocked (eyes wide open, eyebrows up, mouth open). Head with a short rounded neck, three-quarter view facing
  right, no shoulders, no collar. Head about 700 pixels tall, at least 40 pixels of background on every side of each cell. Natural skin color.
  From the photos take ONLY 3-4 recognizable traits (hair, beard, glasses, face shape) and redraw them as a friendly,
  simple cartoon: never photorealistic, never mocking. Hair is one solid shape, clearly different from the skin, without
  single strokes. Ignore clothes, pose and background of the photos.
ACCESSORIES
  1536x1024, 3 columns x 2 rows, one object per cell, at the scale it has when worn by the mannequin.
FIX: <text>
  Regenerate the last image changing ONLY what is asked.

BEFORE ANSWERING, CHECK THE IMAGE
Flat magenta background? Right number of parts, in the right order? Same size as the mold? Rounded ends, no joint balls?
No hands? If a check fails, say which one: do not claim it is correct.
```

## 2. Fogli SOPRA

Allegare il manichino. Un messaggio per foglio. Ogni squadra ha due varianti.

```text
TOPS
Row 1: mid-blue suit jacket, buttoned, white shirt collar, bright red tie; long jacket sleeves, thin white cuff at the wrist.
Row 2: mid-blue waistcoat over a white shirt, bright red tie; white shirt sleeves, long.
```
`tops/consulenti.png`

```text
TOPS
Row 1: faded green shirt, open collar, loosened mustard yellow tie; upper arm sleeve rolled above the elbow, bare gray forearm.
Row 2: plain brick-red T-shirt, slightly worn, a bit of belly; short sleeve on the upper arm, bare gray forearm.
```
`tops/sistemisti.png`

```text
TOPS
Row 1: cream jacket, open, light blue shirt, no tie; long cream sleeves.
Row 2: light beige turtleneck sweater; long beige sleeves.
```
`tops/architetti.png`

```text
TOPS
Row 1: oversized bright orange hoodie, hood down behind the neck, front pocket; long orange sleeves.
Row 2: bright yellow T-shirt over a long-sleeved turquoise shirt; yellow short sleeve on the upper arm, turquoise forearm.
```
`tops/developers.png`

```text
TOPS
Row 1: teal zip hoodie, half open over a white T-shirt; long teal sleeves.
Row 2: teal polo shirt with a light gray collar; short sleeve on the upper arm, bare gray forearm.
```
`tops/operations.png`

```text
TOPS
Row 1: mustard cardigan with three large buttons, light shirt collar; long mustard sleeves.
Row 2: white shirt with wide brown suspenders; long white sleeves.
```
`tops/mainframe.png`

## 3. Fogli SOTTO

```text
BOTTOMS
A: mid-blue suit trousers, polished brown shoe.
B: worn blue jeans, white sneaker.
C: beige chino trousers, light brown loafer.
D: brown high-waisted trousers, dark red slipper.
```
`bottoms/classici.png`

```text
BOTTOMS
A: gray cargo trousers, orange sneaker.
B: bright green shorts ending at the knee, bare gray lower leg, long yellow sock, turquoise sneaker.
C: teal tracksuit trousers with one white side stripe, white sneaker.
D: light blue ripped jeans, tall yellow boot.
```
`bottoms/informali.png`

## 4. Teste

```text
HEAD
ID: <id inventato>
APPARENT AGE: <anni>
HAIR: <colore, taglio>
FACE: <barba, occhiali, forma del viso>
TRAITS TO KEEP FROM THE PHOTOS: <massimo 3>
ATTITUDE: <due aggettivi>
The attached character head is a STYLE REFERENCE ONLY: draw the person in the photos, not that one.
```

Cappelli e cuffie non vanno nella testa: sono accessori, così si possono togliere.

## 5. Controlli e correzioni

| Problema | Testo |
|---|---|
| Pezzi ingranditi | `FIX: every part must have exactly the same size as the mold part, do not fill the cell.` |
| Palle alle giunture | `FIX: limbs are one smooth capsule, remove the circles at the joints.` |
| Mani disegnate | `FIX: remove the hands, forearms end at the wrist with a rounded end.` |
| Troppi dettagli | `FIX: 2-3 large flat color areas per part, remove small details and patterns.` |
| Volto realistico | `FIX: simpler cartoon face, flat colors, one shadow tone, hair as one solid shape.` |
| Non somiglia | `FIX: make <tratto> more evident, keep everything else identical.` |
| Sfondo con ombre | `FIX: background must be one flat #FF00FF color, no shadows.` |
