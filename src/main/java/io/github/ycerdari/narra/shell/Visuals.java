package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.domain.Employee;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.scene.layout.*;
import javafx.scene.shape.*;

import java.util.Map;
import java.util.Objects;

/** Shared Jade artwork, sized independently of the layout. */
public final class Visuals {
    private Visuals() {}
    private static Image asset(String name) {
        var url = Objects.requireNonNull(Visuals.class.getResource("/io/github/ycerdari/narra/assets/" + name + ".png"));
        return new Image(url.toExternalForm());
    }
    private static final Image IDENTITY = asset("identity");
    private static final Image BAY = asset("bay");
    private static final Image PORTRAITS = asset("portraits");

    static Image icon(boolean dark) {
        var out=new WritableImage(264,264);
        var source=IDENTITY.getPixelReader();
        for(int y=0;y<171;y++)for(int x=0;x<249;x++)
            out.getPixelWriter().setArgb(x+7,y+46,io.github.ycerdari.narra.Canopy.ink(source.getArgb(79+x,105+y),false,true)&0xff000000 |
                (dark?0xa6efba:0x005432));
        return out;
    }

    static ImageView splash(boolean dark){
        var view=new ImageView(IDENTITY);
        view.setViewport(new Rectangle2D(dark?803:36,608,695,380));
        return view;
    }
    private static final Image LIGHT_MARK=wordmarkImage(false);
    private static final Image DARK_MARK=wordmarkImage(true);
    private static Image wordmarkImage(boolean dark){
        // Center the lettering on the canopy. Both have a common optical center at y=190.
        var mark=new WritableImage(644,174);
        var source=IDENTITY.getPixelReader();
        for(int y=0;y<174;y++)for(int x=0;x<636;x++){
            boolean tree=x<249;
            int color=source.getArgb((dark?845:79)+x,y+103);
            mark.getPixelWriter().setArgb(tree?x:x+8,y,io.github.ycerdari.narra.Canopy.ink(color,dark,tree));
        }
        return mark;
    }

    public static void reveal(Node node){
        var old=node.getProperties().remove("narra.motion");
        if(old instanceof javafx.animation.Animation a)a.stop();
        node.setOpacity(1);
        node.setTranslateY(0);
        if(!motion||node.getScene()==null||!node.isVisible())return;
        var duration=javafx.util.Duration.millis(145);
        var fade=new javafx.animation.FadeTransition(duration,node);
        fade.setFromValue(.5);fade.setToValue(1);
        var slide=new javafx.animation.TranslateTransition(duration,node);
        slide.setFromY(5);slide.setToY(0);
        var transition=new javafx.animation.ParallelTransition(fade,slide);
        node.getProperties().put("narra.motion",transition);
        transition.setOnFinished(e->node.getProperties().remove("narra.motion"));
        transition.play();
    }
    static boolean motion=true;
    static void wordmark(ImageView view, boolean dark) {
        view.setImage(dark ? DARK_MARK : LIGHT_MARK);
        view.setSmooth(true);
    }

    public static void bay(ImageView view, boolean dark) {
        view.setImage(BAY);
        view.setViewport(new Rectangle2D(0, dark ? 515 : 0, 1536, 508));
        view.setSmooth(true);
        var mask = new Rectangle();
        mask.widthProperty().bind(view.fitWidthProperty());
        mask.heightProperty().bind(view.fitHeightProperty());
        mask.setStyle("-fx-fill: linear-gradient(to right, transparent, black 24%, black 96%, transparent);");
        view.setClip(mask);
    }

    public static Node portrait(Employee person, int size, boolean round) {
        int index = person.portrait();
        if (index < 0 && person.photo().isEmpty()) {
            Label label = label(person.initials(), "initials");
            label.setMinSize(size, size);
            label.setMaxSize(size, size);
            return label;
        }
        ImageView view = new ImageView(person.photo().isEmpty() ? PORTRAITS : new Image(new java.io.ByteArrayInputStream(java.util.Base64.getDecoder().decode(person.photo()))));
        double unit = PORTRAITS.getWidth() / 4;
        if (person.photo().isEmpty()) view.setViewport(new Rectangle2D(index % 4 * unit + 3, index / 4 * unit + 3, unit - 6, unit - 6));
        view.setFitWidth(size);
        view.setFitHeight(size);
        Rectangle clip = new Rectangle(size, size);
        clip.setArcWidth(round ? size : 17);
        clip.setArcHeight(round ? size : 17);
        view.setClip(clip);
        return view;
    }

    public static void visible(Node node, boolean show) {
        node.setVisible(show);
        node.setManaged(show);
    }

    public static void selected(Node chosen, Node... choices) {
        for (var node : choices) {
            node.getStyleClass().remove("chosen");
            if (chosen == node) node.getStyleClass().add("chosen");
        }
    }

    public static Label label(String text, String style) {
        Label label = new Label(text);
        label.getStyleClass().add(style);
        label.setWrapText(true);
        return label;
    }

    public static Button button(String text, String style, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().add(style);
        button.setOnAction(e -> action.run());
        return button;
    }

    public static HBox personRow(Employee person, String description, String suffix) {
        var labels = new VBox(3, new Label(person.name()), new Label(description));
        labels.getChildren().getFirst().getStyleClass().add("strong");
        labels.getChildren().getLast().getStyleClass().add("muted");
        labels.setMinWidth(0);
        HBox.setHgrow(labels, Priority.ALWAYS);
        var tail = new Label(suffix);
        tail.setMinWidth(Region.USE_PREF_SIZE);
        tail.getStyleClass().add("muted");
        HBox row = new HBox(12, portrait(person, 40, true), labels, tail);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static final Map<String, String> SYMBOLS = Map.ofEntries(
        Map.entry("eye","M1 12 Q12 -4 23 12 Q12 28 1 12 Z M8 12 A4 4 0 1 0 16 12 A4 4 0 1 0 8 12"),
        Map.entry("shield","M12 2 L22 6 V11 Q22 18 12 23 Q2 18 2 11 V6 Z M7 12 L11 16 L17 9"),
        Map.entry("time","M12 2 A10 10 0 1 0 12.01 2 M12 6 V12 L16 15"),
        Map.entry("schedule","M3 5 H21 V21 H3 Z M3 10 H21 M8 2 V7 M16 2 V7 M7 14 H10 M14 14 H17"),
        Map.entry("accounts","M2 20 Q2 14 9 14 Q14 14 15 17 M13 7 A4 4 0 1 1 5 7 A4 4 0 1 1 13 7 M15 10 L18 13 L23 7"),
        Map.entry("today", "M3 10 L12 2 L21 10 V21 H15 V14 H9 V21 H3 Z"),
        Map.entry("people", "M2 21 V19 Q2 14 9 14 Q16 14 16 19 V21 M13 7 A4 4 0 1 1 5 7 A4 4 0 1 1 13 7 M16 4 Q22 7 16 11 M18 15 Q22 16 22 21"),
        Map.entry("reports", "M3 13 H7 V21 H3 Z M10 8 H14 V21 H10 Z M17 3 H21 V21 H17 Z"),
        Map.entry("settings", "M3 6 H8 M12 6 H21 M3 12 H14 M18 12 H21 M3 18 H6 M10 18 H21 M12 6 A2 2 0 1 0 8 6 A2 2 0 1 0 12 6 M18 12 A2 2 0 1 0 14 12 A2 2 0 1 0 18 12 M10 18 A2 2 0 1 0 6 18 A2 2 0 1 0 10 18"),
        Map.entry("add","M12 3 V21 M3 12 H21"),
        Map.entry("lock","M5 10 H19 V21 H5 Z M8 10 V7 A4 4 0 1 1 16 7 V10 M12 14 V17"),
        Map.entry("refresh","M21 9 A9 9 0 1 0 20 16 M21 3 V9 H15"),
        Map.entry("edit","M4 16 L17 3 L21 7 L8 20 L3 21 Z M14 6 L18 10"),
        Map.entry("moon","M20 15 A9 9 0 0 1 9 3 A9 9 0 1 0 20 15 Z"),
        Map.entry("sun","M17 12 A5 5 0 1 0 7 12 A5 5 0 1 0 17 12 M12 1 V4 M12 20 V23 M1 12 H4 M20 12 H23 M4 4 L6 6 M18 18 L20 20 M18 6 L20 4 M4 20 L6 18"),
        Map.entry("back","M21 12 H3 L10 5 M3 12 L10 19"),
        Map.entry("export","M12 2 V16 M6 10 L12 16 L18 10 M3 15 V21 H21 V15"),
        Map.entry("search","M17 10 A7 7 0 1 0 3 10 A7 7 0 1 0 17 10 M15 15 L21 21"),
        Map.entry("pane","M2 4 H22 V20 H2 Z M15 4 V20")
    );

    public static void icon(Labeled control, String name) {
        var path = new SVGPath();
        path.setContent(SYMBOLS.get(name));
        path.setStrokeLineJoin(StrokeLineJoin.ROUND);
        path.setStrokeLineCap(StrokeLineCap.ROUND);
        path.getStyleClass().add("glyph");
        boolean nav = control.getStyleClass().contains("nav");
        double scale = nav ? 1.07 : 0.79;
        path.setScaleX(scale);
        path.setScaleY(scale);
        var box = new StackPane(path);
        box.setMinSize(nav ? 25 : 19, nav ? 25 : 19);
        box.setPrefSize(nav ? 25 : 19, nav ? 25 : 19);
        control.setGraphic(box);
    }
}
