package ch.dsa.bot;

import ch.dsa.engine.Game;
import ch.dsa.engine.GameResult;
import ch.dsa.engine.Move;
import ch.dsa.engine.PieceColor;

import java.util.List;

public class ChessBot implements IChessBot {
    private static final int DEPTH = 5;
    private static final int MATE_SCORE = BotGameAnalyzer.MAX_VALUE;

    @Override
    public String name() {
        return "Bot";
    }

    @Override
    public Move chooseMove(Game game) {
        List<Move> moves = game.legalMoves();
        if (moves.isEmpty()) return null;

        PieceColor botColor = game.sideToMove();

        Move bestMove = null;
        int bestScore = Integer.MIN_VALUE;

        for (Move move : moves) {
            game.makeMove(move);
            int score = minimax(game, DEPTH - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, botColor);
            game.undoMove();

            if (bestMove == null || score > bestScore) {
                bestScore = score;
                bestMove = move;
            }
        }
        return bestMove;
    }

    private int minimax(Game game, int depth, int alpha, int beta, PieceColor botColor) {
        if (depth == 0 || game.isGameOver()) {
            return evaluate(game, depth, botColor);
        }

        List<Move> moves = game.legalMoves();

        if (game.sideToMove() == botColor) {
            int best = Integer.MIN_VALUE;
            for (Move move : moves) {
                game.makeMove(move);
                best = Math.max(best, minimax(game, depth - 1, alpha, beta, botColor));
                game.undoMove();

                alpha = Math.max(alpha, best);
                if (beta <= alpha) break;
            }
            return best;
        } else {
            int best = Integer.MAX_VALUE;
            for (Move move : moves) {
                game.makeMove(move);
                best = Math.min(best, minimax(game, depth - 1, alpha, beta, botColor));
                game.undoMove();

                beta = Math.min(beta, best);
                if (beta <= alpha) break;
            }
            return best;
        }
    }

    private int evaluate(Game game, int depth, PieceColor botColor) {
        GameResult result = game.result();

        if (result.type() == GameResult.Type.CHECKMATE) {
            return result.winner() == botColor ? (MATE_SCORE + depth) : -(MATE_SCORE + depth);
        }

        if (result.isDraw()) {
            return 0;
        }

        int whiteRating = new BotGameAnalyzer(game.board()).positionRating();
        return botColor == PieceColor.WHITE ? whiteRating : -whiteRating;
    }
}
