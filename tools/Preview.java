/*
 * Standalone desktop simulator. It uses the same transparent textures, geometry,
 * fonts and layout as the Android resources. It is never packaged in the APK.
 */
import java.awt.*;
import java.awt.geom.*;
import java.awt.font.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

class Preview {
    static final String RES="app/src/main/res/", OUT="previews/";
    static final int FPS=10, SIZE=960;
    static final Map<String,Font> fonts=new HashMap<>();
    static final Map<String,Item> items=new LinkedHashMap<>();
    static final ArrayList<Pane> panes=new ArrayList<>();
    static BufferedImage art, front;
    static BufferedImage image(String name) throws Exception {
        return ImageIO.read(new File(RES+"drawable-nodpi/"+name+".png"));
    }
    static int num(String s){return Integer.parseInt(s);}
    static BufferedImage raster(int side,boolean alpha){
        return new BufferedImage(side,side,alpha?BufferedImage.TYPE_INT_ARGB:BufferedImage.TYPE_3BYTE_BGR);
    }
    static Graphics2D canvas(BufferedImage img){
        Graphics2D g=img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.scale(img.getWidth()/480.0,img.getHeight()/480.0);
        g.clip(new Ellipse2D.Double(0,0,480,480));
        return g;
    }
    static class Pane {
        int x,y,w,h,min,max; double period,phase; boolean blackout;
        BufferedImage mask;
        Pane(String[] a) throws Exception {
            mask=image(a[1]);x=num(a[2]);y=num(a[3]);w=num(a[4]);h=num(a[5]);
            min=num(a[6]);max=num(a[7]);period=Double.parseDouble(a[8]);phase=Double.parseDouble(a[9]);
            blackout=Boolean.parseBoolean(a[10]);
        }
        double target(double t){
            double c=Math.cos(2*Math.PI*(t+phase)/period);
            if(blackout)return 255*Math.max(0,Math.min(1,.5-.72*c));
            return min+(max-min)*.5*(1-c);
        }
        void draw(Graphics2D g,double t) {
            // A new target arrives each second. LINEAR interpolation takes one second.
            double k=Math.floor(t), a=target(k-1)+(target(k)-target(k-1))*(t-k);
            g.setComposite(AlphaComposite.SrcOver.derive((float)(a/255.)));
            g.drawImage(mask,x,y,w,h,null);
        }
    }
    static class Item {
        int x,y,w,h,size;
        String name, sample;
        Color color;
        Font font;
        BufferedImage icon;
        Item(String[] row) throws Exception {
            name=row[1]; x=num(row[2]);y=num(row[3]);w=num(row[4]);h=num(row[5]);sample=row[10];
            if(!row[6].isEmpty()){icon=image(row[6]);return;}
            String family=row[7]; size=num(row[8]); color=Color.decode(row[9]);
            if(!fonts.containsKey(family)) fonts.put(family,Font.createFont(Font.TRUETYPE_FONT,new File(RES+"font/"+family+".ttf")));
            font=fonts.get(family).deriveFont((float)size);
        }
        Rectangle2D draw(Graphics2D g,String text,int pointSize) {
            if(icon!=null){g.drawImage(icon,x,y,w,h,null);return null;}
            Font f=font.deriveFont((float)pointSize);
            if(f.canDisplayUpTo(text)!=-1) throw new IllegalStateException("Missing glyph: "+text);
            var ctx=g.getFontRenderContext();
            var lm=f.getLineMetrics(text,ctx);
            var tl=new TextLayout(text,f,ctx);
            float left=x+(w-tl.getAdvance())/2f, baseline=y+(h+lm.getAscent()-lm.getDescent())/2f;
            g.setColor(color);tl.draw(g,left,baseline);
            Rectangle2D b=tl.getBounds();
            return new Rectangle2D.Double(left+b.getX(),baseline+b.getY(),b.getWidth(),b.getHeight());
        }
    }
    static BufferedImage labels(boolean ambient,Map<String,String> examples) throws Exception {
        BufferedImage b=raster(SIZE,true);
        var g=canvas(b);
        for(Item it:items.values()){
            if(ambient!=it.name.equals("aod")) continue;
            String s=examples.getOrDefault(it.name,it.sample);
            int size=it.size;
            if(it.name.equals("feels")) size=s.length()>6?20:s.length()>5?24:s.length()>4?30:size;
            it.draw(g,s,size);
        }
        g.dispose();return b;
    }
    static BufferedImage frame(double time,BufferedImage text,boolean ambient){
        BufferedImage result=raster(SIZE,false);
        Graphics2D g=canvas(result);
        if(!ambient){
            g.drawImage(art,0,0,480,480,null);
            for(Pane p:panes)p.draw(g,time);
            g.setComposite(AlphaComposite.SrcOver);
        }
        g.drawImage(text,0,0,480,480,null);
        g.dispose();return result;
    }
    static void save(BufferedImage img,String target)throws Exception{
        ImageIO.write(img,"png",new File(target));
    }
    static void layoutReport() throws Exception {
        var paper=raster(480,false);
        var g=canvas(paper);
        int maxCount=0, disk=0; double maxDx=0,maxDy=0, maxWidth=0;
        String brightest="";
        for(int y=0;y<480;y++)for(int x=0;x<480;x++)
            if(Math.hypot(x-239.5,y-239.5)<=240)disk++;
        try (var log=new PrintWriter("validation/visual-metrics.txt","UTF-8")){
            log.println("Desktop Java2D simulation | 480 x 480 | integer pixel coverage, any non-black channel");
            Item normal=items.get("time"), ambient=items.get("aod");
            for(int minute=0;minute<1440;minute++){
                String time=String.format("%02d:%02d",minute/60,minute%60);
                g.setColor(Color.BLACK);g.fillRect(0,0,480,480);
                var bb=normal.draw(g,time,normal.size);
                maxWidth=Math.max(maxWidth,bb.getWidth());
                if(!new Rectangle(normal.x,normal.y,normal.w,normal.h).contains(bb))throw new IOException("Time exceeds box at "+time);
                g.setColor(Color.BLACK);g.fillRect(0,0,480,480);
                var ab=ambient.draw(g,time,ambient.size);
                if(!new Rectangle(ambient.x,ambient.y,ambient.w,ambient.h).contains(ab))throw new IOException("AOD exceeds box at "+time);
                maxDx=Math.max(maxDx, Math.abs(ab.getCenterX()-240));
                maxDy=Math.max(maxDy, Math.abs(ab.getCenterY()-240));
                int lit=0;
                for(int y=ambient.y;y<ambient.y+ambient.h;y++)
                    for(int x=ambient.x;x<ambient.x+ambient.w;x++)
                        if((paper.getRGB(x,y)&0xffffff)!=0)lit++;
                if(lit>maxCount){brightest=time;maxCount=lit;}
                if(Set.of("00:00","08:08","09:44","11:11","20:58","23:59").contains(time))
                    log.printf("%s: active ink %.2f x %.2f, AOD center (%.2f, %.2f), lit %.3f%%%n",time,bb.getWidth(),bb.getHeight(),ab.getCenterX(),ab.getCenterY(),lit*100./disk);
            }
            log.printf("1440 times; maximum active glyph width %.2f; maximum AOD ink offset x %.2f / y %.2f.%n",maxWidth,maxDx,maxDy);
            log.printf("Max simulated lit fraction: %d/%d = %.3f%% at %s%n",maxCount,disk,maxCount*100./disk,brightest);
            for(String[] row:new String[][]{{"heart","240","32"},{"steps","99,999","32"},{"feels","-15°C","30"},{"feels","40°C","34"},{"feels","104°F","30"},{"weather","Partly cloudy","14"},{"weather","Heavy snow","16"}}){
                var item=items.get(row[0]);
                var bb=item.draw(g,row[1],num(row[2]));
                var fits=new Rectangle(item.x,item.y,item.w,item.h).contains(bb);
                log.printf("%s: %.2f x %.2f, box %d x %d, fits %s%n",row[1],bb.getWidth(),bb.getHeight(),item.w,item.h,fits);
                if(!fits)throw new IOException("Sample exceeds box: "+row[1]);
            }
        }
        g.dispose();
    }
    static void movie(String executable)throws Exception{
        Process encoder=new ProcessBuilder(executable,"-hide_banner","-loglevel","error","-y","-f","rawvideo",
            "-pixel_format","bgr24","-video_size",SIZE+"x"+SIZE,"-framerate","10","-i","pipe:0",
            "-an","-c:v","libx264","-crf","15","-preset","fast","-pix_fmt","yuv420p","-movflags","+faststart",
            OUT+"glass_24s.mp4").redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try(var stream=new BufferedOutputStream(encoder.getOutputStream())){
            for(int i=0;i<24*FPS;i++){
                var b=frame(35040+i/(double)FPS,front,false);
                stream.write(((DataBufferByte)b.getRaster().getDataBuffer()).getData());
            }
        }
        if(encoder.waitFor()!=0)throw new IOException("Video encoding failed");
    }
    public static void main(String[] args)throws Exception{
        Locale.setDefault(Locale.ROOT);
        for(String line:new BufferedReader(new InputStreamReader(System.in)).lines().toList()){
            String[] row=line.split("\t",-1);
            if(row[0].equals("pane"))panes.add(new Pane(row));
            else items.put(row[1],new Item(row));
        }
        Files.createDirectories(Path.of(OUT));
        var bg=image("background_clean");
        art=raster(SIZE,false); var g=canvas(art);g.drawImage(bg,0,0,480,480,null);g.dispose();
        front=labels(false, Map.of());
        var active=frame(35040,front,false);
        save(active,OUT+"active.png");
        save(frame(0,labels(true,Map.of()),true),OUT+"aod.png");
        var small=raster(480,true);g=canvas(small);g.drawImage(active,0,0,480,480,null);g.dispose();
        save(small,RES+"drawable-nodpi/preview.png");
        save(frame(35040,labels(false,Map.of("time","20:58","heart","128","steps","99,999","feels","-15°C")),false),OUT+"fit.png");
        System.out.println("Simulated layout. "+panes.size()+" independent panes.");
        layoutReport();
        if(args.length>0)movie(args[0]);
    }
}
