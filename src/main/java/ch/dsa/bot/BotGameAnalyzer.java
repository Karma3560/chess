package ch.dsa.bot;

import ch.dsa.bot.common.PieceValue;
import ch.dsa.engine.Board;
import ch.dsa.engine.Piece;
import ch.dsa.engine.PieceColor;

import java.util.List;

public class BotGameAnalyzer {
    public static final int MAX_VALUE = 250;

    private final Board board;

    public BotGameAnalyzer(Board board) {
        this.board = board;
    }

    public int positionRating() {
        int rating = 0;
        for (int i = 0; i < 64; i++) {
            Piece p = board.get(i);
            if (p == null) continue;
            int value = PieceValue.getValue(p.type(), i);
            value += p.type().value();
            rating += (p.color().equals(PieceColor.WHITE)) ? value : -value;
        }
        return rating;
    }
}
