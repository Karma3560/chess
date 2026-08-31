package ch.dsa;

import ch.dsa.bot.ChessBot;
import ch.dsa.bot.IChessBot;
import ch.dsa.engine.Game;
import ch.dsa.engine.GameResult;
import ch.dsa.engine.Move;
import ch.dsa.engine.PieceColor;
import ch.dsa.ui.BoardView;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Separator;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.List;

/**
 * JavaFX-Oberflaeche: Brett links, Bedienfeld rechts.
 *
 * <p>Sie kennt die Engine ueber {@link Game} und einen {@link IChessBot}. Der Bot
 * laeuft in einem Hintergrund-Thread, damit die Oberflaeche nicht einfriert –
 * auch wenn dein spaeterer Bot laenger rechnet.
 */
public final class ChessApp extends Application {

    private enum Mode { HUMAN_VS_HUMAN, HUMAN_VS_BOT }

    private static final double SQUARE = 72;

    private final Game game = new Game();
    private BoardView boardView;

    private IChessBot bot = new ChessBot();

    private Mode mode = Mode.HUMAN_VS_HUMAN;
    private PieceColor botColor = PieceColor.BLACK;
    private volatile boolean botThinking = false;

    private Label statusLabel;
    private ListView<String> moveList;
    private TextField fenField;

    // ---- Uhr (an/aus umschaltbar) ----
    private CheckBox timerToggle;
    private Label whiteClockLabel;
    private Label blackClockLabel;
    private Timeline clockTimeline;
    private boolean timerEnabled = false;
    private long whiteSeconds = 0;
    private long blackSeconds = 0;

    @Override
    public void start(Stage stage) {
        boardView = new BoardView(game, SQUARE);
        boardView.setOnMove(this::afterMove);

        StackPane boardWrap = new StackPane(boardView);
        boardWrap.setPadding(new Insets(16));
        boardWrap.setStyle("-fx-background-color:#262421;");

        BorderPane root = new BorderPane();
        root.setCenter(boardWrap);
        root.setRight(buildSidePanel());
        root.setStyle("-fx-background-color:#262421;");

        Scene scene = new Scene(root);
        stage.setTitle("Schach – Grundgerüst (ch.dsa)");
        stage.setScene(scene);
        stage.show();

        clockTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> onClockTick()));
        clockTimeline.setCycleCount(Animation.INDEFINITE);
        clockTimeline.play();

        updateAll();
        updateInteraction();
        maybeTriggerBot();
    }

    // ================= Seitenpanel =================

    private VBox buildSidePanel() {
        Label title = new Label("Schach");
        title.setStyle("-fx-font-size:22px; -fx-font-weight:bold; -fx-text-fill:#f0efe9;");

        statusLabel = new Label();
        statusLabel.setWrapText(true);
        statusLabel.setStyle("-fx-font-size:14px; -fx-text-fill:#c9c7c0;");

        moveList = new ListView<>();
        moveList.setStyle("-fx-control-inner-background:#302e2b; -fx-background-color:#302e2b;");
        VBox.setVgrow(moveList, Priority.ALWAYS);

        ChoiceBox<String> modeBox = new ChoiceBox<>();
        modeBox.getItems().addAll("Mensch gegen Mensch", "Mensch gegen Bot");
        modeBox.getSelectionModel().select(0);
        modeBox.setMaxWidth(Double.MAX_VALUE);
        modeBox.setOnAction(e -> {
            mode = modeBox.getSelectionModel().getSelectedIndex() == 1
                    ? Mode.HUMAN_VS_BOT : Mode.HUMAN_VS_HUMAN;
            updateInteraction();
            maybeTriggerBot();
        });

        ChoiceBox<String> colorBox = new ChoiceBox<>();
        colorBox.getItems().addAll("Bot spielt Schwarz", "Bot spielt Weiss");
        colorBox.getSelectionModel().select(0);
        colorBox.setMaxWidth(Double.MAX_VALUE);
        colorBox.setOnAction(e -> {
            botColor = colorBox.getSelectionModel().getSelectedIndex() == 1
                    ? PieceColor.WHITE : PieceColor.BLACK;
            updateInteraction();
            maybeTriggerBot();
        });

        Button newGame = wideButton("Neues Spiel", e -> onNewGame());
        Button undo = wideButton("Zug zurück", e -> onUndo());
        Button flip = wideButton("Brett drehen", e -> boardView.flip());

        HBox buttons = new HBox(8, newGame, undo, flip);
        buttons.setAlignment(Pos.CENTER_LEFT);

        VBox botSettings = buildBotSettings();
        VBox timerBox = buildTimerBox();

        Label fenLabel = new Label("Stellung (FEN):");
        fenLabel.setStyle("-fx-text-fill:#c9c7c0;");
        fenField = new TextField(game.fen());
        Button loadFen = wideButton("Laden", e -> onLoadFen());
        Button copyFen = wideButton("Kopieren", e -> {
            ClipboardContent c = new ClipboardContent();
            c.putString(fenField.getText());
            Clipboard.getSystemClipboard().setContent(c);
        });
        HBox fenButtons = new HBox(8, loadFen, copyFen);

        VBox panel = new VBox(10,
                title,
                statusLabel,
                new Separator(),
                new Label("Modus"), modeBox, colorBox,
                new Separator(),
                botSettings,
                new Separator(),
                timerBox,
                new Separator(),
                buttons,
                new Separator(),
                moveList,
                new Separator(),
                fenLabel, fenField, fenButtons);
        panel.setPadding(new Insets(16));
        panel.setPrefWidth(300);
        panel.setStyle("-fx-background-color:#302e2b;");
        return panel;
    }

    private VBox buildBotSettings() {
        Label heading = new Label("Bot-Einstellungen");
        heading.setStyle("-fx-text-fill:#f0efe9; -fx-font-weight:bold;");

        Label timeLabel = new Label("Max. Bedenkzeit (Sek.)");
        timeLabel.setStyle("-fx-text-fill:#c9c7c0;");
        Spinner<Integer> timeSpinner = new Spinner<>(1, 60, 5);
        timeSpinner.setEditable(true);
        timeSpinner.setMaxWidth(Double.MAX_VALUE);
        timeSpinner.valueProperty().addListener((obs, old, val) ->
                bot.setMaxThinkingTimeMillis(val * 1000L));

        Label depthLabel = new Label("Max. Suchtiefe (Halbzüge)");
        depthLabel.setStyle("-fx-text-fill:#c9c7c0;");
        Spinner<Integer> depthSpinner = new Spinner<>(1, 12, 6);
        depthSpinner.setEditable(true);
        depthSpinner.setMaxWidth(Double.MAX_VALUE);
        depthSpinner.valueProperty().addListener((obs, old, val) -> bot.setMaxDepth(val));

        // Anfangswerte an den Bot uebertragen.
        bot.setMaxThinkingTimeMillis(timeSpinner.getValue() * 1000L);
        bot.setMaxDepth(depthSpinner.getValue());

        VBox box = new VBox(4, heading, timeLabel, timeSpinner, depthLabel, depthSpinner);
        return box;
    }

    private VBox buildTimerBox() {
        Label heading = new Label("Uhr");
        heading.setStyle("-fx-text-fill:#f0efe9; -fx-font-weight:bold;");

        timerToggle = new CheckBox("Uhr aktivieren");
        timerToggle.setStyle("-fx-text-fill:#c9c7c0;");
        timerToggle.setOnAction(e -> {
            timerEnabled = timerToggle.isSelected();
            updateClockLabels();
        });

        whiteClockLabel = new Label();
        blackClockLabel = new Label();
        whiteClockLabel.setStyle("-fx-text-fill:#f0efe9; -fx-font-family:monospace; -fx-font-size:16px;");
        blackClockLabel.setStyle("-fx-text-fill:#f0efe9; -fx-font-family:monospace; -fx-font-size:16px;");

        Label whiteTag = new Label("Weiss:");
        Label blackTag = new Label("Schwarz:");
        whiteTag.setStyle("-fx-text-fill:#c9c7c0;");
        blackTag.setStyle("-fx-text-fill:#c9c7c0;");

        HBox clocks = new HBox(16,
                new HBox(6, whiteTag, whiteClockLabel),
                new HBox(6, blackTag, blackClockLabel));

        updateClockLabels();

        return new VBox(6, heading, timerToggle, clocks);
    }

    private Button wideButton(String text, javafx.event.EventHandler<javafx.event.ActionEvent> handler) {
        Button b = new Button(text);
        b.setOnAction(handler);
        b.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(b, Priority.ALWAYS);
        return b;
    }

    // ================= Aktionen =================

    private void onNewGame() {
        if (botThinking) return;
        game.newGame();
        boardView.syncNewGame();
        resetClocks();
        updateAll();
        updateInteraction();
        maybeTriggerBot();
    }

    private void onUndo() {
        if (botThinking) return;
        if (!game.undoMove()) return;
        // Im Bot-Modus so weit zuruecknehmen, dass der Mensch wieder am Zug ist.
        if (mode == Mode.HUMAN_VS_BOT) {
            while (game.sideToMove() == botColor && !game.history().isEmpty()) {
                game.undoMove();
            }
        }
        boardView.syncNewGame();
        updateAll();
        updateInteraction();
    }

    private void onLoadFen() {
        if (botThinking) return;
        try {
            game.loadFen(fenField.getText().trim());
            boardView.syncNewGame();
            resetClocks();
            updateAll();
            updateInteraction();
            maybeTriggerBot();
        } catch (Exception ex) {
            Alert alert = new Alert(Alert.AlertType.ERROR, "Ungültige FEN-Zeichenkette.");
            alert.setHeaderText(null);
            alert.showAndWait();
        }
    }

    /** Wird nach jedem ausgefuehrten Zug aufgerufen (Mensch oder Bot). */
    private void afterMove(Move move) {
        updateAll();
        maybeTriggerBot();
    }

    // ================= Bot =================

    private void maybeTriggerBot() {
        if (mode != Mode.HUMAN_VS_BOT || game.isGameOver() || game.sideToMove() != botColor) {
            updateInteraction();
            return;
        }
        botThinking = true;
        updateInteraction();
        updateStatus();

        Game snapshot = game.copy();
        Task<Move> task = new Task<>() {
            @Override
            protected Move call() {
                return bot.chooseMove(snapshot);
            }
        };
        task.setOnSucceeded(ev -> {
            botThinking = false;
            Move mv = task.getValue();
            if (mv != null) {
                boardView.applyMove(mv);   // loest afterMove(...) aus
            } else {
                updateAll();
                updateInteraction();
            }
        });
        task.setOnFailed(ev -> {
            botThinking = false;
            Throwable ex = task.getException();
            if (ex != null) ex.printStackTrace();
            updateAll();
            updateInteraction();
        });
        Thread t = new Thread(task, "chess-bot");
        t.setDaemon(true);
        t.start();
    }

    // ================= Anzeige =================

    private void updateAll() {
        updateStatus();
        updateMoveList();
        fenField.setText(game.fen());
    }

    private void updateStatus() {
        GameResult r = game.result();
        String text;
        if (r.isGameOver()) {
            text = r.describe();
        } else if (botThinking) {
            text = bot.name() + " denkt …";
        } else {
            String side = game.sideToMove() == PieceColor.WHITE ? "Weiss" : "Schwarz";
            text = side + " am Zug";
            if (r.type() == GameResult.Type.CHECK) text += " – Schach!";
        }
        statusLabel.setText(text);
    }

    private void updateMoveList() {
        List<Move> h = game.history();
        moveList.getItems().clear();
        for (int i = 0; i < h.size(); i += 2) {
            int no = i / 2 + 1;
            String white = h.get(i).san();
            String black = i + 1 < h.size() ? h.get(i + 1).san() : "";
            moveList.getItems().add(String.format("%2d.  %-8s %s", no, white, black));
        }
        if (!moveList.getItems().isEmpty()) {
            moveList.scrollTo(moveList.getItems().size() - 1);
        }
    }

    private void updateInteraction() {
        boolean humanTurn = mode == Mode.HUMAN_VS_HUMAN || game.sideToMove() != botColor;
        boardView.setInteractionEnabled(humanTurn && !game.isGameOver() && !botThinking);
    }

    // ================= Uhr =================

    private void onClockTick() {
        if (!timerEnabled || game.isGameOver()) return;
        if (game.sideToMove() == PieceColor.WHITE) whiteSeconds++;
        else blackSeconds++;
        updateClockLabels();
    }

    private void resetClocks() {
        whiteSeconds = 0;
        blackSeconds = 0;
        updateClockLabels();
    }

    private void updateClockLabels() {
        if (whiteClockLabel == null || blackClockLabel == null) return;
        whiteClockLabel.setText(timerEnabled ? formatClock(whiteSeconds) : "--:--");
        blackClockLabel.setText(timerEnabled ? formatClock(blackSeconds) : "--:--");
    }

    private String formatClock(long totalSeconds) {
        long m = totalSeconds / 60;
        long s = totalSeconds % 60;
        return String.format("%02d:%02d", m, s);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
