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
| `tops/sistemiste.png`, `bottoms/femminili.png` | corpo femminile: camicia verde, maglietta rossa; completo blu, jeans, beige, marrone (2026-12-17) |
| `tops/sistemiste_nero.png`, `bottoms/femminili_nero.png` | variante nera: maglietta, camicia; jeans con scarpe diverse (2026-12-17) |
| `tops/casual`, `tecnici`, `eleganti`, `comodi`, `donna`; `bottoms/casual`, `eleganti` | vestiti in **colore chiave**, buoni per ogni squadra (2026-12-17) |
| `tops/mainframe`, `mainframe_2`, `mainframe_donna`; `bottoms/mainframe`, `mainframe_donna` | squadra Mainframe, eleganti un po' retrò, in colore chiave: cardigan con papillon, gilet doppiopetto, giacca con dolcevita, gilet a V; pantaloni con risvolto, piega, ghetta, riga laterale (2026-12-18) |
| `heads/mainframe_1..4.png` | squadra Mainframe, sei espressioni (2026-12-18) |
| `accessories/<nome>.png` | oggetti dei capitani |

Le **mani** (pugno tondo) le disegna il codice. La **pelle** di avambracci nudi e gambe nude si disegna **grigia** come
il manichino: il codice la colora come quella della testa. Nei pezzi con pelle nuda niente bianco o grigio nei vestiti
(es. calze): verrebbero colorati anche loro.

**Colore chiave** (2026-12-17): le parti col colore della squadra si disegnano in ciano `#19B5D6`, ombra `#128AA6`, e il codice le
ricolora (`team` in `kits.properties`; pantaloni più chiari o scuri con `bottom.tone` nella scheda). Da aggiungere al comando:

```text
KEY COLOR: code replaces ONE color with the team color. Every area called KEY has exactly two flat tones: base cyan #19B5D6 and
shadow #128AA6. Use cyan ONLY there; no other blue, teal, turquoise or green in the sheet. Rounded ends at the joints have the flat
base tone. Cuffs only on the forearm; the torso has no sleeve stubs.
```

**Busto a tre quarti** (2026-12-17): senza indicazioni esce frontale, con cravatta e bottoni al centro. Allegare `docs/assets/guida_busto.png`
e aggiungere:

```text
TORSO IN THREE-QUARTER VIEW FACING RIGHT, like the head and the legs. In the guide image the red curve is the FRONT CENTER LINE of the
body: collar opening, buttons, tie, zip, cords and front pocket follow it, at about 70-75% of the torso width from the left edge, never
in the middle. The near side of the chest is wide, the far side is a narrow foreshortened strip. Near shoulder round and big, far
shoulder mostly hidden. Chest and belly curve out to the right, the back is almost straight. Do not draw the red line or the head.
```

Il **contorno** si disegna sempre, spesso 9 px come nel manichino: alle giunture lo toglie il codice.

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
HEAD6
  1536x1024, 3 columns x 2 rows, cells 512x512. The SAME person six times: same angle, same size, same position in the
  cell, same hair, beard, ear, glasses and neck. ONLY eyebrows, eyes, mouth and forehead lines change; the outer outline
  of the head and neck is identical in all six, the jaw never drops or widens. Same rules as HEAD, but each head is about
  400 pixels tall, with at least 40 pixels of background on every side of each cell.
  First row: 1 normal; 2 shocked (eyes wide open, eyebrows up, big open mouth); 3 aiming (one eye closed, the other
  narrowed, one-sided smirk, mouth closed).
  Second row: 4 pain (both eyes squeezed shut, eyebrows down, big clenched white teeth); 5 joy (happy arched closed eyes,
  eyebrows up, huge open laughing smile with upper teeth); 6 knocked out (eyes are two thick dark X shapes, mouth open,
  tongue hanging out). Exaggerate: the six mouths must look different even when the head is 16 pixels tall.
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

### Corpo femminile

Allegare il manichino e il foglio maschile corrispondente; aggiungere prima del comando:

```text
FEMALE BUILD (overrides the mold widths, not the heights)
Adult woman, normal natural build, ordinary office clothes, practical and modest. Every part keeps EXACTLY the same height,
angle and rounded ends as the same part in the attached male sheet; only the width changes.
Torso: shoulders 12% narrower, clearly narrower waist, hips as wide as the shoulders, modest bust, flat belly.
Upper arm and forearm: 15% slimmer (forearm about 130 pixels wide). Thigh 8% slimmer, tapering to the knee. Lower leg 15%
slimmer, slim ankle, flat sole, no high heels. Shoes cover the whole foot: no skin visible.
```

Il pugno disegnato dal codice si riduce con la larghezza dell'avambraccio. Nella scheda usare `build` intorno a 0.92.

### Vestiti neri

Il nero puro sparisce sulle mappe scure. Si chiede come variante di colore di un foglio già approvato:

```text
BLACK CLOTHES: base color #3E424D, shadow tone #2C2F38, at most one soft highlight #50545F, never lighter. No pure black.
Outline unchanged. Every part keeps exactly the same size, shape and position.
```

I riflessi devono restare sotto il grigio 110: oltre, nei pezzi con pelle nuda il codice li colorerebbe come pelle.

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

### Sei espressioni (formato approvato il 2026-12-16 con `consulente_1_6`)

Chat nuova, dopo aver reincollato la sezione 1. Allegare solo la testa già approvata della persona.
Per chi ha già la testa a due espressioni: salvare come `heads/<id>_6.png`, senza sovrascriverla.

```text
HEAD6
ID: sistemista_1
The attached sheet IS this person, already approved: keep exactly the same face, hair, beard, colors, outline and angle.
Draw the six expressions in the order of the command. Do not add or remove any trait.
```

Le teste nuove nascono direttamente così, in `heads/<id>.png`, con le foto, `heads/consulente_1_6.png` come stile e questo messaggio:

```text
HEAD6
ID: <id inventato>
APPARENT AGE: <anni>
HAIR: <colore, taglio>
FACE: <barba, occhiali, forma del viso>
TRAITS TO KEEP FROM THE PHOTOS: <massimo 3>
ATTITUDE: <due aggettivi>
The attached character head is a STYLE REFERENCE ONLY: draw the person in the photos, not that one.
```

Se le sei teste non coincidono dopo 3-4 tentativi, si scende a quattro: normale, spaventata, dolore, esultanza.

Cappelli e cuffie non vanno nella testa: sono accessori, così si possono togliere.

### Generazione con Codex (dal 2026-12-17)

Claude può generare i fogli con la riga di comando dell'app Codex, sull'account ChatGPT dell'utente:
`%LOCALAPPDATA%\OpenAI\Codex\bin\<versione>\codex.exe exec --skip-git-repo-check --ignore-user-config -s read-only -C <cartella temporanea> -i <immagine> ... -`
con il prompt (sezione 1 + comando) da standard input. Il PNG arriva in `~/.codex/generated_images/<thread>/`; una correzione si
chiede con `codex exec resume <thread>`. Le foto stanno in `resources/image_sources/`, esclusa da Git: si copiano nella cartella
temporanea con un nome neutro e si inviano solo con l'ok dell'utente. Il foglio entra nel progetto dopo misure e approvazione.

Capelli lunghi: chiedere che il collo resti visibile e che i capelli finiscano alla sua altezza (provato con `sistemista_2`).

Occhiali: la lente lontana tende a sporgere dal viso e a lasciar vedere il magenta (rosa dopo il ritaglio). Chiedere montatura dentro
il contorno del viso e lenti opache (provato con `mainframe_3` e `mainframe_4`). Foto: ritagliare il volto e salvarlo in PNG nuovo
(niente metadati) prima dell'invio.

## 5. Controlli e correzioni

| Problema | Testo |
|---|---|
| Pezzi ingranditi | `FIX: every part must have exactly the same size as the mold part, do not fill the cell.` |
| Palle alle giunture | `FIX: limbs are one smooth capsule, remove the circles at the joints.` |
| Mani disegnate | `FIX: remove the hands, forearms end at the wrist with a rounded end.` |
| Troppi dettagli | `FIX: 2-3 large flat color areas per part, remove small details and patterns.` |
| Volto realistico | `FIX: simpler cartoon face, flat colors, one shadow tone, hair as one solid shape.` |
| Non somiglia | `FIX: make <tratto> more evident, keep everything else identical.` |
| Teste non coincidenti | `FIX: all six heads must have the same size, angle, position in the cell and outer outline; only eyebrows, eyes and mouth change.` |
| Espressioni simili | `FIX: exaggerate expression <numero>, keep everything else identical.` |
| Sfondo con ombre | `FIX: background must be one flat #FF00FF color, no shadows.` |
