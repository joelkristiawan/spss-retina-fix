package spsshidpi;

import java.awt.GraphicsConfiguration;
import java.awt.image.BufferedImage;
import java.awt.image.RenderedImage;
import java.io.IOException;
import java.lang.ref.SoftReference;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import javax.imageio.ImageIO;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

/** Static methods that patched SPSS code calls in place of the originals. */
public final class Hooks {
    private static final long MAGIC = 0x5350535348694450L; // "SPSSHiDP"
    private static final int CACHED = 64;
    private static final AtomicLong IDS = new AtomicLong();
    private static final Map<Long, SoftReference<HiImage>> CACHE =
        new LinkedHashMap<Long, SoftReference<HiImage>>(16, 0.75f, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<Long, SoftReference<HiImage>> e) {
                return size() > CACHED;
            }
        };

    private Hooks() {}

    /** Replaces GraphicsConfiguration.createCompatibleImage(int,int). */
    public static BufferedImage create(GraphicsConfiguration gc, int w, int h) {
        return new HiImage(w, h, BufferedImage.TYPE_INT_RGB);
    }

    /** Runs before a patched render method returns its image. */
    public static BufferedImage finish(BufferedImage img) {
        return img instanceof HiImage ? ((HiImage) img).sync() : img;
    }

    /** Replaces ImageIO.write in the viewer's image cache; keeps the 2x pixels. */
    public static boolean write(RenderedImage img, String format, ImageOutputStream out) throws IOException {
        if (img instanceof HiImage && ((HiImage) img).hi() != null) {
            HiImage h = (HiImage) img;
            long id = IDS.incrementAndGet();
            out.writeLong(MAGIC);
            out.writeLong(id);
            boolean ok = ImageIO.write(h.hi(), format, out);
            synchronized (CACHE) { CACHE.put(id, new SoftReference<HiImage>(h)); }
            return ok;
        }
        return ImageIO.write(img, format, out);
    }

    /** Replaces ImageIO.read in the viewer's image cache. */
    public static BufferedImage read(ImageInputStream in) throws IOException {
        in.mark();
        long id;
        try {
            if (in.readLong() != MAGIC) { in.reset(); return ImageIO.read(in); }
            id = in.readLong();
        } catch (java.io.EOFException e) {
            in.reset();
            return ImageIO.read(in);
        }
        synchronized (CACHE) {
            SoftReference<HiImage> r = CACHE.get(id);
            HiImage h = r == null ? null : r.get();
            if (h != null) { in.close(); return h; }
        }
        BufferedImage stored = ImageIO.read(in);
        if (stored == null) return null;
        HiImage h = new HiImage(stored).sync();
        synchronized (CACHE) { CACHE.put(id, new SoftReference<HiImage>(h)); }
        return h;
    }
}
