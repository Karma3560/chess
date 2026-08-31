package ch.dsa.bot;

import ch.dsa.bot.common.PieceValue;
import ch.dsa.engine.Board;
import ch.dsa.engine.Piece;
import ch.dsa.engine.PieceColor;
import ch.dsa.engine.PieceType;
import ch.dsa.engine.Squares;

/**
 * Bewertet eine Stellung aus Sicht von Weiss (positiv = Weiss steht besser).
 *
 * <p>Neben Material und Figuren-Positionstabellen (siehe {@link PieceValue}) fliessen
 * einige leichte, aber wirkungsvolle Zusatzkriterien ein: Laeuferpaar, Doppel-/Isolani-
 * Bauern, Freibauern und ein einfacher Bauernschutz vor dem Koenig. Alle Zusatzterme
 * sind bewusst billig zu berechnen (ein einziger Durchlauf ueber das Brett, keine
 * zusaetzliche Zuggenerierung), damit die Bewertung an jedem Blattknoten der Suche
 * schnell bleibt.
 */
public class BotGameAnalyzer {
    public static final int MAX_VALUE = 250;

    private static final int BISHOP_PAIR_BONUS = 1;
    private static final int DOUBLED_PAWN_PENALTY = 1;
    private static final int ISOLATED_PAWN_PENALTY = 1;
    private static final int PASSED_PAWN_BASE = 1;
    private static final int PASSED_PAWN_STEP = 1;
    private static final int KING_SHIELD_BONUS = 1;

    private final Board board;

    public BotGameAnalyzer(Board board) {
        this.board = board;
    }

    public int positionRating() {
        int rating = 0;

        int whiteBishops = 0, blackBishops = 0;
        int whiteKing = -1, blackKing = -1;

        // [file][rank] Praesenz, fuer Doppel-/Isolani-/Freibauern-Erkennung.
        boolean[][] whitePawn = new boolean[8][8];
        boolean[][] blackPawn = new boolean[8][8];
        int[] whitePawnFiles = new int[8];
        int[] blackPawnFiles = new int[8];

        for (int i = 0; i < 64; i++) {
            Piece p = board.get(i);
            if (p == null) continue;

            int value = PieceValue.getValue(p.type(), i) + p.type().value();
            rating += (p.color() == PieceColor.WHITE) ? value : -value;

            int file = Squares.file(i);
            int rank = Squares.rank(i);
            switch (p.type()) {
                case PAWN -> {
                    if (p.color() == PieceColor.WHITE) {
                        whitePawn[file][rank] = true;
                        whitePawnFiles[file]++;
                    } else {
                        blackPawn[file][rank] = true;
                        blackPawnFiles[file]++;
                    }
                }
                case BISHOP -> {
                    if (p.color() == PieceColor.WHITE) whiteBishops++; else blackBishops++;
                }
                case KING -> {
                    if (p.color() == PieceColor.WHITE) whiteKing = i; else blackKing = i;
                }
                default -> { }
            }
        }

        if (whiteBishops >= 2) rating += BISHOP_PAIR_BONUS;
        if (blackBishops >= 2) rating -= BISHOP_PAIR_BONUS;

        rating += pawnStructureRating(whitePawn, blackPawn, whitePawnFiles, blackPawnFiles);
        rating += kingShieldRating(whiteKing, blackKing);

        return rating;
    }

    private int pawnStructureRating(boolean[][] whitePawn, boolean[][] blackPawn,
                                     int[] whitePawnFiles, int[] blackPawnFiles) {
        int rating = 0;

        for (int f = 0; f < 8; f++) {
            if (whitePawnFiles[f] > 1) rating -= DOUBLED_PAWN_PENALTY * (whitePawnFiles[f] - 1);
            if (blackPawnFiles[f] > 1) rating += DOUBLED_PAWN_PENALTY * (blackPawnFiles[f] - 1);

            boolean whiteHasNeighbor = (f > 0 && whitePawnFiles[f - 1] > 0) || (f < 7 && whitePawnFiles[f + 1] > 0);
            if (whitePawnFiles[f] > 0 && !whiteHasNeighbor) {
                rating -= ISOLATED_PAWN_PENALTY * whitePawnFiles[f];
            }
            boolean blackHasNeighbor = (f > 0 && blackPawnFiles[f - 1] > 0) || (f < 7 && blackPawnFiles[f + 1] > 0);
            if (blackPawnFiles[f] > 0 && !blackHasNeighbor) {
                rating += ISOLATED_PAWN_PENALTY * blackPawnFiles[f];
            }
        }

        // Weiss zieht Richtung rank 0 (siehe Squares-Doku): "vor" einem weissen Bauern
        // liegen kleinere rank-Werte, "vor" einem schwarzen Bauern groessere.
        for (int f = 0; f < 8; f++) {
            for (int r = 0; r < 8; r++) {
                if (whitePawn[f][r] && isPassed(blackPawn, f, r, -1)) {
                    rating += PASSED_PAWN_BASE + PASSED_PAWN_STEP * (6 - r);
                }
                if (blackPawn[f][r] && isPassed(whitePawn, f, r, 1)) {
                    rating -= PASSED_PAWN_BASE + PASSED_PAWN_STEP * (r - 1);
                }
            }
        }

        return rating;
    }

    /** Prueft, ob auf Datei {@code f}/den Nachbardateien in Vorwaertsrichtung {@code dir} ein gegnerischer Bauer steht. */
    private boolean isPassed(boolean[][] enemyPawn, int f, int r, int dir) {
        for (int nf = Math.max(0, f - 1); nf <= Math.min(7, f + 1); nf++) {
            int rr = r + dir;
            while (rr >= 0 && rr < 8) {
                if (enemyPawn[nf][rr]) return false;
                rr += dir;
            }
        }
        return true;
    }

    private int kingShieldRating(int whiteKing, int blackKing) {
        int rating = 0;
        if (whiteKing >= 0) rating += KING_SHIELD_BONUS * whiteShieldCount(whiteKing);
        if (blackKing >= 0) rating -= KING_SHIELD_BONUS * blackShieldCount(blackKing);
        return rating;
    }

    private int whiteShieldCount(int kingSquare) {
        int f = Squares.file(kingSquare);
        int r = Squares.rank(kingSquare);
        if (r < 5) return 0; // Koenig noch nicht in der Naehe der Grundreihe -> Bonus nicht aussagekraeftig
        int count = 0;
        for (int nf = Math.max(0, f - 1); nf <= Math.min(7, f + 1); nf++) {
            int shieldRank = r - 1;
            if (shieldRank >= 0) {
                Piece p = board.get(Squares.of(nf, shieldRank));
                if (p != null && p.color() == PieceColor.WHITE && p.type() == PieceType.PAWN) count++;
            }
        }
        return count;
    }

    private int blackShieldCount(int kingSquare) {
        int f = Squares.file(kingSquare);
        int r = Squares.rank(kingSquare);
        if (r > 2) return 0;
        int count = 0;
        for (int nf = Math.max(0, f - 1); nf <= Math.min(7, f + 1); nf++) {
            int shieldRank = r + 1;
            if (shieldRank < 8) {
                Piece p = board.get(Squares.of(nf, shieldRank));
                if (p != null && p.color() == PieceColor.BLACK && p.type() == PieceType.PAWN) count++;
            }
        }
        return count;
    }
}
