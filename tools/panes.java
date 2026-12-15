/*
 * Rebuild from the project directory (JDK 17 or later):
 *   java -Djava.awt.headless=true tools/panes.java
 * The master geometry below is editable. All coordinates in the exported JSON
 * are in the 480 × 480 watch coordinate system; PNGs use two pixels per unit.
 * The optional --first switch produces a single pane in an empty project for
 * the first WFF integration pass. Do not use it on the complete set.
 */
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

class Panes {
    static final Path OUT = Path.of("app/src/main/res/drawable-nodpi");
    static final Path ART = Path.of("artwork");
    static final int W = 480, SCALE = 2, MAP = 4;
    static final double MASTER = 1254, UNIT = W/MASTER;
    static final List<String> items = new ArrayList<>();
    static final BufferedImage map = new BufferedImage(W*MAP, W*MAP, BufferedImage.TYPE_INT_RGB);
    static final Graphics2D mg = canvas(map);
    static final List<Runnable> pins = new ArrayList<>();
    static final Area occupied = new Area();
    static final Area dial = oval(622, 620, 605, 605);
    static int pixelCount;
    enum Glass {
        RUBY(92, 0xff4314), CREAM(88, 0x341303), AMBER(104, 0x390d00), DARK(39, 0xffbd59),
        FACE(28, 0x4a1600), BODY(67, 0x531800), HALO(68, 0x470d00), DATA(31), DARK_DATA(21, 0xffcd84);
        final int alpha, rgb;
        Glass(int alpha) { this(alpha, 0); }
        Glass(int alpha, int rgb) { this.alpha = alpha; this.rgb = rgb; }
    }

    static Graphics2D canvas(BufferedImage img) {
        var g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        return g;
    }
    static Area oval(double x, double y, double rx, double ry) {
        return new Area(new Ellipse2D.Double(x-rx, y-ry, 2*rx, 2*ry));
    }
    static Area poly(double... xy) {
        var p = new Path2D.Double(); p.moveTo(xy[0],xy[1]);
        for (int i=2;i<xy.length;i+=2) p.lineTo(xy[i],xy[i+1]);
        p.closePath();
        return new Area(p);
    }
    // Small path syntax: first pair is the starting point, unprefixed pairs
    // are lines. Q and C are quadratic and cubic Béziers. Closure is implicit.
    static Area path(String points) {
        var t = points.trim().replaceAll("([CQ])(?=[0-9])","$1 ").split("\\s+");
        var p = new Path2D.Double(); double[] n = new double[6];
        p.moveTo(Double.parseDouble(t[0]),Double.parseDouble(t[1]));
        for (int i=2; i<t.length;) {
            int count = switch(t[i]) { case "C" -> 6; case "Q" -> 4; default -> 2; };
            if (count>2) i++;
            for (int k=0;k<count;k++) n[k] = Double.parseDouble(t[i++]);
            switch (count) {
                case 6 -> p.curveTo(n[0],n[1],n[2],n[3],n[4],n[5]);
                case 4 -> p.quadTo(n[0],n[1],n[2],n[3]);
                default -> p.lineTo(n[0],n[1]);
            }
        }
        p.closePath(); return new Area(p);
    }
    static Area cut(Area a, Area... masks) {
        a = new Area(a);
        for (var mask : masks) a.subtract(mask);
        return a;
    }
    static Area clip(Area a, Area b) {
        a = new Area(a); a.intersect(b); return a;
    }
    static Area wedge(double cx, double cy, double inner, double outer, double a, double b) {
        Area arc = new Area(new Arc2D.Double(cx-outer,cy-outer,2*outer,2*outer,-a,a-b,Arc2D.PIE));
        if(inner>0) arc.subtract(oval(cx,cy,inner,inner));
        return arc;
    }

    // Pick a point well inside the polygon for the map label using a two-pass
    // distance transform. This also works on crescents and concave fragments.
    static int[] labelPoint(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight(), n=w+2;
        int[] d = new int[(h+2)*n];
        for(int y=1;y<=h;y++) for(int x=1;x<=w;x++) {
            if((img.getRGB(x-1,y-1)>>>24) < 128) continue;
            int p = y*n+x;
            d[p] = min(3+min(d[p-1], d[p-n]), 4+min(d[p-n-1],d[p-n+1]));
        }
        int best=0;
        for(int y=h;y>0;y--) for(int x=w;x>0;x--) {
            int p=y*n+x;
            d[p] = min(d[p],min(3+min(d[p+1],d[p+n]),4+min(d[p+n+1],d[p+n-1])));
            if (d[p]>d[best]) best=p;
        }
        return new int[]{best%n-1,best/n-1,d[best]};
    }

    // Only the five readouts and the portrait keep the original, soft lighting.
    // Name the protected shapes at their call sites so numbering changes are harmless.
    static void softPane(Glass kind,String name,Area original,double inset) throws IOException {
        drawPane(kind,name,original,inset,false);
    }
    static void pane(Glass kind,String name,Area original,double inset) throws IOException {
        drawPane(kind,name,original,inset,true);
    }
    static void drawPane(Glass kind,String name,Area original,double inset,boolean blackout) throws IOException {
        Area a = clip(original,dial);
        if (!occupied.isEmpty() && occupied.intersects(a.getBounds2D())) a.subtract(occupied);
        if (inset>0) {
            var edge=new BasicStroke((float)(inset*2),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND);
            a.subtract(new Area(edge.createStrokedShape(a)));
        }
        a.transform(AffineTransform.getScaleInstance(UNIT,UNIT));
        Rectangle b = a.getBounds();
        // Some mathematically complete rays are fully hidden behind the
        // character. They have no visible glass and need no WFF element.
        if (name.startsWith("inner light ") && (b.width<2 || b.height<2)) return;
        if (b.isEmpty()) throw new IllegalArgumentException("Missing pane: "+name);
        int id=items.size()+1;
        int rgb=blackout?0:kind.rgb, maxAlpha=blackout?255:kind.alpha;
        var img = new BufferedImage(b.width*SCALE,b.height*SCALE,BufferedImage.TYPE_INT_ARGB);
        var g=canvas(img); g.scale(SCALE,SCALE); g.translate(-b.x,-b.y);
        g.setColor(new Color(rgb)); g.fill(a); g.dispose();
        var pos=labelPoint(img);
        if(name.startsWith("inner light ") && pos[2]<4) return;
        if(pos[2]<=0) throw new IllegalArgumentException("No visible pixels: "+name);
        String asset="pane_%03d".formatted(id);
        ImageIO.write(img,"png",OUT.resolve(asset+".png").toFile());
        pixelCount+=img.getWidth()*img.getHeight();
        // An integral number of cycles per day prevents a midnight phase jump.
        // Use 4.1–7.0 s cycles for a visible change during a quick wrist glance.
        // Even the shortest period keeps SECONDS_IN_DAY * cycles below 2^31.
        int cycles = 12343 + ((id*3539+1739)%8737);
        if (kind == Glass.FACE) cycles = 10917;  // Keep the face glow calmer.
        // A little over a quarter cycle at each end gives at least two adjacent
        // 1 Hz targets at full black, then two at full light, even with linear tweening.
        if (blackout) cycles = 9200 + ((id*809+19)%1583);
        double period=86400.0/cycles;
        double phase=period*((id*0.618033988749895+0.17)%1);
        items.add(("  {\"id\":\"%s\",\"asset\":\"%s\",\"x\":%d,\"y\":%d,\"width\":%d,\"height\":%d,"+
            "\"period_seconds\":%.10f,\"phase_seconds\":%.7f,\"cycles_per_day\":%d,\"alpha_min\":0,"+
            "\"alpha_max\":%d,\"region_kind\":\"%s\",\"label\":\"%s\",\"color\":\"#%06X\",\"blackout\":%b}")
            .formatted(asset,asset,b.x,b.y,b.width,b.height,period,phase,cycles,maxAlpha,
                       kind.name().toLowerCase(Locale.ROOT),name,rgb,blackout));
        var color=Color.getHSBColor((float)((id*.618034)%1),.77f,1f);
        mg.setColor(new Color(color.getRed(),color.getGreen(),color.getBlue(),104));
        mg.fill(a); mg.setStroke(new BasicStroke(.43f)); mg.setColor(Color.WHITE); mg.draw(a);
        double px=b.x+(pos[0]+.5)/SCALE, py=b.y+(pos[1]+.5)/SCALE;
        pins.add(()->drawPin(px,py,id,pos[2]/(3.0*SCALE)));
        occupied.add(clip(original,dial));
    }
    static void drawPin(double x,double y,int number,double radius) {
        String s=Integer.toString(number);
        float size = (float)max(2.9,min(5.2,radius*.96));
        var font = new Font("SansSerif",Font.BOLD,12).deriveFont(size);
        var t=font.createGlyphVector(mg.getFontRenderContext(),s);
        var b=t.getVisualBounds();
        float w=(float)b.getWidth()+1.55f,h=(float)b.getHeight()+1.6f;
        mg.setColor(new Color(10,12,18,235));
        mg.fill(new RoundRectangle2D.Double(x-w/2,y-h/2,w,h,1.7,1.7));
        mg.setColor(Color.WHITE);
        mg.drawGlyphVector(t,(float)(x-b.getCenterX()),(float)(y-b.getCenterY()));
    }

    // Lower sides curve inward faster than the top. A plain circle would
    // leave a dark crescent unaccounted for beside the shoulder.
    static final Area rose=path("367 328 C367 180 482 67 628 67 C771 67 885 190 885 330 Q884 383 848 426 730 528 474 491 C403 445 374 400 367 328");
    static final Area medallion=oval(284,929,143,143);
    static final Area glove=path("459 580 481 455 502 472 557 434 Q 564 429 572 436 616 465 583 478 571 469 542 493 596 488 Q 607 490 609 515 606 520 557 529 564 534 609 526 615 531 621 562 578 571 541 634");
    static final Area head=path("448 345 C 451 255 536 186 626 186 C 721 185 802 260 822 391 Q 872 452 896 563 Q 826 510 722 474 656 595 525 542 512 463 Q 464 417 448 345");
    static void draw(boolean first) throws IOException {
        softPane(Glass.DATA,"heart medallion",oval(284,929,132,132),2.5);
        if(first) return;

        // Text is composited after these five fields. The time ornament and
        // gold frames remain stationary at the luminosity of the artwork.
        var diamond = poly(216,640,235,618,254,640,235,660);
        var time = cut(path("0 440 408 440 Q 430 472 474 491 459 581 Q 409 634 366 693 87 693 0 593"),
            diamond,poly(99,636,371,636,371,644,99,644));
        softPane(Glass.DARK_DATA,"clock window",time,3.5);
        softPane(Glass.DARK_DATA,"weather window",poly(954,345,1110,249,1270,260,1270,453,954,542),4);
        softPane(Glass.DATA,"apparent temperature",poly(935,551,1270,451,1270,678,1050,753),4);
        softPane(Glass.DATA,"steps banner",path("729 891 Q 953 785 1242 687 1240 946 806 1018"),4);

        // Body. The eye whites, pupils, mouth, hand silhouette and fine gold
        // lines are intentionally fixed. Small finger openings reveal the face.
        var cheek=path("767 344 Q 868 420 896 563 Q 810 506 722 474 Q 764 391 767 344");
        var face=cut(head,cheek,glove,oval(492,339,49,49),oval(664,280,58,54),
                  poly(525,426,640,375,645,386,530,437));
        softPane(Glass.FACE,"gold face",face,3.3);
        softPane(Glass.BODY,"neck at right",cheek,3);
        softPane(Glass.DARK,"glove",glove,4.6);
        softPane(Glass.BODY,"gold left sleeve",cut(path("296 789 Q 381 670 458 585 500 609 463 831 420 932"),medallion),3.8);
        softPane(Glass.AMBER,"left sleeve fold",poly(500,609,540,634,462,830),2.7);
        softPane(Glass.RUBY,"scarlet trim",poly(461,837,541,633,578,570,619,562,524,726),2.7);
        softPane(Glass.BODY,"narrow breast panel",poly(525,725,614,575,657,595,585,755),2.8);
        softPane(Glass.BODY,"illuminated breast",path("585 755 722 474 Q 817 505 895 568 Q 831 683 734 832"),3.3);
        softPane(Glass.BODY,"gold right sleeve",path("895 568 Q 992 652 1050 752 947 792 Q 885 711 841 671"),3.5);
        softPane(Glass.AMBER,"sleeve backlight",path("896 563 936 551 1050 752 Q 985 642 896 563"),3);
        softPane(Glass.CREAM,"short cuff",poly(482,807,525,726,596,761,551,866),3.5);
        softPane(Glass.CREAM,"wide cuff",poly(551,866,596,761,733,832,687,905,626,934),3.5);

        // Left border, custom medallion cut-outs and the strip below the arms.
        pane(Glass.CREAM,"ivory above the ruby lintel",poly(30,351,150,217,235,351),3.8);
        pane(Glass.RUBY,"ruby lintel",poly(20,436,37,353,236,353,294,436),4);
        pane(Glass.DARK,"west border",cut(poly(0,594,196,821,158,1010,0,1010),medallion),4);
        pane(Glass.CREAM,"west spandrel",cut(poly(88,695,258,695,258,808,198,823),medallion),3.4);
        pane(Glass.CREAM,"east spandrel",cut(poly(258,695,365,695,293,789,258,801),medallion),3.4);
        pane(Glass.CREAM,"below the medallion",cut(poly(180,1023,352,1042,291,1146),medallion),3.2);
        pane(Glass.DARK,"shadow below left cuff",cut(path("320 1093 420 929 482 807 626 934 Q 470 1005 320 1093"),medallion),4);
        pane(Glass.DARK,"shadow below right cuff",path("688 905 840 670 Q 902 733 947 792 Q 810 844 688 905"),4);
        pane(Glass.DARK,"shadow at right shoulder",cut(path("825 393 954 345 954 542 896 563 Q 870 448 825 393"),rose),4);

        // Alternating stones and a small charcoal inset at six o'clock.
        pane(Glass.DARK,"bottom left border",poly(304,1129,333,1082,480,1008,510,1076,352,1174),3.4);
        pane(Glass.RUBY,"ruby corner",poly(480,1008,565,969,595,1033,510,1076),3.6);
        pane(Glass.DARK,"charcoal base",poly(353,1169,595,1033,699,1240,350,1240),3.6);
        pane(Glass.AMBER,"amber base",poly(565,969,631,938,779,1210,699,1235),3.5);
        pane(Glass.CREAM,"ivory base",poly(631,938,666,921,823,1207,779,1210),3.5);
        pane(Glass.RUBY,"ruby base",poly(666,921,728,891,891,1166,823,1207),3.5);
        pane(Glass.DARK,"small onyx inset",poly(851,1051,913,1027,944,1085,884,1110),3.6);
        pane(Glass.CREAM,"ivory upper frame",poly(806,1018,902,1004,913,1027,851,1051,884,1110,868,1118),3.2);
        pane(Glass.CREAM,"ivory lower frame",poly(868,1118,944,1085,964,1118,889,1163),3.4);
        pane(Glass.CREAM,"south east corner",poly(902,1004,1165,958,966,1118),3.4);
        crown();
        tracery();
    }

    static void crown() throws IOException {
        pane(Glass.DARK,"north west onyx",cut(poly(140,205,231,157,354,351,256,379),rose),3.2);
        pane(Glass.CREAM,"north west ivory",cut(poly(231,157,276,123,392,338,354,351),rose),3.5);
        pane(Glass.DARK,"west fan lower",cut(poly(256,379,381,345,419,438,293,438),rose),3);
        // The starburst is not perfectly radial. Use individual seam endpoints
        // at the rim and the rose instead of dividing the face into equal arcs.
        int[][] seams = {
            {268,118,382,341}, {251,178,396,233}, {299,97,417,180},
            {360,36,449,148}, {399,18,472,125}, {434,9,491,112},
            {478,-5,510,100}, {496,-6,536,88}, {528,-6,557,81},
            {559,-6,580,75}, {586,-6,599,71}, {628,-6,628,70},
            {664,-5,653,71}, {698,-5,677,74}, {732,-5,699,79},
            {768,2,728,89}, {814,12,752,100}, {845,22,775,112},
            {880,45,801,133}, {895,101,845,178}, {938,184,861,221},
            {946,258,872,275}, {959,343,879,304}, {950,346,873,389}
        };
        var top = cut(poly(276,124,275,-40,865,-40,855,62,955,346,874,394,748,380,380,340),rose);
        for (int i=1;i<seams.length;i++) {
            int[] l=seams[i-1], r=seams[i];
            Area part = poly(l[0],l[1],r[0],r[1],r[2],r[3],l[2],l[3]);
            part=clip(part,top);
            var bx=part.getBounds2D();
            if (bx.getWidth()<7 || bx.getHeight()<7) continue;
            pane(i>18?Glass.AMBER:Glass.RUBY,"crown ray "+i,part,2.1);
        }
        var red=poly(867,268,1022,172,1046,195,880,294);
        pane(Glass.RUBY,"red lancet",cut(red,rose),3.1);
        pane(Glass.DARK,"north east onyx upper",cut(poly(855,62,885,73,943,220,915,239),rose),2.5);
        pane(Glass.DARK,"north east onyx lower",poly(920,270,946,255,972,333,945,350),2.9);
        pane(Glass.CREAM,"north east ivory upper",poly(885,73,1042,161,943,220),3.2);
        pane(Glass.CREAM,"north east ivory lower",poly(946,255,1049,193,1101,255,972,332),3.2);
    }

    static void tracery() throws IOException {
        // Draw the repeated Gothic arches around the rose. Each curved ruby
        // light, amber spandrel and radial inner light has its own animation.
        var visible=path("331 0 916 0 916 366 847 429 Q 824 393 801 373 Q 749 159 594 181 Q 448 185 446 329 Q 448 392 517 458 501 470 481 456 474 490 Q 413 459 376 378 331 369");
        // The left and right leaves are visibly foreshortened in the source,
        // so a cloned top petal rotated around a circle would cross the ribs.
        String[] leaves={
            "428 366 Q 398 371 405 408 Q 414 422 425 437 453 412 Q 435 387 428 366",
            "428 296 Q 400 296 394 312 Q 388 317 387 330 Q 390 342 396 346 Q 401 365 428 365 Q 420 327 428 296",
            "427 296 Q 399 292 397 275 Q 391 266 392 249 Q 398 243 409 241 Q 423 213 464 233 Q 437 262 427 296",
            "464 232 Q 435 211 441 189 Q 437 181 444 161 Q 452 158 466 160 Q 489 151 515 180 Q 485 201 464 232",
            "516 179 Q 497 152 505 134 Q 507 119 518 108 Q 528 107 541 115 Q 568 112 585 149 Q 546 157 516 179",
            "586 149 Q 582 120 596 104 Q 602 98 611 98 Q 611 91 628 82 Q 644 89 646 99 Q 660 97 667 117 Q 672 131 670 149 Q 628 139 586 149",
            "671 149 Q 686 114 710 113 Q 722 106 736 109 Q 750 125 748 136 Q 757 154 742 181 Q 713 158 671 149",
            "743 180 Q 764 154 787 160 Q 802 156 811 162 Q 818 171 814 191 Q 817 214 791 232 Q 774 201 743 180",
            "792 232 Q 831 215 841 238 Q 855 243 859 250 Q 858 267 852 274 Q 850 292 824 296 Q 815 263 792 232",
            "824 296 Q 857 298 861 317 Q 865 322 866 330 Q 865 341 860 345 Q 853 364 826 365 Q 835 327 824 296",
            "826 366 Q 856 373 853 399 843 420 822 389"
        };
        for (int j=0;j<leaves.length;j++)
            pane(Glass.HALO,"rose arch "+(j+1),clip(path(leaves[j]),visible),2.2);
        var sun=oval(628,330,203,185);
        var frame = new BasicStroke(26f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        var insetRose = cut(rose,new Area(frame.createStrokedShape(rose)));
        for(int j=-5;j<5;j++) {
            double mid=270+(j+.5)*22.5;
            var between=clip(wedge(628,330,193,249,mid-10.7,mid+10.7),visible);
            Area remainder=cut(clip(between,insetRose),occupied,sun);
            var b = remainder.getBounds2D();
            if(b.getWidth()>=12 && b.getHeight()>=12)
                pane(Glass.HALO,"rose spandrel "+(j+6),remainder,1.9);
        }
        for (int i=-24;i<21;i++) {
            double start=270+i*5.625;
            Area arc=clip(clip(wedge(628,330,144.5,208,start,start+5.625),visible),sun);
            var b=arc.getBounds2D();
            if(b.getWidth()<6 || b.getHeight()<6) continue;
            pane(Glass.HALO,"inner light "+(i+24),arc,1.1);
        }
        // Two exposed pieces of the lower-left rosette end at the glove.
        pane(Glass.HALO,"lower rose leaf",cut(path("412 421 447 398 459 416 435 449 Q 423 438 412 421"),sun),1.65);
        pane(Glass.HALO,"lower rose tip",cut(path("435 449 459 416 490 443 479 455 473 478 Q 451 467 435 449"),sun),1.65);
    }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);
        boolean first = args.length==1 && args[0].equals("--first");
        if (first && Files.exists(OUT.resolve("pane_002.png")))
            throw new IllegalStateException("Do not overwrite a complete set with one pane");
        Files.createDirectories(OUT); Files.createDirectories(ART);
        var bg = ART.resolve("background_clean.png");
        if (!Files.exists(bg)) bg=OUT.resolve("background_clean.png");
        if (Files.exists(bg)) {
            mg.drawImage(ImageIO.read(bg.toFile()),0,0,W*MAP,W*MAP,null);
        } else if (!first) throw new IOException("Place background_clean.png in artwork/ or drawable-nodpi/");
        mg.scale(MAP,MAP);
        draw(first);
        pins.forEach(Runnable::run);
        mg.dispose();
        Files.writeString(ART.resolve("panes.json"),"[\n"+String.join(",\n",items)+"\n]\n");
        ImageIO.write(map,"png",ART.resolve("pane_map.png").toFile());
        System.out.printf("%d cropped panes, %d pixels, %.2f MiB ARGB_8888%n",items.size(),pixelCount,pixelCount*4.0/1048576);
    }
}
