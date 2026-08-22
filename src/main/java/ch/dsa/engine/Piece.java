package ch.dsa.engine;

/**
 * Eine Figur: Farbe + Art. Unveraenderlich (record), daher problemlos teilbar.
 */
public record Piece(PieceColor color, PieceType type) {

    /** Code fuer die SVG-Datei, z. B. "wN" fuer den weissen Springer. */
    public String assetCode() {
        return "" + color.code() + type.letter();
    }

    /** FEN-Zeichen: Weiss = Grossbuchstabe, Schwarz = Kleinbuchstabe. */
    public char fenChar() {
        char l = type.letter();
        return color == PieceColor.WHITE ? l : Character.toLowerCase(l);
    }

    public static Piece fromFenChar(char c) {
        PieceColor color = Character.isUpperCase(c) ? PieceColor.WHITE : PieceColor.BLACK;
        return new Piece(color, PieceType.fromLetter(c));
    }
}
