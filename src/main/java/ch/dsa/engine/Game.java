package ch.dsa.engine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Die zentrale Schnittstelle fuer Oberflaeche UND Bot.
 *
 * <p>Ein {@code Game} verwaltet die aktuelle Stellung, die Zughistorie und den
 * Partiestatus. Typische Nutzung durch einen Bot:
 * <pre>
 *   for (Move m : game.legalMoves()) {
 *       game.makeMove(m);
 *       // ... Stellung bewerten ...
 *       game.undoMove();
 *   }
 * </pre>
 *
 * Die von {@link #legalMoves()} gelieferten Zuege sind garantiert legal und
 * tragen bereits ihre SAN-Notation (z. B. "Nf3+").
 */
public final class Game {

    private Board board;
    private final Deque<Move> history = new ArrayDeque<>();
    private final Deque<Board.Undo> undos = new ArrayDeque<>();
    private final Map<String, Integer> repetition = new HashMap<>();

    private List<Move> legalCache;      // wird bei jeder Stellungsaenderung neu berechnet
    private GameResult resultCache;

    public Game() {
        this.board = Board.initial();
        seedRepetition();
        recompute();
    }

    // ---- Zustand ----

    public Board board() {
        return board;
    }

    public PieceColor sideToMove() {
        return board.sideToMove();
    }

    /** Alle legalen Zuege der Seite am Zug (mit gesetzter SAN-Notation). */
    public List<Move> legalMoves() {
        if (legalCache == null) {
            legalCache = MoveGenerator.legalMoves(board);
            for (Move m : legalCache) {
                m.san = san(m, legalCache);
            }
        }
        return legalCache;
    }

    /** Legale Zuege, die von einem bestimmten Feld ausgehen (praktisch fuer die Oberflaeche). */
    public List<Move> legalMovesFrom(int from) {
        List<Move> result = new ArrayList<>();
        for (Move m : legalMoves()) {
            if (m.from() == from) result.add(m);
        }
        return result;
    }

    public GameResult result() {
        return resultCache;
    }

    public boolean isGameOver() {
        return resultCache.isGameOver();
    }

    public boolean isInCheck() {
        return MoveGenerator.isInCheck(board, board.sideToMove());
    }

    /** Gespielte Zuege in Reihenfolge (aeltester zuerst). */
    public List<Move> history() {
        List<Move> list = new ArrayList<>(history.size());
        history.descendingIterator().forEachRemaining(list::add);
        return list;
    }

    public String fen() {
        return board.toFen();
    }

    // ---- Zuege spielen ----

    /**
     * Fuehrt einen Zug aus. Es wird der passende legale Zug gesucht (Vergleich ueber
     * Start, Ziel und Umwandlung), damit auch ein selbst gebauter {@link Move} funktioniert.
     *
     * @return true, wenn der Zug legal war und ausgefuehrt wurde
     */
    public boolean makeMove(Move move) {
        Move legal = matchLegal(move);
        if (legal == null) return false;

        Board.Undo u = board.apply(legal);
        history.push(legal);
        undos.push(u);
        repetition.merge(board.positionKey(), 1, Integer::sum);
        recompute();
        return true;
    }

    /** Bequeme Variante ueber Feld-Indizes (Umwandlung optional, Standard = Dame). */
    public boolean makeMove(int from, int to, PieceType promotion) {
        for (Move m : legalMoves()) {
            if (m.from() == from && m.to() == to && m.promotion() == promotion) {
                return makeMove(m);
            }
        }
        return false;
    }

    /** Nimmt den letzten Zug zurueck. */
    public boolean undoMove() {
        if (history.isEmpty()) return false;
        String key = board.positionKey();
        Integer c = repetition.get(key);
        if (c != null) {
            if (c <= 1) repetition.remove(key);
            else repetition.put(key, c - 1);
        }
        board.undo(undos.pop());
        history.pop();
        recompute();
        return true;
    }

    // ---- Neu / laden ----

    public void newGame() {
        loadFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1");
    }

    public void loadFen(String fen) {
        board = Board.fromFen(fen);
        history.clear();
        undos.clear();
        repetition.clear();
        seedRepetition();
        recompute();
    }

    /** Unabhaengige Kopie fuer Bot-Berechnungen (der Bot darf frei make/undo aufrufen). */
    public Game copy() {
        Game g = new Game();
        g.board = board.copy();
        g.history.clear();
        g.undos.clear();
        g.repetition.clear();
        g.repetition.putAll(repetition);
        g.recompute();
        return g;
    }

    // ================= intern =================

    private void seedRepetition() {
        repetition.merge(board.positionKey(), 1, Integer::sum);
    }

    private Move matchLegal(Move move) {
        for (Move m : legalMoves()) {
            if (m.equals(move)) return m;
        }
        return null;
    }

    private void recompute() {
        legalCache = null;
        List<Move> legal = legalMoves();
        PieceColor us = board.sideToMove();

        if (legal.isEmpty()) {
            if (MoveGenerator.isInCheck(board, us)) {
                resultCache = new GameResult(GameResult.Type.CHECKMATE, us.opposite());
            } else {
                resultCache = new GameResult(GameResult.Type.STALEMATE, null);
            }
            return;
        }
        if (board.halfmoveClock() >= 100) {
            resultCache = new GameResult(GameResult.Type.DRAW_FIFTY, null);
            return;
        }
        if (repetition.getOrDefault(board.positionKey(), 0) >= 3) {
            resultCache = new GameResult(GameResult.Type.DRAW_REPETITION, null);
            return;
        }
        if (insufficientMaterial()) {
            resultCache = new GameResult(GameResult.Type.DRAW_MATERIAL, null);
            return;
        }
        if (MoveGenerator.isInCheck(board, us)) {
            resultCache = new GameResult(GameResult.Type.CHECK, null);
        } else {
            resultCache = new GameResult(GameResult.Type.ONGOING, null);
        }
    }

    private boolean insufficientMaterial() {
        int knights = 0, bishops = 0;
        boolean bishopLight = false, bishopDark = false;
        for (int sq = 0; sq < 64; sq++) {
            Piece p = board.get(sq);
            if (p == null) continue;
            switch (p.type()) {
                case PAWN, ROOK, QUEEN -> { return false; } // damit ist Matt moeglich
                case KNIGHT -> knights++;
                case BISHOP -> {
                    bishops++;
                    if (((Squares.file(sq) + Squares.rank(sq)) & 1) == 0) bishopLight = true;
                    else bishopDark = true;
                }
                case KING -> { }
            }
        }
        int minors = knights + bishops;
        if (minors <= 1) return true;                       // K, K+S, K+L gegen K
        if (knights == 0 && !(bishopLight && bishopDark)) {
            return true;                                    // nur Laeufer, alle gleiche Feldfarbe
        }
        return false;
    }

    // ---- SAN (Standard-Algebraische Notation) ----

    private String san(Move m, List<Move> legal) {
        if (m.castle() == Move.Castle.KINGSIDE) return withCheckSuffix(m, "O-O");
        if (m.castle() == Move.Castle.QUEENSIDE) return withCheckSuffix(m, "O-O-O");

        Piece mover = board.get(m.from());
        PieceType type = mover.type();
        StringBuilder sb = new StringBuilder();

        if (type == PieceType.PAWN) {
            if (m.isCapture() || m.isEnPassant()) {
                sb.append(Squares.fileChar(m.from())).append('x');
            }
            sb.append(Squares.name(m.to()));
            if (m.promotion() != null) sb.append('=').append(m.promotion().letter());
        } else {
            sb.append(type.letter());
            sb.append(disambiguation(m, type, legal));
            if (m.isCapture()) sb.append('x');
            sb.append(Squares.name(m.to()));
        }
        return withCheckSuffix(m, sb.toString());
    }

    /** Zusatzangabe (Linie/Reihe), falls eine gleichartige Figur dasselbe Feld erreichen koennte. */
    private String disambiguation(Move m, PieceType type, List<Move> legal) {
        boolean needFile = false, needRank = false, ambiguous = false;
        for (Move o : legal) {
            if (o == m || o.to() != m.to()) continue;
            Piece op = board.get(o.from());
            if (op == null || op.type() != type) continue;
            ambiguous = true;
            if (Squares.file(o.from()) == Squares.file(m.from())) needFile = true;
            if (Squares.rank(o.from()) == Squares.rank(m.from())) needRank = true;
        }
        if (!ambiguous) return "";
        if (!needFile) return String.valueOf(Squares.fileChar(m.from()));
        if (!needRank) return String.valueOf(Squares.rankChar(m.from()));
        return Squares.name(m.from());
    }

    private String withCheckSuffix(Move m, String base) {
        Board.Undo u = board.apply(m);
        PieceColor opp = board.sideToMove();
        String suffix = "";
        if (MoveGenerator.isInCheck(board, opp)) {
            suffix = MoveGenerator.hasAnyLegalMove(board) ? "+" : "#";
        }
        board.undo(u);
        return base + suffix;
    }
}
