package ch.dsa.bot;

import ch.dsa.engine.Game;
import ch.dsa.engine.Move;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * PLATZHALTER-Bot: spielt einen zufaelligen legalen Zug.
 *
 * <p>Er existiert nur, damit der "Mensch gegen Bot"-Modus von Anfang an spielbar ist.
 * Er ist ABSICHTLICH keine echte Schach-KI. Ersetze ihn durch deine eigene
 * {@link ChessBot}-Implementierung – siehe die Doku in {@link ChessBot}.
 */
public final class RandomBot implements ChessBot {

    @Override
    public String name() {
        return "ZufallsBot (Platzhalter)";
    }

    @Override
    public Move chooseMove(Game game) {
        List<Move> moves = game.legalMoves();
        if (moves.isEmpty()) return null;
        return moves.get(ThreadLocalRandom.current().nextInt(moves.size()));
    }
}
