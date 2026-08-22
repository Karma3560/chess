package ch.dsa.ui;

import ch.dsa.engine.PieceColor;
import ch.dsa.engine.PieceType;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

/** Kleiner modaler Dialog zur Auswahl der Umwandlungsfigur. */
public final class PromotionDialog {

    private PromotionDialog() {
    }

    /** Zeigt die vier Optionen und liefert die gewaehlte Figur (Standard: Dame). */
    public static PieceType choose(Window owner, PieceColor color, double squareSize) {
        Stage stage = new Stage(StageStyle.UTILITY);
        stage.initOwner(owner);
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Umwandlung");
        stage.setResizable(false);

        final PieceType[] chosen = {PieceType.QUEEN};

        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER);
        row.setPadding(new Insets(12));

        PieceType[] options = {PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT};
        double cell = squareSize;
        for (PieceType type : options) {
            String asset = "/assets/pieces/" + color.code() + type.letter() + ".svg";
            StackPane tile = new StackPane(SvgLoader.load(asset, cell * 0.82));
            tile.setPrefSize(cell, cell);
            tile.setMinSize(cell, cell);
            tile.setStyle("-fx-background-color:#eeeed2; -fx-background-radius:6; -fx-cursor:hand;");
            tile.setOnMouseEntered(ev -> tile.setStyle(
                    "-fx-background-color:#f6d66d; -fx-background-radius:6; -fx-cursor:hand;"));
            tile.setOnMouseExited(ev -> tile.setStyle(
                    "-fx-background-color:#eeeed2; -fx-background-radius:6; -fx-cursor:hand;"));
            tile.setOnMouseClicked(ev -> {
                chosen[0] = type;
                stage.close();
            });
            row.getChildren().add(tile);
        }

        Label title = new Label("Bauernumwandlung – Figur wählen");
        title.setPadding(new Insets(12, 12, 0, 12));

        VBox rootBox = new VBox(title, row);
        rootBox.setAlignment(Pos.CENTER);
        rootBox.setStyle("-fx-background-color:#312e2b;");
        title.setTextFill(Color.web("#e8e6e0"));

        stage.setScene(new Scene(rootBox));
        stage.showAndWait();
        return chosen[0];
    }
}
