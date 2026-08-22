package ch.dsa.engine;

/** Aktueller Zustand einer Partie. */
public record GameResult(Type type, PieceColor winner) {

    public enum Type {
        ONGOING,          // Partie laeuft
        CHECK,            // Seite am Zug steht im Schach (Partie laeuft weiter)
        CHECKMATE,        // Matt -> winner ist gesetzt
        STALEMATE,        // Patt -> Remis
        DRAW_FIFTY,       // 50-Zuege-Regel -> Remis
        DRAW_REPETITION,  // dreifache Stellungswiederholung -> Remis
        DRAW_MATERIAL     // ungenuegendes Material -> Remis
    }

    public boolean isGameOver() {
        return type != Type.ONGOING && type != Type.CHECK;
    }

    public boolean isDraw() {
        return type == Type.STALEMATE || type == Type.DRAW_FIFTY
                || type == Type.DRAW_REPETITION || type == Type.DRAW_MATERIAL;
    }

    /** Menschlich lesbarer Text fuer die Statusanzeige. */
    public String describe() {
        return switch (type) {
            case ONGOING -> (winner == null ? "" : "");
            case CHECK -> "Schach!";
            case CHECKMATE -> "Schachmatt – " + (winner == PieceColor.WHITE ? "Weiss" : "Schwarz") + " gewinnt";
            case STALEMATE -> "Patt – Remis";
            case DRAW_FIFTY -> "Remis (50-Züge-Regel)";
            case DRAW_REPETITION -> "Remis (Stellungswiederholung)";
            case DRAW_MATERIAL -> "Remis (ungenügendes Material)";
        };
    }
}
