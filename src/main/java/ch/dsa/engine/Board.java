package ch.dsa.engine;

import java.util.Arrays;

/**
 * Reine Stellungsdarstellung: welche Figur steht wo, wer ist am Zug,
 * Rochaderechte, En-passant-Feld und die beiden Zugzaehler.
 *
 * <p>{@link #apply(Move)} veraendert das Brett und liefert ein {@link Undo}-Objekt,
 * mit dem {@link #undo(Undo)} den Zug exakt zuruecknimmt. So kann ein Bot beliebig
 * tief probieren, ohne die Stellung zu zerstoeren.
 */
public final class Board {

    private final Piece[] squares = new Piece[64];
    private PieceColor sideToMove = PieceColor.WHITE;

    // Rochaderechte (ob theoretisch noch erlaubt, unabhaengig von aktueller Bedrohung).
    private boolean whiteKingside = true;
    private boolean whiteQueenside = true;
    private boolean blackKingside = true;
    private boolean blackQueenside = true;

    private int enPassantSquare = -1;   // Zielfeld eines moeglichen En-passant-Schlags, sonst -1
    private int halfmoveClock = 0;      // Halbzuege seit letztem Schlag/Bauernzug (50-Zuege-Regel)
    private int fullmoveNumber = 1;

    public static Board initial() {
        return fromFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1");
    }

    // ---- einfache Zugriffe ----

    public Piece get(int sq) { return squares[sq]; }
    public void set(int sq, Piece p) { squares[sq] = p; }

    public PieceColor sideToMove() { return sideToMove; }
    public int enPassantSquare() { return enPassantSquare; }
    public int halfmoveClock() { return halfmoveClock; }
    public int fullmoveNumber() { return fullmoveNumber; }

    public boolean canCastleKingside(PieceColor c) {
        return c == PieceColor.WHITE ? whiteKingside : blackKingside;
    }

    public boolean canCastleQueenside(PieceColor c) {
        return c == PieceColor.WHITE ? whiteQueenside : blackQueenside;
    }

    // ---- Zug ausfuehren / zuruecknehmen ----

    /** Speichert alles, was zum Zuruecknehmen eines Zuges gebraucht wird. */
    public static final class Undo {
        int[] sq;
        Piece[] prev;
        PieceColor side;
        boolean wK, wQ, bK, bQ;
        int ep, half, full;
    }

    public Undo apply(Move m) {
        Undo u = new Undo();
        u.side = sideToMove;
        u.wK = whiteKingside; u.wQ = whiteQueenside;
        u.bK = blackKingside; u.bQ = blackQueenside;
        u.ep = enPassantSquare; u.half = halfmoveClock; u.full = fullmoveNumber;

        int[] idx = new int[4];
        Piece[] prev = new Piece[4];
        int n = 0;

        Piece mover = squares[m.from()];
        PieceColor color = mover.color();
        boolean capture = squares[m.to()] != null || m.isEnPassant();

        // En passant: geschlagener Bauer steht NICHT auf dem Zielfeld.
        if (m.isEnPassant()) {
            int cap = color == PieceColor.WHITE ? m.to() + 8 : m.to() - 8;
            idx[n] = cap; prev[n] = squares[cap]; squares[cap] = null; n++;
        }

        // Startfeld raeumen.
        idx[n] = m.from(); prev[n] = squares[m.from()]; squares[m.from()] = null; n++;

        // Zielfeld setzen (ggf. mit Umwandlung).
        idx[n] = m.to(); prev[n] = squares[m.to()];
        squares[m.to()] = m.promotion() != null ? new Piece(color, m.promotion()) : mover;
        n++;

        // Turm bei Rochade mitziehen.
        if (m.castle() == Move.Castle.KINGSIDE) {
            int rf = color == PieceColor.WHITE ? 63 : 7;
            int rt = color == PieceColor.WHITE ? 61 : 5;
            idx[n] = rf; prev[n] = squares[rf]; Piece rook = squares[rf]; squares[rf] = null; n++;
            idx[n] = rt; prev[n] = squares[rt]; squares[rt] = rook; n++;
        } else if (m.castle() == Move.Castle.QUEENSIDE) {
            int rf = color == PieceColor.WHITE ? 56 : 0;
            int rt = color == PieceColor.WHITE ? 59 : 3;
            idx[n] = rf; prev[n] = squares[rf]; Piece rook = squares[rf]; squares[rf] = null; n++;
            idx[n] = rt; prev[n] = squares[rt]; squares[rt] = rook; n++;
        }

        u.sq = Arrays.copyOf(idx, n);
        u.prev = Arrays.copyOf(prev, n);

        // En-passant-Feld nur nach Doppelschritt setzen.
        enPassantSquare = m.isDoublePush()
                ? (color == PieceColor.WHITE ? m.to() + 8 : m.to() - 8)
                : -1;

        // Zaehler aktualisieren.
        if (mover.type() == PieceType.PAWN || capture) halfmoveClock = 0;
        else halfmoveClock++;
        if (color == PieceColor.BLACK) fullmoveNumber++;

        // Rochaderechte aktualisieren (Koenig-/Turmzug oder geschlagener Turm auf Grundfeld).
        if (mover.type() == PieceType.KING) {
            if (color == PieceColor.WHITE) { whiteKingside = false; whiteQueenside = false; }
            else { blackKingside = false; blackQueenside = false; }
        }
        if (m.from() == 63 || m.to() == 63) whiteKingside = false;
        if (m.from() == 56 || m.to() == 56) whiteQueenside = false;
        if (m.from() == 7 || m.to() == 7) blackKingside = false;
        if (m.from() == 0 || m.to() == 0) blackQueenside = false;

        sideToMove = color.opposite();
        return u;
    }

    public void undo(Undo u) {
        for (int k = u.sq.length - 1; k >= 0; k--) {
            squares[u.sq[k]] = u.prev[k];
        }
        sideToMove = u.side;
        whiteKingside = u.wK; whiteQueenside = u.wQ;
        blackKingside = u.bK; blackQueenside = u.bQ;
        enPassantSquare = u.ep; halfmoveClock = u.half; fullmoveNumber = u.full;
    }

    // ---- Kopie ----

    public Board copy() {
        Board b = new Board();
        System.arraycopy(squares, 0, b.squares, 0, 64);
        b.sideToMove = sideToMove;
        b.whiteKingside = whiteKingside; b.whiteQueenside = whiteQueenside;
        b.blackKingside = blackKingside; b.blackQueenside = blackQueenside;
        b.enPassantSquare = enPassantSquare;
        b.halfmoveClock = halfmoveClock; b.fullmoveNumber = fullmoveNumber;
        return b;
    }

    // ---- FEN ----

    /**
     * Stellungs-Schluessel fuer die Stellungswiederholung: die ersten vier
     * FEN-Felder (Figuren, Farbe, Rochade, En passant) ohne die Zugzaehler.
     */
    public String positionKey() {
        String fen = toFen();
        int cut = fen.lastIndexOf(' ', fen.lastIndexOf(' ') - 1); // vor halfmove/fullmove
        return fen.substring(0, cut);
    }

    public String toFen() {
        StringBuilder sb = new StringBuilder();
        for (int rank = 0; rank < 8; rank++) {
            int empty = 0;
            for (int file = 0; file < 8; file++) {
                Piece p = squares[Squares.of(file, rank)];
                if (p == null) {
                    empty++;
                } else {
                    if (empty > 0) { sb.append(empty); empty = 0; }
                    sb.append(p.fenChar());
                }
            }
            if (empty > 0) sb.append(empty);
            if (rank < 7) sb.append('/');
        }
        sb.append(' ').append(sideToMove == PieceColor.WHITE ? 'w' : 'b');

        sb.append(' ');
        String castle = "" +
                (whiteKingside ? "K" : "") + (whiteQueenside ? "Q" : "") +
                (blackKingside ? "k" : "") + (blackQueenside ? "q" : "");
        sb.append(castle.isEmpty() ? "-" : castle);

        sb.append(' ').append(enPassantSquare < 0 ? "-" : Squares.name(enPassantSquare));
        sb.append(' ').append(halfmoveClock);
        sb.append(' ').append(fullmoveNumber);
        return sb.toString();
    }

    public static Board fromFen(String fen) {
        Board b = new Board();
        String[] parts = fen.trim().split("\\s+");
        String placement = parts[0];

        int rank = 0, file = 0;
        for (int i = 0; i < placement.length(); i++) {
            char c = placement.charAt(i);
            if (c == '/') { rank++; file = 0; }
            else if (Character.isDigit(c)) { file += c - '0'; }
            else { b.squares[Squares.of(file, rank)] = Piece.fromFenChar(c); file++; }
        }

        b.sideToMove = (parts.length > 1 && parts[1].equals("b")) ? PieceColor.BLACK : PieceColor.WHITE;

        String castle = parts.length > 2 ? parts[2] : "-";
        b.whiteKingside = castle.contains("K");
        b.whiteQueenside = castle.contains("Q");
        b.blackKingside = castle.contains("k");
        b.blackQueenside = castle.contains("q");

        b.enPassantSquare = (parts.length > 3 && !parts[3].equals("-")) ? Squares.parse(parts[3]) : -1;
        b.halfmoveClock = parts.length > 4 ? Integer.parseInt(parts[4]) : 0;
        b.fullmoveNumber = parts.length > 5 ? Integer.parseInt(parts[5]) : 1;
        return b;
    }
}
