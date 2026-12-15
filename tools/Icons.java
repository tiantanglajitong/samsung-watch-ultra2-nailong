/*
 * Vector sources for the information layer. Run from the project root with
 * java -Djava.awt.headless=true tools/Icons.java (Java 17).
 * The watch only loads the exported transparent PNGs.
 */
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

class Icons {
    static final Path DIR = Path.of("app/src/main/res/drawable-nodpi");
    static final Color INK = new Color(0xffefc5);
    static final Color EDGE = new Color(0x281507);
    static final Paint GLASS = new GradientPaint(11, 4, new Color(0xfff8df),
                                                27, 34, new Color(0xf5d79c));
    static final int SCALE = 4;

    static void export(String name, int w, int h, Consumer<Graphics2D> draw) throws IOException {
        BufferedImage image = new BufferedImage(w*SCALE, h*SCALE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D pen = image.createGraphics();
        pen.scale(SCALE, SCALE);
        pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        pen.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        pen.setColor(INK);
        draw.accept(pen);
        pen.dispose();
        ImageIO.write(image, "png", DIR.resolve("icon_" + name + ".png").toFile());
    }

    static BasicStroke stroke(double w) {
        return new BasicStroke((float) w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    static Path2D line(double... points) {
        Path2D p = new Path2D.Double();
        p.moveTo(points[0], points[1]);
        for (int i=2; i<points.length; i+=2) p.lineTo(points[i], points[i+1]);
        return p;
    }

    static void foot(Graphics2D pen, double x, double y, double angle) {
        Graphics2D g = (Graphics2D)pen.create();
        g.translate(x,y);
        g.rotate(angle);
        Path2D p = line(-3.9,3, 3.7,3);
        p.curveTo(4.3,-1, 6.2,-4, 4.7,-9);
        p.curveTo(3,-15, -3.8,-15.7, -5.1,-9.1);
        p.curveTo(-6.1,-4.1, -4.2,-.4, -3.9,3);
        g.fill(p);
        p = line(-3.8,4.8,3.7,4.8,3.7,8.3);
        p.curveTo(3.7,13.8, -3.8,13.8, -3.8,8.3);
        g.fill(p);
        g.dispose();
    }

    static void cloud(Graphics2D pen, double x, double y, double scale) {
        Graphics2D g = (Graphics2D)pen.create();
        g.translate(x,y);
        g.scale(scale,scale);
        Path2D p = new Path2D.Double();
        p.moveTo(9,25);
        p.curveTo(-2,25,-3,9,8.8,8.4);
        p.curveTo(12,-2.4,28,-3.2,32.5,9.4);
        p.curveTo(43,8.1,46,25,34.5,25);
        p.closePath();
        g.setColor(EDGE); g.setStroke(stroke(2.1/scale)); g.draw(p);
        g.setPaint(GLASS); g.fill(p);
        g.dispose();
    }

    static void sun(Graphics2D pen, double x, double y, double scale) {
        Graphics2D g = (Graphics2D)pen.create();
        g.translate(x,y);
        g.scale(scale,scale);
        g.setPaint(GLASS);
        g.fill(new Ellipse2D.Double(-9,-9,18,18));
        g.setStroke(stroke(2.3));
        for (int i=0;i<10;i++) {
            g.draw(line(0,-12.4,0,-15.7));
            g.rotate(Math.PI/5);
        }
        g.dispose();
    }

    static void moon(Graphics2D g) {
        Area crescent = new Area(new Ellipse2D.Double(11,2,30,30));
        crescent.subtract(new Area(new Ellipse2D.Double(21,-4,26,26)));
        g.setPaint(GLASS);
        g.fill(crescent);
        g.fill(line(36,6,37.2,9.5,41,11,37.2,12.2,36,16,34.8,12.2,31,11,34.8,9.5));
    }

    static void weather(Graphics2D g, String type) {
        g.setStroke(stroke(2.2));
        switch (type) {
            case "cloudy" -> { cloud(g,19,1,.76); cloud(g,1,7,1.00); }
            case "partly" -> { sun(g,34,13,.75); cloud(g,3,10,.89); }
            case "partly_night" -> {
                Graphics2D m = (Graphics2D) g.create();
                m.translate(15,0); m.scale(.78,.78); moon(m); m.dispose();
                cloud(g,3,10,.89);
            }
            case "sunny" -> sun(g,26,17,1);
            case "clear_night" -> moon(g);
            case "windy" -> {
                Path2D p = line(5,11,24,11);
                p.curveTo(33,11,28,-2,21,5);
                g.draw(p);
                p = line(10,17,42,17);
                p.curveTo(51.5,17,47,3,39,10);
                g.draw(p);
                p = line(4,23,31,23);
                p.curveTo(41,23,35,36,28,30);
                g.draw(p);
            }
            case "fog","mist" -> {
                cloud(g,10,1,.76);
                g.draw(line(8,23,42,23));
                g.draw(line(13,27.5,46,27.5));
                if (type.equals("fog")) g.draw(line(7,32,36,32));
            }
            case "storm" -> {
                cloud(g,8,0,.85);
                Path2D bolt = line(26,16,19.5,26,25,26,22,33,34,22.5,28,22.5,33,16);
                bolt.closePath();
                g.setColor(EDGE); g.setStroke(stroke(1.9)); g.draw(bolt);
                g.setColor(INK); g.fill(bolt);
            }
            case "unknown" -> {
                g.setColor(new Color(0xf2e4bd));
                g.draw(new Ellipse2D.Double(13,4,26,26));
                g.draw(line(20,17,32,17));
            }
            default -> {
                cloud(g,9,0,.8);
                int count = type.startsWith("heavy") ? 4 : type.startsWith("light") ? 2 : 3;
                for (int i=0; i<count; i++) {
                    double x = 26 + (i - (count-1)*.5)*8.8;
                    if (type.endsWith("snow") || (type.equals("sleet") && i==1)) {
                        g.setStroke(stroke(1.5));
                        for (int j=0;j<3;j++){
                            double dx=3.2*Math.sin(j*Math.PI/3), dy=3.2*Math.cos(j*Math.PI/3);
                            g.draw(line(x-dx,27.5-dy,x+dx,27.5+dy));
                        }
                    } else {
                        g.setStroke(stroke(2.45));
                        g.draw(line(x+1.5,24,x-1.5,31));
                    }
                }
            }
        }
    }

    public static void main(String[] args) throws IOException {
        Files.createDirectories(DIR);
        export("pulse",50,32,g -> {
            g.setStroke(stroke(2.05));
            g.draw(line(1.5,17,13,17,15,14,18,20,23,1.6,29.2,30,34.5,11,38,18,40,15.5,42,17,48.5,17));
        });
        export("steps",28,35,g -> {
            g.setPaint(GLASS);
            foot(g,7.2,21.8,-.21);
            foot(g,20.6,14.3,.18);
        });
        for (String s : new String[]{"sunny","clear_night","cloudy","partly","partly_night","windy",
                                    "fog","mist","storm","rain","snow","heavy_rain","heavy_snow",
                                    "light_rain","light_snow","sleet","unknown"}) {
            export(s,52,34,g -> weather(g,s));
        }
    }
}
