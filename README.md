# Schach – Grundgerüst (JavaFX)

Eine vollständige, spielbare Schach-Umgebung in Java/JavaFX. Das komplette Regelwerk
ist umgesetzt; Figuren und Felder werden aus **SVG-Dateien** gezeichnet. Das Projekt ist
bewusst als **Grundgerüst** gebaut – der eigentliche Schachbot ist noch **nicht**
implementiert, sondern nur als klar markierte Einhäng-Stelle vorbereitet.

## Starten

Voraussetzung: **JDK 25** (installiert und in IntelliJ als Projekt-SDK ausgewählt).
JavaFX 25 wird automatisch von Maven geladen – nichts extra zu installieren.

**Variante A – Maven (Konsole):**

```bash
mvn javafx:run
```

**Variante B – IntelliJ:** `ch.dsa.Main` öffnen und auf ▶ (Run) klicken.

> Hinweis: JavaFX wird über das `javafx-maven-plugin` gestartet, das den Modulpfad
> korrekt setzt. Deshalb startet man über **`ch.dsa.Main`** (diese Klasse erbt absichtlich
> nicht von `Application`) bzw. über `mvn javafx:run`.
>
> Der Compiler ist im `pom.xml` auf Java **25** eingestellt (passend zu deinem JDK).
> Falls du das JDK wechselst, passe `maven.compiler.source/target` und ggf.
> `javafx.version` (z. B. `21.0.6`) an.

## Bedienung

- **Ziehen** einer Figur per Maus **oder** Klick auf Figur → Klick auf Zielfeld.
- Legale Zielfelder werden als Punkte (Schlagzüge als Ring) angezeigt.
- Umwandlung: Bei Bauer auf der Grundreihe erscheint ein Auswahldialog.
- Rechts: Status, Zugliste (SAN), Modus (Mensch/Mensch oder Mensch/Bot), Bot-Farbe,
  „Neues Spiel“, „Zug zurück“, „Brett drehen“ sowie FEN laden/kopieren.

## Projektstruktur

```
src/main/java/ch/dsa/
├─ Main.java              Startpunkt (JavaFX-Launcher)
├─ ChessApp.java          Oberfläche + Bot-Anbindung  ← HIER Bot einsetzen
├─ engine/                Spiel-Logik (komplett, ohne UI-Abhängigkeit)
│  ├─ PieceColor, PieceType, Piece, Squares
│  ├─ Move.java           ein Zug (Start/Ziel/Umwandlung/Rochade/…)
│  ├─ Board.java          Stellung + apply()/undo() + FEN
│  ├─ MoveGenerator.java  legale Züge, Schach-/Bedrohungsprüfung
│  ├─ Game.java           High-Level-API (legalMoves, makeMove, undo, Status, SAN)
│  └─ GameResult.java     Matt/Patt/Remis-Status
├─ bot/
│  ├─ ChessBot.java       Interface  ← DAS implementierst du
│  └─ RandomBot.java      Platzhalter (spielt zufällig)
└─ ui/
   ├─ SvgLoader.java      winziger SVG→JavaFX-Renderer (ohne Extra-Bibliothek)
   ├─ BoardView.java      Brett, Figuren, Klick/Drag, Highlights
   └─ PromotionDialog.java

src/main/resources/assets/
├─ pieces/  wK,wQ,wR,wB,wN,wP + bK…bP  (12 Figuren-SVGs)
└─ board/   light.svg, dark.svg        (Feld-SVGs)
```

## Deinen Bot einbauen

**1. Neue Klasse anlegen**, die `ch.dsa.bot.IChessBot` implementiert:

```java
package ch.dsa.bot;

import ch.dsa.engine.Game;
import ch.dsa.engine.Move;

public class MeinBot implements IChessBot {

    @Override
    public String name() {
        return "MeinBot";
    }

    @Override
    public Move chooseMove(Game game) {
        // 'game' ist eine KOPIE – du darfst frei makeMove/undoMove aufrufen.
        Move best = null;
        int bestScore = Integer.MIN_VALUE;

        for (Move m : game.legalMoves()) {
            game.makeMove(m);
            int score = -bewerte(game);   // z. B. Material, später Suchtiefe/Minimax
            game.undoMove();
            if (score > bestScore) {
                bestScore = score;
                best = m;
            }
        }
        return best;
    }

    private int bewerte(Game game) {
        // Deine Stellungsbewertung … (Startpunkt: PieceType.value())
        return 0;
    }
}
```

**2. In `ChessApp` einsetzen.** Dort steht (mit Kommentar `// === HIER DEINEN BOT EINSETZEN ===`):

```java
private ChessBot bot = new RandomBot();
```

ersetzen durch:

```java
private ChessBot bot = new MeinBot();
```

Danach im Programm oben rechts **„Mensch gegen Bot“** wählen – fertig.

### Die wichtigste API für den Bot (`Game`)

| Aufruf | Zweck |
|---|---|
| `game.legalMoves()` | Liste aller legalen Züge (jeder mit SAN-Notation) |
| `game.legalMovesFrom(feld)` | legale Züge von einem Feld (0..63) |
| `game.makeMove(move)` | Zug ausführen (true, wenn legal) |
| `game.undoMove()` | letzten Zug zurücknehmen |
| `game.sideToMove()` | wer am Zug ist (`PieceColor.WHITE/BLACK`) |
| `game.isInCheck()` | steht die Seite am Zug im Schach? |
| `game.result()` | Partiestatus (`ONGOING/CHECK/CHECKMATE/…`) |
| `game.board().get(feld)` | Figur auf einem Feld (`Piece` oder `null`) |
| `game.fen()` / `game.loadFen(..)` | Stellung als FEN aus-/einlesen |

Feld-Indizes: `0 = a8` (oben links) … `63 = h1`. Helfer in `Squares`
(`Squares.of(file,rank)`, `Squares.name(sq)`, …). Figurenwerte als Startpunkt:
`PieceType.value()` (Bauer 1, Springer/Läufer 3, Turm 5, Dame 9).

> Der Bot läuft in der Oberfläche in einem Hintergrund-Thread und bekommt eine
> **Kopie** der Partie – deine Rechnung friert also nichts ein und verändert das
> echte Brett nicht.

## Was schon funktioniert

- Alle Figuren-Gangregeln, Rochade (mit allen Bedingungen), En passant, Bauernumwandlung
- Schach-, Matt- und Patt-Erkennung; Remis durch 50-Züge-Regel, dreifache
  Stellungswiederholung und ungenügendes Material
- SAN-Notation inkl. Eindeutigkeits-Zusatz und `+`/`#`
- FEN-Import/-Export
- Der Zuggenerator ist per **Perft** gegen die bekannten Referenzwerte geprüft
  (Startstellung, Kiwipete, u. a. – alle exakt).
