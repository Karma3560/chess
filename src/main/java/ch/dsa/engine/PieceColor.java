package ch.dsa.engine;

/** Farbe einer Figur bzw. der Spieler am Zug. */
public enum PieceColor {
    WHITE('w'),
    BLACK('b');

    private final char code;

    PieceColor(char code) {
        this.code = code;
    }

    /** Kurzcode 'w' / 'b' (u. a. fuer die SVG-Dateinamen). */
    public char code() {
        return code;
    }

    /** Die jeweils andere Farbe. */
    public PieceColor opposite() {
        return this == WHITE ? BLACK : WHITE;
    }

    public boolean isWhite() {
        return this == WHITE;
    }
}
