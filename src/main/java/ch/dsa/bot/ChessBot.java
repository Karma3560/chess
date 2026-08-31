package ch.dsa.bot;

import ch.dsa.engine.Board;
import ch.dsa.engine.Game;
import ch.dsa.engine.Move;
import ch.dsa.engine.MoveGenerator;
import ch.dsa.engine.Piece;
import ch.dsa.engine.PieceColor;
import ch.dsa.engine.PieceType;

import java.util.List;

/**
 * Alpha-Beta-Suche mit iterativer Vertiefung, Zeitlimit, Zug-Ordnung und
 * Quieszenzsuche.
 *
 * <p>Die Suche laeuft direkt auf {@link Board} mit {@link MoveGenerator}, statt ueber
 * {@link Game#legalMoves()} zu gehen. Grund: {@code Game.legalMoves()} berechnet fuer
 * jeden Zug zusaetzlich die SAN-Notation (inkl. Schach-Test durch ein weiteres
 * apply/undo), was fuer die Oberflaeche noetig ist, in der Suche aber pro Knoten
 * enorm viel unnoetige Arbeit verursacht hat. Ohne das ist die Suche um ein
 * Vielfaches schneller.
 *
 * <p>Bedenkzeit ({@link #setMaxThinkingTimeMillis}) und Suchtiefe
 * ({@link #setMaxDepth}) sind von aussen (Oberflaeche) einstellbar; iterative
 * Vertiefung sorgt dafuer, dass immer ein Zug aus einer vollstaendig abgeschlossenen
 * Suchtiefe zurueckgegeben wird, auch wenn die Zeit fuer die naechste Tiefe nicht mehr reicht.
 */
public class ChessBot implements IChessBot {

    private static final int INF = 1_000_000;
    private static final int MATE_SCORE = 500_000;
    private static final int QUIESCENCE_MAX_PLY = 6;
    private static final int NODE_CHECK_MASK = 1023; // Zeit nur alle 1024 Knoten pruefen

    private volatile long maxThinkingTimeMillis = 5_000;
    private volatile int maxDepth = 6;

    // Suchzustand (nur waehrend eines chooseMove-Aufrufs im Bot-Thread gueltig).
    private long deadline;
    private boolean timeUp;
    private long nodeCount;
    private Move[][] killerMoves;

    @Override
    public String name() {
        return "Bot";
    }

    @Override
    public void setMaxThinkingTimeMillis(long millis) {
        this.maxThinkingTimeMillis = Math.max(50, millis);
    }

    @Override
    public void setMaxDepth(int plies) {
        this.maxDepth = Math.max(1, plies);
    }

    @Override
    public Move chooseMove(Game game) {
        Board rootBoard = game.board().copy();
        List<Move> rootMoves = MoveGenerator.legalMoves(rootBoard);
        if (rootMoves.isEmpty()) return null;
        if (rootMoves.size() == 1) return rootMoves.get(0);

        deadline = System.currentTimeMillis() + maxThinkingTimeMillis;
        timeUp = false;
        nodeCount = 0;
        killerMoves = new Move[maxDepth + QUIESCENCE_MAX_PLY + 4][2];

        Move bestMove = rootMoves.get(0);
        int bestScore = -INF;
        boolean haveCompleteIteration = false;

        for (int depth = 1; depth <= maxDepth; depth++) {
            orderMoves(rootMoves, rootBoard, 0);

            Move iterationBest = null;
            int iterationBestScore = -INF;
            int alpha = -INF, beta = INF;
            boolean iterationComplete = true;

            for (Move move : rootMoves) {
                Board.Undo u = rootBoard.apply(move);
                int score = -negamax(rootBoard, depth - 1, -beta, -alpha, 1);
                rootBoard.undo(u);

                if (timeUp) {
                    iterationComplete = false;
                    break;
                }

                if (score > iterationBestScore) {
                    iterationBestScore = score;
                    iterationBest = move;
                }
                if (score > alpha) alpha = score;
            }

            if (iterationBest != null && (iterationComplete || !haveCompleteIteration)) {
                bestMove = iterationBest;
                bestScore = iterationBestScore;
                if (iterationComplete) haveCompleteIteration = true;

                rootMoves.remove(iterationBest);
                rootMoves.add(0, iterationBest);
            }

            if (timeUp) break;
            if (Math.abs(bestScore) >= MATE_SCORE - 200) break; // erzwungenes Matt gefunden
        }

        return bestMove;
    }

    // ================= Alpha-Beta =================

    private int negamax(Board board, int depth, int alpha, int beta, int ply) {
        if (checkTimeUp()) return 0;

        if (depth <= 0) {
            return quiescence(board, alpha, beta, ply, QUIESCENCE_MAX_PLY);
        }

        List<Move> moves = MoveGenerator.legalMoves(board);
        if (moves.isEmpty()) {
            boolean inCheck = MoveGenerator.isInCheck(board, board.sideToMove());
            return inCheck ? -(MATE_SCORE - ply) : 0;
        }

        orderMoves(moves, board, ply);

        int best = -INF;
        for (Move move : moves) {
            Board.Undo u = board.apply(move);
            int score = -negamax(board, depth - 1, -beta, -alpha, ply + 1);
            board.undo(u);

            if (timeUp) return best == -INF ? 0 : best;

            if (score > best) best = score;
            if (best > alpha) alpha = best;
            if (alpha >= beta) {
                if (!move.isCapture()) recordKiller(move, ply);
                break;
            }
        }
        return best;
    }

    private int quiescence(Board board, int alpha, int beta, int ply, int remainingPly) {
        if (checkTimeUp()) return 0;

        List<Move> moves = MoveGenerator.legalMoves(board);
        if (moves.isEmpty()) {
            boolean inCheck = MoveGenerator.isInCheck(board, board.sideToMove());
            return inCheck ? -(MATE_SCORE - ply) : 0;
        }

        int standPat = evaluate(board);
        if (standPat >= beta) return beta;
        if (standPat > alpha) alpha = standPat;
        if (remainingPly <= 0) return alpha;

        List<Move> tactical = moves.stream()
                .filter(m -> m.isCapture() || m.promotion() != null)
                .sorted((a, b) -> captureScore(b, board) - captureScore(a, board))
                .toList();

        for (Move move : tactical) {
            Board.Undo u = board.apply(move);
            int score = -quiescence(board, -beta, -alpha, ply + 1, remainingPly - 1);
            board.undo(u);

            if (timeUp) return alpha;

            if (score >= beta) return beta;
            if (score > alpha) alpha = score;
        }
        return alpha;
    }

    private boolean checkTimeUp() {
        nodeCount++;
        if (!timeUp && (nodeCount & NODE_CHECK_MASK) == 0 && System.currentTimeMillis() >= deadline) {
            timeUp = true;
        }
        return timeUp;
    }

    // ================= Bewertung =================

    private int evaluate(Board board) {
        int white = new BotGameAnalyzer(board).positionRating();
        return board.sideToMove() == PieceColor.WHITE ? white : -white;
    }

    // ================= Zug-Ordnung =================

    private void orderMoves(List<Move> moves, Board board, int ply) {
        Move[] killers = ply < killerMoves.length ? killerMoves[ply] : null;
        moves.sort((a, b) -> moveScore(b, board, killers) - moveScore(a, board, killers));
    }

    private int moveScore(Move move, Board board, Move[] killers) {
        if (move.isCapture()) return 10_000 + captureScore(move, board);
        if (move.promotion() != null) return 9_000;
        if (killers != null && (move.equals(killers[0]) || move.equals(killers[1]))) return 5_000;
        return 0;
    }

    /** MVV-LVA: wertvolles Schlagopfer zuerst, billiger Angreifer bevorzugt. */
    private int captureScore(Move move, Board board) {
        Piece captured = move.captured();
        Piece attacker = board.get(move.from());
        int capturedValue = captured != null ? captured.type().value() : PieceType.PAWN.value();
        int attackerValue = attacker != null ? attacker.type().value() : 0;
        return capturedValue * 10 - attackerValue;
    }

    private void recordKiller(Move move, int ply) {
        if (ply >= killerMoves.length) return;
        Move[] slot = killerMoves[ply];
        if (move.equals(slot[0])) return;
        slot[1] = slot[0];
        slot[0] = move;
    }
}
