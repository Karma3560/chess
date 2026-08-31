package ch.dsa.bot;

import ch.dsa.engine.Game;
import ch.dsa.engine.Move;

/**
 * Schnittstelle fuer einen Schachbot.
 *
 * <p>=== HIER HAENGST DU DEINEN EIGENEN BOT EIN ===
 *
 * <p>Erstelle eine neue Klasse, die dieses Interface implementiert, z. B.:
 * <pre>
 * public class MeinBot implements ChessBot {
 *     public String name() { return "MeinBot"; }
 *
 *     public Move chooseMove(Game game) {
 *         // 'game' ist eine KOPIE der echten Partie – du darfst darauf frei
 *         // game.makeMove(...) / game.undoMove() aufrufen, um Varianten zu testen.
 *         // Gib am Ende einen Zug aus game.legalMoves() zurueck.
 *         ...
 *     }
 * }
 * </pre>
 *
 * Danach in {@link ch.dsa.ChessApp} den {@code RandomBot} durch deinen Bot ersetzen
 * (dort ist die Stelle markiert).
 */
public interface IChessBot {

    /** Anzeigename fuer die Oberflaeche. */
    String name();

    /**
     * Waehlt den Zug fuer die Seite, die in {@code game} am Zug ist.
     *
     * @param game unabhaengige Kopie der Partie – Aenderungen wirken sich nicht auf das
     *             echte Brett aus. Nuetzliche Methoden:
     *             <ul>
     *               <li>{@code game.legalMoves()} – alle erlaubten Zuege</li>
     *               <li>{@code game.makeMove(move)} / {@code game.undoMove()} – probieren</li>
     *               <li>{@code game.sideToMove()} – welche Farbe am Zug ist</li>
     *               <li>{@code game.board().get(feld)} – Figur auf einem Feld</li>
     *               <li>{@code game.result()} – Matt/Patt/Remis-Status</li>
     *             </ul>
     * @return ein legaler Zug; niemals {@code null}, solange legale Zuege existieren
     */
    Move chooseMove(Game game);

    /**
     * Maximale Bedenkzeit in Millisekunden, die {@link #chooseMove} sich nehmen darf.
     * Von der Oberflaeche ueber die Einstellungen gesetzt. Bots, die keine Zeitsteuerung
     * unterstuetzen, koennen diese Methode ignorieren (Default: no-op).
     */
    default void setMaxThinkingTimeMillis(long millis) {
    }

    /**
     * Maximale Suchtiefe in Halbzuegen ("wie viele Zuege vorausdenken"). Von der
     * Oberflaeche ueber die Einstellungen gesetzt. Bots ohne Tiefensteuerung koennen
     * diese Methode ignorieren (Default: no-op).
     */
    default void setMaxDepth(int plies) {
    }
}
