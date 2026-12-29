import java.awt.*; import java.awt.image.*; import java.io.*; import javax.imageio.ImageIO;
import spsshidpi.*;
public class SelfTest {
  static int fail=0; static void ck(String n, boolean ok){ System.out.println((ok?"PASS ":"FAIL ")+n); if(!ok) fail++; }
  static void paint(BufferedImage b){ Graphics2D g=(Graphics2D)b.getGraphics(); g.setColor(Color.white); g.fillRect(0,0,b.getWidth(),b.getHeight());
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON); g.setColor(Color.black); g.setFont(new Font("SansSerif",0,12)); g.drawString("Frequency 10.00",5,20); g.dispose(); }
  static BufferedImage screen(Image i,int scale,boolean src){ BufferedImage s=new BufferedImage(120*scale,30*scale,1); Graphics2D g=s.createGraphics(); g.scale(scale,scale);
    if(src) g.drawImage(i,0,0,120,30,0,0,120,30,null); else g.drawImage(i,0,0,null); g.dispose(); return s; }
  static long diff(BufferedImage a,BufferedImage b){ long d=0; for(int y=0;y<a.getHeight();y++)for(int x=0;x<a.getWidth();x++) d+=Math.abs((a.getRGB(x,y)&255)-(b.getRGB(x,y)&255)); return d; }
  public static void main(String[] a) throws Exception {
    for (String c : new String[]{"com.spss.java_client.ui.doc_types.output.VizTiler$TileBuilder","com.spss.java_client.ui.doc_types.output.ViewerImage","com.spss.pivottable.renderers.TileRenderThread$TileRenderTask","com.spss.shared.export.table_export.TableImager","com.spss.charteditor.ChartImager"})
      try { Class<?> k=Class.forName(c,false,SelfTest.class.getClassLoader()); k.getDeclaredMethods(); java.lang.reflect.Method m=Class.class.getMethod("forName",String.class); sun.misc.Unsafe.class.getName(); java.lang.invoke.MethodHandles.lookup(); 
        java.lang.reflect.Field f=sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); f.setAccessible(true); ((sun.misc.Unsafe)f.get(null)).ensureClassInitialized(k); ck("verifies "+k.getSimpleName(),true);
      } catch(Throwable t){ ck("verifies "+c+" "+t,false); }
    BufferedImage ref=new BufferedImage(240,60,1); Graphics2D g=ref.createGraphics(); g.scale(2,2); g.setColor(Color.white); g.fillRect(0,0,120,30);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON); g.setColor(Color.black); g.setFont(new Font("SansSerif",0,12)); g.drawString("Frequency 10.00",5,20);
    BufferedImage old=new BufferedImage(120,30,1); paint(old);
    BufferedImage hi=Hooks.create(null,120,30); paint(hi);
    ck("logical size unchanged", hi.getWidth()==120&&hi.getHeight()==30);
    ck("stock image is blurry at 2x (control)", diff(screen(old,2,false),ref)>0);
    ck("patched image is exact at 2x", diff(screen(hi,2,false),ref)==0);
    ck("patched image is exact at 2x, source-rect draw", diff(screen(hi,2,true),ref)==0);
    Hooks.finish(hi); ck("1x pixels are filled in for export", diff(hi,new BufferedImage(120,30,1))>0 && (hi.getRGB(1,1)&0xffffff)==0xffffff);
    java.lang.reflect.Constructor<?> k=Class.forName("com.spss.java_client.ui.doc_types.output.ViewerImage").getDeclaredConstructors()[0];
    for(java.lang.reflect.Constructor<?> q:Class.forName("com.spss.java_client.ui.doc_types.output.ViewerImage").getDeclaredConstructors()) if(q.getParameterTypes().length==4) k=q;
    k.setAccessible(true); Object v=k.newInstance(null,hi,true,true); java.lang.reflect.Method get=v.getClass().getDeclaredMethod("get"); get.setAccessible(true);
    BufferedImage back=(BufferedImage)get.invoke(v); ck("survives SPSS image cache", back!=null&&back.getWidth()==120&&diff(screen(back,2,false),ref)==0);
    java.lang.reflect.Field cf=Hooks.class.getDeclaredField("CACHE"); cf.setAccessible(true); ((java.util.Map)cf.get(null)).clear();
    back=(BufferedImage)get.invoke(v); ck("survives cache after memory is reclaimed", back.getWidth()==120&&diff(screen(back,2,false),ref)==0&&diff(back,hi)==0);
    Object v2=k.newInstance(null,old,true,true); ck("ordinary images still round-trip", diff((BufferedImage)get.invoke(v2),old)==0);
    BufferedImage big=new HiImage(9000,3000,1); paint(big); ck("oversized image falls back to 1x", diff(big.getSubimage(0,0,120,30),old)==0);
    System.out.println(fail==0?"ALL PASSED":fail+" FAILED"); System.exit(fail);
  }
}
