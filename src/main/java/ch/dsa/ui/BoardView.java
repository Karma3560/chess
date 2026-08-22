package ch.dsa.ui;

import ch.dsa.engine.Game;
import ch.dsa.engine.Move;
import ch.dsa.engine.MoveGenerator;
import ch.dsa.engine.Piece;
import ch.dsa.engine.PieceColor;
import ch.dsa.engine.PieceType;
import ch.dsa.engine.Squares;
import javafx.scene.Group;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

import java.util.List;
import java.util.function.Consumer;

/**
 * Zeichnet das Brett aus den Feld-SVGs und die Figuren aus den Figuren-SVGs.
 * Unterstuetzt Zuege per Klick (Feld waehlen, Zielfeld klicken) und per Ziehen.
 */
public final class BoardView extends Pane {

    private static final Color C_LAST = Color.web("#f6f669", 0.55);
    private static final Color C_SELECT = Color.web("#f6d66d", 0.75);
    private static final Color C_CHECK = Color.web("#e0483d", 0.80);
    private static final Color C_DOT = Color.color(0, 0, 0, 0.16);
    private static final Color C_RING = Color.color(0, 0, 0, 0.16);

    private final Game game;
    private final double sq;
    private final double pieceSize;
    private final double offset;

    private final SquareCell[] cells = new SquareCell[64];
    private final Pane labelLayer = new Pane();

    private boolean whiteBottom = true;
    private boolean interactionEnabled = true;

    private int selected = -1;
    private List<Move> selectedTargets = List.of();
    private int lastFrom = -1;
    private int lastTo = -1;

    // Zieh-Zustand
    private int dragCandidate = -1;
    private boolean dragging = false;
    private Group dragNode = null;
    private double pressX, pressY;

    private Consumer<Move> onMove = m -> {};

    public BoardView(Game game, double squareSize) {
        this.game = game;
        this.sq = squareSize;
        this.pieceSize = squareSize * 0.82;
        this.offset = (squareSize - pieceSize) / 2;

        double side = squareSize * 8;
        setPrefSize(side, side);
        setMinSize(side, side);
        setMaxSize(side, side);
        setStyle("-fx-background-color:#312e2b;");

        for (int s = 0; s < 64; s++) {
            SquareCell cell = new SquareCell(s);
            cells[s] = cell;
            getChildren().add(cell);
        }
        labelLayer.setMouseTransparent(true);
        labelLayer.setPrefSize(side, side);
        getChildren().add(labelLayer);

        installMouseHandlers();
        layoutCells();
        refresh();
    }

    // ================= oeffentliche API =================

    public void setOnMove(Consumer<Move> onMove) {
        this.onMove = onMove != null ? onMove : m -> {};
    }

    public void setInteractionEnabled(boolean enabled) {
        this.interactionEnabled = enabled;
        if (!enabled) clearSelection();
    }

    public void flip() {
        whiteBottom = !whiteBottom;
        layoutCells();
        refresh();
    }

    public boolean isWhiteBottom() {
        return whiteBottom;
    }

    /** Nach dem Laden einer neuen Stellung aufrufen. */
    public void syncNewGame() {
        lastFrom = -1;
        lastTo = -1;
        clearSelection();
    }

    /** Fuehrt einen Zug aus (von Mensch ODER Bot) und benachrichtigt den Listener. */
    public void applyMove(Move move) {
        int from = move.from(), to = move.to();
        if (game.makeMove(move)) {
            lastFrom = from;
            lastTo = to;
            clearSelectionState();
            refresh();
            onMove.accept(move);
        }
    }

    // ================= Maus =================

    private void installMouseHandlers() {
        setOnMousePressed(e -> {
            if (!interactionEnabled || game.isGameOver()) return;
            int s = squareAt(e.getX(), e.getY());
            if (s < 0) return;

            if (selected >= 0 && targetsContain(s)) {
                playUserMove(selected, s);
                return;
            }
            Piece p = game.board().get(s);
            if (p != null && p.color() == game.sideToMove()) {
                select(s);
                dragCandidate = s;
                dragging = false;
                pressX = e.getX();
                pressY = e.getY();
            } else {
                clearSelection();
            }
        });

        setOnMouseDragged(e -> {
            if (dragCandidate < 0) return;
            if (!dragging) {
                double dist = Math.hypot(e.getX() - pressX, e.getY() - pressY);
                if (dist > 6) startDrag(dragCandidate);
            }
            if (dragging && dragNode != null) {
                dragNode.setLayoutX(e.getX() - pieceSize / 2);
                dragNode.setLayoutY(e.getY() - pieceSize / 2);
            }
        });

        setOnMouseReleased(e -> {
            if (dragging) {
                int target = squareAt(e.getX(), e.getY());
                endDrag();
                if (target >= 0 && target != dragCandidate && targetsContain(target)) {
                    playUserMove(dragCandidate, target);
                } else {
                    refresh(); // ungueltiger Drop -> Figur zuruecklegen, Auswahl bleibt
                }
            }
            dragCandidate = -1;
        });
    }

    private void startDrag(int from) {
        dragging = true;
        cells[from].setPieceVisible(false);
        Piece p = game.board().get(from);
        dragNode = makePieceNode(p);
        dragNode.setMouseTransparent(true);
        getChildren().add(dragNode);
    }

    private void endDrag() {
        if (dragNode != null) {
            getChildren().remove(dragNode);
            dragNode = null;
        }
        dragging = false;
    }

    private void playUserMove(int from, int to) {
        List<Move> matches = game.legalMovesFrom(from).stream()
                .filter(m -> m.to() == to)
                .toList();
        if (matches.isEmpty()) {
            clearSelection();
            return;
        }
        Move chosen = matches.get(0);
        if (matches.size() > 1) {
            // Umwandlung: mehrere Zuege mit gleichem Ziel -> Figur waehlen lassen.
            PieceType promo = PromotionDialog.choose(getScene().getWindow(), game.sideToMove(), sq);
            chosen = matches.stream()
                    .filter(m -> m.promotion() == promo)
                    .findFirst()
                    .orElse(matches.get(0));
        }
        applyMove(chosen);
    }

    // ================= Auswahl / Zeichnen =================

    private void select(int s) {
        selected = s;
        selectedTargets = game.legalMovesFrom(s);
        refresh();
    }

    private void clearSelection() {
        clearSelectionState();
        refresh();
    }

    private void clearSelectionState() {
        selected = -1;
        selectedTargets = List.of();
    }

    private boolean targetsContain(int s) {
        for (Move m : selectedTargets) {
            if (m.to() == s) return true;
        }
        return false;
    }

    /** Baut Figuren und Hervorhebungen komplett neu aus der aktuellen Stellung auf. */
    public void refresh() {
        int checkSquare = -1;
        if (game.isInCheck()) {
            checkSquare = MoveGenerator.kingSquare(game.board(), game.sideToMove());
        }

        for (int s = 0; s < 64; s++) {
            SquareCell cell = cells[s];

            Piece p = game.board().get(s);
            cell.setPiece(p == null ? null : makePieceNode(p));

            Color hl = null;
            if (s == lastFrom || s == lastTo) hl = C_LAST;
            if (s == selected) hl = C_SELECT;
            if (s == checkSquare) hl = C_CHECK;
            cell.setHighlight(hl);

            cell.setDot(null);
        }

        // Zielmarkierungen fuer die aktuelle Auswahl.
        for (Move m : selectedTargets) {
            boolean capture = game.board().get(m.to()) != null || m.isEnPassant();
            cells[m.to()].setDot(makeDot(capture));
        }

        drawLabels();
    }

    private Group makePieceNode(Piece p) {
        Group g = SvgLoader.load("/assets/pieces/" + p.assetCode() + ".svg", pieceSize);
        g.setLayoutX(offset);
        g.setLayoutY(offset);
        return g;
    }

    private Region makeDot(boolean capture) {
        if (capture) {
            Circle ring = new Circle(pieceSize * 0.5);
            ring.setFill(Color.TRANSPARENT);
            ring.setStroke(C_RING);
            ring.setStrokeWidth(sq * 0.09);
            return wrapCentered(ring);
        }
        Circle dot = new Circle(sq * 0.16);
        dot.setFill(C_DOT);
        return wrapCentered(dot);
    }

    private Region wrapCentered(Circle c) {
        StackPane holder = new StackPane(c);
        holder.setPrefSize(sq, sq);
        holder.setMinSize(sq, sq);
        holder.setMaxSize(sq, sq);
        holder.setMouseTransparent(true);
        return holder;
    }

    // ================= Koordinaten / Layout =================

    private void drawLabels() {
        labelLayer.getChildren().clear();
        Font font = Font.font(Math.max(10, sq * 0.16));
        for (int i = 0; i < 8; i++) {
            int bottomSquare = cellToSquare(7, i);
            Text file = new Text(String.valueOf(Squares.fileChar(bottomSquare)));
            file.setFont(font);
            file.setFill(labelColor(bottomSquare));
            file.setLayoutX(i * sq + sq * 0.78);
            file.setLayoutY(8 * sq - sq * 0.08);
            labelLayer.getChildren().add(file);

            int leftSquare = cellToSquare(i, 0);
            Text rank = new Text(String.valueOf(Squares.rankChar(leftSquare)));
            rank.setFont(font);
            rank.setFill(labelColor(leftSquare));
            rank.setLayoutX(sq * 0.06);
            rank.setLayoutY(i * sq + sq * 0.22);
            labelLayer.getChildren().add(rank);
        }
    }

    private Color labelColor(int square) {
        boolean light = ((Squares.file(square) + Squares.rank(square)) & 1) == 0;
        return light ? Color.web("#769656") : Color.web("#eeeed2");
    }

    private void layoutCells() {
        for (int s = 0; s < 64; s++) {
            int[] rc = squareToCell(s);
            cells[s].setLayoutX(rc[1] * sq);
            cells[s].setLayoutY(rc[0] * sq);
        }
    }

    private int[] squareToCell(int s) {
        int file = Squares.file(s);
        int rank = Squares.rank(s);
        return whiteBottom ? new int[]{rank, file} : new int[]{7 - rank, 7 - file};
    }

    private int cellToSquare(int row, int col) {
        int file = whiteBottom ? col : 7 - col;
        int rank = whiteBottom ? row : 7 - row;
        return Squares.of(file, rank);
    }

    private int squareAt(double x, double y) {
        double side = sq * 8;
        if (x < 0 || y < 0 || x >= side || y >= side) return -1;
        int col = (int) (x / sq);
        int row = (int) (y / sq);
        return cellToSquare(row, col);
    }

    // ================= ein Feld =================

    /** Ein einzelnes Brettfeld: Hintergrund-SVG + Hervorhebung + optionaler Punkt + Figur. */
    private final class SquareCell extends StackPane {
        private final Group background;
        private final Rectangle highlight;
        private Group piece;
        private Region dot;

        SquareCell(int square) {
            setPrefSize(sq, sq);
            setMinSize(sq, sq);
            setMaxSize(sq, sq);

            boolean light = ((Squares.file(square) + Squares.rank(square)) & 1) == 0;
            background = SvgLoader.load(light ? "/assets/board/light.svg" : "/assets/board/dark.svg", sq);

            highlight = new Rectangle(sq, sq, Color.TRANSPARENT);
            rebuild();
        }

        void setHighlight(Color c) {
            highlight.setFill(c == null ? Color.TRANSPARENT : c);
        }

        void setPiece(Group g) {
            this.piece = g;
            rebuild();
        }

        void setPieceVisible(boolean visible) {
            if (piece != null) piece.setVisible(visible);
        }

        void setDot(Region d) {
            this.dot = d;
            rebuild();
        }

        private void rebuild() {
            getChildren().clear();
            getChildren().addAll(background, highlight);
            if (piece != null) getChildren().add(piece);
            if (dot != null) getChildren().add(dot);
        }
    }
}
