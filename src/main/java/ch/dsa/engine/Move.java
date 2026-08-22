package ch.dsa.engine;

import java.util.Objects;

/**
 * Ein Zug. Enthaelt alles, was zum Ausfuehren und Rueckgaengigmachen noetig ist.
 *
 * <p>Zwei Zuege gelten als gleich, wenn Start, Ziel und Umwandlungsfigur
 * uebereinstimmen. Damit kann ein Bot einen Zug aus {@code game.legalMoves()}
 * bequem wiederfinden.
 */
public final class Move {

    public enum Castle { NONE, KINGSIDE, QUEENSIDE }

    private final int from;
    private final int to;
    private final PieceType promotion;   // null, wenn keine Umwandlung
    private final boolean enPassant;
    private final boolean doublePush;
    private final Castle castle;

    /** Geschlagene Figur (fuer Notation / 50-Zuege-Regel); null wenn nichts geschlagen wird. */
    Piece captured;
    /** In Standard-Algebraischer Notation (SAN), z. B. "Nf3+". Wird von {@link Game} gesetzt. */
    String san;

    private Move(int from, int to, PieceType promotion, boolean enPassant,
                 boolean doublePush, Castle castle) {
        this.from = from;
        this.to = to;
        this.promotion = promotion;
        this.enPassant = enPassant;
        this.doublePush = doublePush;
        this.castle = castle;
    }

    // ---- Fabrikmethoden fuer die verschiedenen Zugarten ----

    public static Move normal(int from, int to) {
        return new Move(from, to, null, false, false, Castle.NONE);
    }

    public static Move doublePush(int from, int to) {
        return new Move(from, to, null, false, true, Castle.NONE);
    }

    public static Move enPassant(int from, int to) {
        return new Move(from, to, null, true, false, Castle.NONE);
    }

    public static Move promotion(int from, int to, PieceType promo) {
        return new Move(from, to, promo, false, false, Castle.NONE);
    }

    public static Move castle(int from, int to, Castle side) {
        return new Move(from, to, null, false, false, side);
    }

    // ---- Getter ----

    public int from() { return from; }
    public int to() { return to; }
    public PieceType promotion() { return promotion; }
    public boolean isEnPassant() { return enPassant; }
    public boolean isDoublePush() { return doublePush; }
    public Castle castle() { return castle; }
    public boolean isCastle() { return castle != Castle.NONE; }
    public Piece captured() { return captured; }
    public boolean isCapture() { return captured != null; }

    /** Standard-Algebraische Notation (erst nach dem Erzeugen durch {@link Game} gesetzt). */
    public String san() { return san; }

    /** Koordinaten-Notation wie "e2e4" oder "e7e8q" (praktisch fuer Logs/Tests). */
    public String uci() {
        String s = Squares.name(from) + Squares.name(to);
        return promotion != null ? s + Character.toLowerCase(promotion.letter()) : s;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Move m)) return false;
        return from == m.from && to == m.to && promotion == m.promotion;
    }

    @Override
    public int hashCode() {
        return Objects.hash(from, to, promotion);
    }

    @Override
    public String toString() {
        return san != null ? san : uci();
    }
}
