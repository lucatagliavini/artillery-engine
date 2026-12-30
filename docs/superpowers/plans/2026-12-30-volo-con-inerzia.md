# Volo con inerzia degli arti — piano

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Esecuzione scelta: nella
> stessa sessione, senza subagenti.

**Obiettivo:** chi è colpito non "nuota" più: pose guidate dalla traiettoria, arti con inerzia, volo all'indietro se il colpo arriva di fronte.

**Architettura:** `Tumble` decide verso e inclinazione del corpo; la nuova `LimbInertia` muove gli arti a ogni step fisso verso la posa presa dai
file; `PuppetPose` disegna gli angoli conservati in `CharacterComponent`.

**Spec:** `docs/superpowers/specs/2026-12-30-volo-con-inerzia-design.md`

## Vincoli globali
- Solo aspetto: posizioni e velocità dei corpi identiche a prima. Niente capriole, onde o ragdoll.
- Java 25, italiano, nessuna libreria nuova. Valori ritoccabili in `resources/animations/`.
- Gomiti e ginocchia tra 0 e 150 gradi. Almeno 60 FPS.

## Da sorvegliare
1. Colpito di nuovo in volo o da disteso: nessuna mezza rotazione. Con inclinazione oltre 45° restano verso e segno che aveva.
2. Colpo solo verticale (`vx` = 0): vola nel verso in cui guarda.
3. Atterraggio di schiena su un pendio ripido: rotola comunque, e finisce in piedi.
4. Volo brevissimo, quasi in piedi: nessuno specchio visibile della figura.
5. `personaggio.json` senza `inerzia`: valori di riserva, nessun errore.

## Task 1: valori nei file
**File:** `src/animation/Inertia.java` (nuovo), `Cast.java`, `AnimationReader.java`, `resources/animations/{personaggio,volo,volo_indietro,colpito}.json`,
`src/tests/AnimationReaderTest.java`

**Produce:** `record Inertia(Spring limbs, Spring joints, Spring trunk, Spring ground, double push, double maxKick, double spin)` con
`record Spring(double stiffness, double damping)` e `Inertia.DEFAULT`; `Cast.inertia()`, `Cast.hitTime()`; situazioni `colpito`, `volo_indietro`.

- [x] Test: blocco letto; mancante = `DEFAULT`; chiave ignota o valore fuori limite = errore.
- [x] Lettura e file. `PoseIdentityTest` senza lo sbalzato. Suite verde, commit.

## Task 2: verso del volo
**File:** `Tumble.java`, `CharacterStateSystem.java`, `CharacterComponent.java` (`bBackward`), `CharacterSystemTest.java`

**Produce:** `Tumble.start(CharacterComponent c, double vx)`; `Tumble.roll(CharacterComponent c)` specchia la figura.

- [x] Test: colpo di fronte e alle spalle nei due sensi; inclinazione negativa in volo all'indietro; dopo il contatto pancia sotto e in piedi alla
  fine; a schermo (`nFacing * fTilt`) nessun salto nello step del rotolamento; traiettoria uguale coi due versi; casi 1–4.
- [x] Codice, suite verde, commit.

## Task 3: inerzia
**File:** `src/game/character/LimbInertia.java` (nuovo), `CharacterComponent.java` (`mLimbs`, `mLimbSpeeds`, `mShown`), `PuppetPose.java`,
`RiseLayout.java`, `CharacterRenderSystem.java`, `src/tests/LimbInertiaTest.java` (nuovo), `RunAllTests.java`

**Produce:** `LimbInertia.start(c, bInFlight, AnimationLibrary)`, `update(c, vx, vy, AnimationLibrary, dt)`, `mirror(double[])`.

Impulso di un arto lungo L quando il corpo cambia velocità di dv: `-(dv · tangente) / L`; quando cambia la rotazione, l'arto resta indietro.
Specchiando la figura si scambiano arto vicino e lontano; angoli scelti perché mani e piedi restino fermi a schermo.

- [x] Test: niente scatto alla partenza da fermo, in cammino, in volo e a metà rialzo; limiti delle giunture; arti fermi a terra; volo lungo senza
  oscillazioni ripetute; mani ferme nello specchio; risultato ripetibile.
- [x] Codice, suite verde, commit.

## Task 4: verifica e documenti
- [x] Screenshot in sequenza (colpo di fronte, alle spalle, granata, incursione, colpo durante un rialzo), pose e molle da ritoccare, FPS.
- [x] `GUIDA_ANIMAZIONI.md`, voce "Sbalzato" del design generale, `CLAUDE.md`, nota di sessione. Commit. Poi prova a mano dell'utente.
