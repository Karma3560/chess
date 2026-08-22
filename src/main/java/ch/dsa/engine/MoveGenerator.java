package ch.dsa.engine;

import java.util.ArrayList;
import java.util.List;

/**
 * Erzeugt Zuege und prueft Bedrohungen. Alle Methoden sind statisch und
 * arbeiten auf einem {@link Board}.
 *
 * <p>Vorgehen: Erst werden "pseudolegale" Zuege erzeugt (nach den Gangregeln
 * der Figuren), dann filtert {@link #legalMoves(Board)} jene heraus, nach denen
 * der eigene Koenig im Schach staende.
 */
public final class MoveGenerator {

    private MoveGenerator() {
    }

    // Bewegungsrichtungen als {dFile, dRank}.
    private static final int[][] KNIGHT_DIRS = {
            {1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}
    };
    private static final int[][] KING_DIRS = {
            {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}
    };
    private static final int[][] BISHOP_DIRS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final int[][] ROOK_DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    // ================= oeffentliche API =================

    /** Alle legalen Zuege der Seite, die am Zug ist. */
    public static List<Move> legalMoves(Board board) {
        PieceColor us = board.sideToMove();
        List<Move> pseudo = pseudoLegalMoves(board, us);
        List<Move> legal = new ArrayList<>(pseudo.size());
        for (Move m : pseudo) {
            Board.Undo u = board.apply(m);
            if (!isInCheck(board, us)) {
                legal.add(m);
            }
            board.undo(u);
        }
        return legal;
    }

    /** Steht der Koenig der Farbe {@code color} gerade im Schach? */
    public static boolean isInCheck(Board board, PieceColor color) {
        int king = kingSquare(board, color);
        return king >= 0 && isSquareAttacked(board, king, color.opposite());
    }

    /** Hat die Seite am Zug ueberhaupt noch einen legalen Zug? (fuer Matt/Patt). */
    public static boolean hasAnyLegalMove(Board board) {
        PieceColor us = board.sideToMove();
        for (Move m : pseudoLegalMoves(board, us)) {
            Board.Undo u = board.apply(m);
            boolean ok = !isInCheck(board, us);
            board.undo(u);
            if (ok) return true;
        }
        return false;
    }

    public static int kingSquare(Board board, PieceColor color) {
        for (int sq = 0; sq < 64; sq++) {
            Piece p = board.get(sq);
            if (p != null && p.color() == color && p.type() == PieceType.KING) {
                return sq;
            }
        }
        return -1;
    }

    // ================= pseudolegale Zuege =================

    public static List<Move> pseudoLegalMoves(Board board, PieceColor us) {
        List<Move> moves = new ArrayList<>(48);
        for (int sq = 0; sq < 64; sq++) {
            Piece p = board.get(sq);
            if (p == null || p.color() != us) continue;
            switch (p.type()) {
                case PAWN -> pawnMoves(board, sq, us, moves);
                case KNIGHT -> stepMoves(board, sq, us, KNIGHT_DIRS, moves);
                case KING -> {
                    stepMoves(board, sq, us, KING_DIRS, moves);
                    castleMoves(board, sq, us, moves);
                }
                case BISHOP -> slideMoves(board, sq, us, BISHOP_DIRS, moves);
                case ROOK -> slideMoves(board, sq, us, ROOK_DIRS, moves);
                case QUEEN -> {
                    slideMoves(board, sq, us, BISHOP_DIRS, moves);
                    slideMoves(board, sq, us, ROOK_DIRS, moves);
                }
            }
        }
        return moves;
    }

    private static void pawnMoves(Board board, int sq, PieceColor us, List<Move> moves) {
        int f = Squares.file(sq);
        int r = Squares.rank(sq);
        int dir = us == PieceColor.WHITE ? -1 : 1;   // Richtung im rank-Index (Weiss zieht nach oben)
        int startRank = us == PieceColor.WHITE ? 6 : 1;
        int promoRank = us == PieceColor.WHITE ? 0 : 7;

        int oneR = r + dir;
        if (oneR >= 0 && oneR < 8) {
            int one = Squares.of(f, oneR);
            if (board.get(one) == null) {
                if (oneR == promoRank) addPromotions(sq, one, null, moves);
                else moves.add(Move.normal(sq, one));

                // Doppelschritt.
                int twoR = r + 2 * dir;
                if (r == startRank && board.get(Squares.of(f, twoR)) == null) {
                    moves.add(Move.doublePush(sq, Squares.of(f, twoR)));
                }
            }

            // Schlagzuege (auch En passant).
            for (int df = -1; df <= 1; df += 2) {
                int nf = f + df;
                if (nf < 0 || nf >= 8) continue;
                int t = Squares.of(nf, oneR);
                Piece tp = board.get(t);
                if (tp != null && tp.color() != us) {
                    if (oneR == promoRank) addPromotions(sq, t, tp, moves);
                    else {
                        Move mv = Move.normal(sq, t);
                        mv.captured = tp;
                        moves.add(mv);
                    }
                } else if (t == board.enPassantSquare()) {
                    Move mv = Move.enPassant(sq, t);
                    int capSq = us == PieceColor.WHITE ? t + 8 : t - 8;
                    mv.captured = board.get(capSq);
                    moves.add(mv);
                }
            }
        }
    }

    private static void addPromotions(int from, int to, Piece captured, List<Move> moves) {
        PieceType[] options = {PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT};
        for (PieceType promo : options) {
            Move mv = Move.promotion(from, to, promo);
            mv.captured = captured;
            moves.add(mv);
        }
    }

    /** Springer und Koenig: genau ein Schritt je Richtung. */
    private static void stepMoves(Board board, int sq, PieceColor us, int[][] dirs, List<Move> moves) {
        int f = Squares.file(sq), r = Squares.rank(sq);
        for (int[] d : dirs) {
            int nf = f + d[0], nr = r + d[1];
            if (!Squares.valid(nf, nr)) continue;
            int t = Squares.of(nf, nr);
            Piece tp = board.get(t);
            if (tp == null) {
                moves.add(Move.normal(sq, t));
            } else if (tp.color() != us) {
                Move mv = Move.normal(sq, t);
                mv.captured = tp;
                moves.add(mv);
            }
        }
    }

    /** Laeufer, Turm, Dame: gleiten bis Rand oder Figur. */
    private static void slideMoves(Board board, int sq, PieceColor us, int[][] dirs, List<Move> moves) {
        int f = Squares.file(sq), r = Squares.rank(sq);
        for (int[] d : dirs) {
            int nf = f + d[0], nr = r + d[1];
            while (Squares.valid(nf, nr)) {
                int t = Squares.of(nf, nr);
                Piece tp = board.get(t);
                if (tp == null) {
                    moves.add(Move.normal(sq, t));
                } else {
                    if (tp.color() != us) {
                        Move mv = Move.normal(sq, t);
                        mv.captured = tp;
                        moves.add(mv);
                    }
                    break; // Figur blockiert die Linie
                }
                nf += d[0];
                nr += d[1];
            }
        }
    }

    private static void castleMoves(Board board, int kingSq, PieceColor us, List<Move> moves) {
        int home = us == PieceColor.WHITE ? 60 : 4;
        if (kingSq != home) return;                    // Koenig nicht auf Grundfeld
        if (isSquareAttacked(board, home, us.opposite())) return; // im Schach keine Rochade

        PieceColor enemy = us.opposite();
        if (us == PieceColor.WHITE) {
            if (board.canCastleKingside(us)
                    && board.get(61) == null && board.get(62) == null
                    && isRook(board, 63, us)
                    && !isSquareAttacked(board, 61, enemy) && !isSquareAttacked(board, 62, enemy)) {
                moves.add(Move.castle(60, 62, Move.Castle.KINGSIDE));
            }
            if (board.canCastleQueenside(us)
                    && board.get(59) == null && board.get(58) == null && board.get(57) == null
                    && isRook(board, 56, us)
                    && !isSquareAttacked(board, 59, enemy) && !isSquareAttacked(board, 58, enemy)) {
                moves.add(Move.castle(60, 58, Move.Castle.QUEENSIDE));
            }
        } else {
            if (board.canCastleKingside(us)
                    && board.get(5) == null && board.get(6) == null
                    && isRook(board, 7, us)
                    && !isSquareAttacked(board, 5, enemy) && !isSquareAttacked(board, 6, enemy)) {
                moves.add(Move.castle(4, 6, Move.Castle.KINGSIDE));
            }
            if (board.canCastleQueenside(us)
                    && board.get(3) == null && board.get(2) == null && board.get(1) == null
                    && isRook(board, 0, us)
                    && !isSquareAttacked(board, 3, enemy) && !isSquareAttacked(board, 2, enemy)) {
                moves.add(Move.castle(4, 2, Move.Castle.QUEENSIDE));
            }
        }
    }

    private static boolean isRook(Board board, int sq, PieceColor us) {
        Piece p = board.get(sq);
        return p != null && p.color() == us && p.type() == PieceType.ROOK;
    }

    // ================= Bedrohung =================

    /** Wird {@code sq} von mindestens einer Figur der Farbe {@code by} angegriffen? */
    public static boolean isSquareAttacked(Board board, int sq, PieceColor by) {
        int f = Squares.file(sq), r = Squares.rank(sq);

        // Bauern: ein Bauer von {by} greift diagonal "vorwaerts" an.
        int pawnFromRank = by == PieceColor.WHITE ? r + 1 : r - 1;
        if (pawnFromRank >= 0 && pawnFromRank < 8) {
            for (int df = -1; df <= 1; df += 2) {
                int nf = f + df;
                if (nf < 0 || nf >= 8) continue;
                Piece p = board.get(Squares.of(nf, pawnFromRank));
                if (p != null && p.color() == by && p.type() == PieceType.PAWN) return true;
            }
        }

        // Springer.
        for (int[] d : KNIGHT_DIRS) {
            int nf = f + d[0], nr = r + d[1];
            if (!Squares.valid(nf, nr)) continue;
            Piece p = board.get(Squares.of(nf, nr));
            if (p != null && p.color() == by && p.type() == PieceType.KNIGHT) return true;
        }

        // Gegnerischer Koenig.
        for (int[] d : KING_DIRS) {
            int nf = f + d[0], nr = r + d[1];
            if (!Squares.valid(nf, nr)) continue;
            Piece p = board.get(Squares.of(nf, nr));
            if (p != null && p.color() == by && p.type() == PieceType.KING) return true;
        }

        // Diagonale: Laeufer / Dame.
        if (slideAttack(board, f, r, BISHOP_DIRS, by, PieceType.BISHOP)) return true;
        // Gerade: Turm / Dame.
        if (slideAttack(board, f, r, ROOK_DIRS, by, PieceType.ROOK)) return true;

        return false;
    }

    private static boolean slideAttack(Board board, int f, int r, int[][] dirs,
                                       PieceColor by, PieceType slider) {
        for (int[] d : dirs) {
            int nf = f + d[0], nr = r + d[1];
            while (Squares.valid(nf, nr)) {
                Piece p = board.get(Squares.of(nf, nr));
                if (p != null) {
                    if (p.color() == by && (p.type() == slider || p.type() == PieceType.QUEEN)) {
                        return true;
                    }
                    break;
                }
                nf += d[0];
                nr += d[1];
            }
        }
        return false;
    }
}
