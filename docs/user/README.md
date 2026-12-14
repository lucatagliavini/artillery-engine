# Documentazione Utente

Game engine 2D in Java/JavaFX per un gioco di artiglieria a turni su terreno distruttibile
(genere "Worms-like"). Stato: milestone **M0** (fondamenta) completata — all'avvio si vede una
scena di prova con griglia e un marcatore rosso che segue il mouse.

## Requisiti

- **Java 25** (JDK 25)
- **OpenJFX 25.0.2** — JavaFX SDK installato in `C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\`
- IntelliJ IDEA (consigliato)

## Avvio

1. Aprire il progetto in IntelliJ
2. Verificare che il JDK sia impostato a Java 25
3. Verificare che la libreria `lib` punti a `javafx-sdk-25.0.2/lib`
4. Eseguire `Main.java` con working directory = cartella del progetto
   (VM options: `--module-path "C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\lib" --add-modules javafx.controls --enable-native-access=javafx.graphics`)

## Finestra

- Il gioco disegna in una risoluzione **virtuale** fissa (default 1280 × 720).
- La finestra si può ridimensionare: l'immagine viene scalata mantenendo le proporzioni, con
  bande nere dove serve.
- **F11** alterna lo schermo intero.

## Tasti (M0)

| Tasto | Azione |
|-------|--------|
| F3 | Mostra/nasconde l'overlay di debug (FPS, UPS, entity, posizione del mouse) |
| F11 | Schermo intero on/off |

## Configurazione

File `resources/config/game.properties` (commentato). Principali chiavi:

| Chiave | Default | Significato |
|--------|---------|-------------|
| `render.virtualWidth` / `render.virtualHeight` | 1280 / 720 | risoluzione virtuale |
| `window.width` / `window.height` | 1280 / 720 | dimensione iniziale della finestra |
| `window.resizable` | true | finestra ridimensionabile |
| `window.fullscreen` | false | avvio a schermo intero |
| `loop.ups` | 120 | aggiornamenti logici al secondo |
| `debug.overlay` | false | overlay F3 visibile all'avvio |
| `log.level` | INFO | livello di log (`log.level.<CATEGORIA>` per categoria) |
| `log.file` | true | scrittura su `logs/engine.log` |

Valori mancanti o non validi vengono sostituiti dai default e segnalati nel log.
Per usare un'altra cartella di configurazione: `-Dengine.configDir=<cartella>`.

## Log

`logs/engine.log` (il precedente avvio è in `logs/engine.prev.log`). Ogni riga riporta ora,
livello, categoria e tempo di gioco, ad esempio:

```
2026-12-14T10:15:02.113 [INFO ] [RENDER ] t=5.300s Fullscreen attivato
```
