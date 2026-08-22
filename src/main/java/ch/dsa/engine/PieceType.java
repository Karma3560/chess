package ch.dsa.engine;

/** Figurenart mit dem Standard-Buchstaben (fuer SAN-Notation und FEN). */
public enum PieceType {
    PAWN('P'),
    KNIGHT('N'),
    BISHOP('B'),
    ROOK('R'),
    QUEEN('Q'),
    KING('K');

    private final char letter;

    PieceType(char letter) {
        this.letter = letter;
    }

    /** Grossbuchstabe, z. B. 'N' fuer den Springer. */
    public char letter() {
        return letter;
    }

    /** Naeherungswert in Bauerneinheiten (praktisch fuer einen Bot als Startpunkt). */
    public int value() {
        return switch (this) {
            case PAWN -> 1;
            case KNIGHT, BISHOP -> 3;
            case ROOK -> 5;
            case QUEEN -> 9;
            case KING -> 0; // der Koenig wird nicht materiell bewertet
        };
    }

    public static PieceType fromLetter(char c) {
        return switch (Character.toUpperCase(c)) {
            case 'P' -> PAWN;
            case 'N' -> KNIGHT;
            case 'B' -> BISHOP;
            case 'R' -> ROOK;
            case 'Q' -> QUEEN;
            case 'K' -> KING;
            default -> throw new IllegalArgumentException("Unbekannte Figur: " + c);
        };
    }
}
