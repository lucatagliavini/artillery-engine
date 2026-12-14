# DukeEngine — Documentazione Utente

Game engine Java ispirato al Build Engine di 3D Realms (Duke Nukem 3D).

## Requisiti

- **Java 25** (JDK 25)
- **OpenJFX 25.0.2** — JavaFX SDK installato in `C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\`
- IntelliJ IDEA (consigliato)

## Avvio

1. Aprire il progetto in IntelliJ
2. Verificare che il JDK sia impostato a Java 25
3. Verificare la libreria `lib` punta a `javafx-sdk-25.0.2/lib`
4. Eseguire `Main.java`

All'avvio vengono eseguiti automaticamente i test BSP. Se passano, parte il gioco.

## Controlli

| Tasto | Azione |
|-------|--------|
| W / Freccia Su | Muovi avanti |
| S / Freccia Giù | Muovi indietro |
| A / D | Ruota sinistra / destra |
| Mouse | Guarda intorno |

*(aggiornare quando i controlli sono definitivi in `InputManager.java`)*

## Finestra

- Risoluzione finestra: **1280 × 720**
- Buffer di rendering interno: **800 × 600**
- Update rate: **120 UPS** (fisica), rendering non limitato

## Struttura Livello

Il motore usa il modello a **Settori e Muri** del Build Engine:
- Ogni **Sector** è un'area convessa delimitata da **Wall**
- I muri possono essere **solidi** o **portali** (apriture verso altri settori)
- La visibilità è gestita tramite **BSP Tree** (back-to-front)

## Livello Demo

Il livello di test include 2 stanze connesse:
- **Room 1**: sx, vertici da (-250,-250) a (250,250)
- **Room 2**: dx, vertici da (250,-250) a (750,250)
- Portale centrale a x=250, apertura da y=-80 a y=+80

## Configurazione

Tutte le costanti modificabili sono in `src/core/Settings.java`.

## File di Log / Debug

All'avvio vengono stampati i risultati dei test BSP su console.
Per debug rendering attivare log in `Renderer3D.java`.
