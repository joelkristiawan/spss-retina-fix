package spsshidpi;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;

/**
 * A normal 1x BufferedImage that also carries a 2x copy. Everything drawn into it
 * goes to the 2x copy. Java 8's SunGraphics2D picks the 2x copy on Retina screens;
 * code that reads size or pixels (layout, export, printing) sees the 1x image.
 */
public final class HiImage extends BufferedImage implements sun.awt.image.MultiResolutionImage {
    static final int SCALE = 2;
    /** Above this many 2x pixels, stay at 1x rather than risk running out of heap. */
    static final long MAX_PIXELS = 48L * 1000 * 1000;

    private final BufferedImage hi;   // null when the image is too large
    private boolean dirty;

    public HiImage(int w, int h, int type) {
        super(w, h, type);
        BufferedImage b = null;
        if ((long) w * h * SCALE * SCALE <= MAX_PIXELS) {
            try { b = new BufferedImage(w * SCALE, h * SCALE, type); }
            catch (OutOfMemoryError e) { b = null; }
        }
        hi = b;
    }

    /** Rebuilds an image from its stored 2x pixels. */
    HiImage(BufferedImage stored) {
        super(stored.getWidth() / SCALE, stored.getHeight() / SCALE,
              stored.getColorModel().hasAlpha() ? TYPE_INT_ARGB : TYPE_INT_RGB);
        hi = stored;
        dirty = true;
    }

    BufferedImage hi() { return hi; }

    @Override public Graphics2D createGraphics() {
        if (hi == null) return super.createGraphics();
        synchronized (this) { dirty = true; }
        Graphics2D g = hi.createGraphics();
        g.scale(SCALE, SCALE);
        return g;
    }

    /** Brings the 1x pixels up to date with the 2x copy. */
    synchronized HiImage sync() {
        if (dirty && hi != null) {
            Graphics2D g = super.createGraphics();
            g.setComposite(AlphaComposite.Src);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(hi, 0, 0, super.getWidth(), super.getHeight(), null);
            g.dispose();
            dirty = false;
        }
        return this;
    }

    @Override public Image getResolutionVariant(int w, int h) {
        if (hi != null && (w > super.getWidth() || h > super.getHeight())) return hi;
        return sync();
    }

    @Override public List<Image> getResolutionVariants() {
        return hi == null ? Arrays.<Image>asList(this) : Arrays.<Image>asList(this, hi);
    }
}
