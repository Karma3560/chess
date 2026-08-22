package ch.dsa.engine;

/**
 * Hilfsfunktionen fuer Feld-Indizes.
 *
 * <p>Ein Feld ist eine Zahl 0..63. Es gilt:
 * <pre>
 *   file = 0..7  entspricht den Linien a..h
 *   rank = 0..7  ist der ZEILEN-INDEX VON OBEN:  rank 0 = 8. Reihe (schwarze Grundreihe),
 *                                                rank 7 = 1. Reihe (weisse Grundreihe)
 *   index = rank * 8 + file
 * </pre>
 * Damit ist Feld 0 = a8 (oben links) und Feld 63 = h1 (unten rechts).
 * Die angezeigte Reihenzahl ist {@code 8 - rank}.
 */
public final class Squares {

    private Squares() {
    }

    public static int of(int file, int rank) {
        return rank * 8 + file;
    }

    public static int file(int sq) {
        return sq & 7;
    }

    public static int rank(int sq) {
        return sq >> 3;
    }

    public static boolean valid(int file, int rank) {
        return file >= 0 && file < 8 && rank >= 0 && rank < 8;
    }

    public static char fileChar(int sq) {
        return (char) ('a' + file(sq));
    }

    /** Angezeigte Reihenzahl als Zeichen ('1'..'8'). */
    public static char rankChar(int sq) {
        return (char) ('0' + (8 - rank(sq)));
    }

    /** Feldname wie "e4". */
    public static String name(int sq) {
        return "" + fileChar(sq) + rankChar(sq);
    }

    /** Wandelt "e4" in einen Feld-Index. */
    public static int parse(String name) {
        int file = name.charAt(0) - 'a';
        int rankNumber = name.charAt(1) - '0';   // 1..8
        int rank = 8 - rankNumber;
        return of(file, rank);
    }
}
