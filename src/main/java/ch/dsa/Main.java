package ch.dsa;

import javafx.application.Application;

/**
 * Startpunkt der Anwendung.
 *
 * <p>Diese Klasse erweitert absichtlich NICHT {@link Application}. Dadurch laesst
 * sich JavaFX auch ohne {@code module-info.java} sauber vom Klassenpfad starten
 * (sonst erscheint "JavaFX runtime components are missing").
 *
 * <p>Starten am einfachsten per Maven:  {@code mvn javafx:run}
 */
public class Main {
    public static void main(String[] args) {
        Application.launch(ChessApp.class, args);
    }
}
