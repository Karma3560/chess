package ch.dsa.ui;

import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.Shape;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.transform.Scale;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Winziger SVG-Renderer fuer die im Projekt gespeicherten Figuren- und Feld-SVGs.
 *
 * <p>Er unterstuetzt genau die Teilmenge von SVG, die diese Dateien verwenden:
 * {@code <g>}, {@code <path>}, {@code <circle>}, {@code <rect>} mit den Attributen
 * fill, stroke, stroke-width, stroke-linejoin, stroke-linecap und opacity (mit
 * Vererbung ueber {@code <g>}). Dadurch braucht es keine externe SVG-Bibliothek.
 */
public final class SvgLoader {

    private static final Map<String, String> SOURCE_CACHE = new HashMap<>();
    private static final DocumentBuilderFactory DBF = DocumentBuilderFactory.newInstance();

    private SvgLoader() {
    }

    /**
     * Laedt eine SVG-Ressource und liefert einen JavaFX-Knoten, dessen Inhalt auf
     * {@code targetSize} skaliert ist (die linke obere Ecke liegt bei 0/0).
     *
     * @param resourcePath z. B. "/assets/pieces/wN.svg"
     */
    public static Group load(String resourcePath, double targetSize) {
        try {
            String source = SOURCE_CACHE.computeIfAbsent(resourcePath, SvgLoader::readResource);
            DocumentBuilder builder = DBF.newDocumentBuilder();
            Document doc = builder.parse(new ByteArrayInputStream(source.getBytes(StandardCharsets.UTF_8)));
            Element svg = doc.getDocumentElement();

            double[] viewBox = parseViewBox(svg.getAttribute("viewBox"));
            double vbW = viewBox[2] <= 0 ? targetSize : viewBox[2];
            double vbH = viewBox[3] <= 0 ? targetSize : viewBox[3];

            Group group = new Group();
            process(svg, Style.root(), group);

            double scale = targetSize / Math.max(vbW, vbH);
            group.getTransforms().add(new Scale(scale, scale, 0, 0));
            group.setManaged(false);
            return group;
        } catch (Exception ex) {
            throw new IllegalStateException("SVG konnte nicht geladen werden: " + resourcePath, ex);
        }
    }

    private static String readResource(String resourcePath) {
        try (InputStream in = SvgLoader.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new IllegalStateException("Ressource fehlt: " + resourcePath);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalStateException("Ressource nicht lesbar: " + resourcePath, ex);
        }
    }

    private static double[] parseViewBox(String vb) {
        if (vb == null || vb.isBlank()) return new double[]{0, 0, 0, 0};
        String[] p = vb.trim().split("[\\s,]+");
        return new double[]{d(p[0]), d(p[1]), d(p[2]), d(p[3])};
    }

    private static void process(Node parent, Style style, Group out) {
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node.getNodeType() != Node.ELEMENT_NODE) continue;
            Element e = (Element) node;
            Style s = style.derive(e);

            switch (e.getTagName()) {
                case "g", "svg" -> process(e, s, out);
                case "path" -> {
                    SVGPath path = new SVGPath();
                    path.setContent(e.getAttribute("d"));
                    apply(path, s);
                    out.getChildren().add(path);
                }
                case "circle" -> {
                    Circle c = new Circle(d(e.getAttribute("cx")), d(e.getAttribute("cy")),
                            d(e.getAttribute("r")));
                    apply(c, s);
                    out.getChildren().add(c);
                }
                case "rect" -> {
                    Rectangle r = new Rectangle(d(e.getAttribute("x")), d(e.getAttribute("y")),
                            d(e.getAttribute("width")), d(e.getAttribute("height")));
                    if (e.hasAttribute("rx")) r.setArcWidth(2 * d(e.getAttribute("rx")));
                    if (e.hasAttribute("ry")) r.setArcHeight(2 * d(e.getAttribute("ry")));
                    else if (e.hasAttribute("rx")) r.setArcHeight(2 * d(e.getAttribute("rx")));
                    apply(r, s);
                    out.getChildren().add(r);
                }
                default -> { /* nicht unterstuetzte Elemente ignorieren */ }
            }
        }
    }

    private static void apply(Shape shape, Style s) {
        shape.setFill(color(s.fill));
        shape.setStroke(color(s.stroke));
        shape.setStrokeWidth(s.strokeWidth);
        shape.setStrokeLineJoin(s.join);
        shape.setStrokeLineCap(s.cap);
        shape.setOpacity(s.opacity);
    }

    private static Color color(String value) {
        if (value == null || value.isBlank() || value.equalsIgnoreCase("none")) return null;
        return Color.web(value);
    }

    private static double d(String v) {
        if (v == null || v.isBlank()) return 0;
        return Double.parseDouble(v.trim());
    }

    /** Vererbbarer Zeichenstil. */
    private static final class Style {
        String fill;
        String stroke;
        double strokeWidth;
        StrokeLineJoin join;
        StrokeLineCap cap;
        double opacity;

        static Style root() {
            Style s = new Style();
            s.fill = "#000000";
            s.stroke = "none";
            s.strokeWidth = 1;
            s.join = StrokeLineJoin.MITER;
            s.cap = StrokeLineCap.BUTT;
            s.opacity = 1;
            return s;
        }

        Style derive(Element e) {
            Style s = new Style();
            s.fill = e.hasAttribute("fill") ? e.getAttribute("fill") : fill;
            s.stroke = e.hasAttribute("stroke") ? e.getAttribute("stroke") : stroke;
            s.strokeWidth = e.hasAttribute("stroke-width")
                    ? d(e.getAttribute("stroke-width")) : strokeWidth;
            s.join = e.hasAttribute("stroke-linejoin")
                    ? join(e.getAttribute("stroke-linejoin")) : join;
            s.cap = e.hasAttribute("stroke-linecap")
                    ? cap(e.getAttribute("stroke-linecap")) : cap;
            s.opacity = e.hasAttribute("opacity") ? d(e.getAttribute("opacity")) : opacity;
            return s;
        }

        private static StrokeLineJoin join(String v) {
            return switch (v) {
                case "round" -> StrokeLineJoin.ROUND;
                case "bevel" -> StrokeLineJoin.BEVEL;
                default -> StrokeLineJoin.MITER;
            };
        }

        private static StrokeLineCap cap(String v) {
            return switch (v) {
                case "round" -> StrokeLineCap.ROUND;
                case "square" -> StrokeLineCap.SQUARE;
                default -> StrokeLineCap.BUTT;
            };
        }
    }
}
