package spsshidpi;

import java.io.File;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import java.util.HashMap;
import java.util.Map;
import jdk.internal.org.objectweb.asm.*;

/** Fixes Java's Retina detection and SPSS's off-screen drawing in memory. Files on disk are not changed. */
public final class Agent implements ClassFileTransformer {
    private static final boolean VERBOSE = Boolean.getBoolean("spsshidpi.verbose");
    private static final String BI = "java/awt/image/BufferedImage";
    private static final String HI = "spsshidpi/HiImage";
    private static final String HOOKS = "spsshidpi/Hooks";
    private static final String OUT = "com/spss/java_client/ui/doc_types/output/";

    /** class -> { method to patch (null = all), number of edits expected } */
    private static final Map<String, Object[]> TARGETS = new HashMap<String, Object[]>();
    static {
        TARGETS.put(OUT + "VizTiler$TileBuilder", new Object[] {"createTile", 1});
        TARGETS.put(OUT + "ViewerImage", new Object[] {null, 2});
        TARGETS.put("com/spss/pivottable/renderers/TileRenderThread$TileRenderTask", new Object[] {"createTile", 1});
        TARGETS.put("com/spss/shared/export/table_export/TableImager", new Object[] {"render", 1});
        TARGETS.put("com/spss/charteditor/ChartImager", new Object[] {"render", 1});
    }

    public static void premain(String args, Instrumentation inst) {
        String v = System.getProperty("java.specification.version", "");
        if (!"1.8".equals(v)) { log("needs Java 1.8, found " + v + "; doing nothing"); return; }
        // The statistics engine starts its own headless Java; it draws nothing on screen.
        if (Boolean.getBoolean("java.awt.headless")) return;
        inst.addTransformer(new Agent());
        try {
            File jar = new File(Agent.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            System.load(new File(jar.getParentFile(), "libspss-hidpi.dylib").getPath());
            Class<?> device = Class.forName("sun.awt.CGraphicsDevice", false, null);
            boolean ok = installScale(device);
            if (!ok) log("could not replace the display scale check");
            else if (VERBOSE) log("display scale check replaced");
        } catch (Throwable e) {
            log("could not replace the display scale check: " + e);
        }
    }

    private static native boolean installScale(Class<?> device);

    static void log(String s) { System.err.println("[spss-hidpi] " + s); }

    @Override public byte[] transform(ClassLoader l, String name, Class<?> c, ProtectionDomain d, byte[] b) {
        Object[] t = name == null ? null : TARGETS.get(name);
        if (t == null) return null;
        try {
            byte[] out = patch(b, (String) t[0], (Integer) t[1]);
            if (out == null) log("unexpected code in " + name + "; left unmodified");
            else if (VERBOSE) log("patched " + name);
            return out;
        } catch (Throwable e) {
            log("could not patch " + name + ": " + e);
            return null;
        }
    }

    static byte[] patch(byte[] in, final String only, int expected) {
        final int[] edits = {0};
        ClassReader r = new ClassReader(in);
        ClassWriter w = new ClassWriter(r, 0);
        r.accept(new ClassVisitor(Opcodes.ASM5, w) {
            @Override public MethodVisitor visitMethod(int a, String n, String desc, String s, String[] ex) {
                MethodVisitor mv = super.visitMethod(a, n, desc, s, ex);
                if (only != null && !only.equals(n)) return mv;
                final boolean render = "render".equals(n) && desc.endsWith(")L" + BI + ";");
                return new MethodVisitor(Opcodes.ASM5, mv) {
                    @Override public void visitTypeInsn(int op, String type) {
                        super.visitTypeInsn(op, render && op == Opcodes.NEW && BI.equals(type) ? HI : type);
                    }
                    @Override public void visitInsn(int op) {
                        if (render && op == Opcodes.ARETURN)
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, HOOKS, "finish", "(L" + BI + ";)L" + BI + ";", false);
                        super.visitInsn(op);
                    }
                    @Override public void visitMethodInsn(int op, String o, String n, String d, boolean itf) {
                        if (render && BI.equals(o) && "<init>".equals(n) && "(III)V".equals(d)) {
                            edits[0]++;
                            super.visitMethodInsn(op, HI, n, d, itf);
                        } else if ("java/awt/GraphicsConfiguration".equals(o) && "createCompatibleImage".equals(n) && "(II)".equals(d.substring(0, 4))) {
                            edits[0]++;
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, HOOKS, "create",
                                "(Ljava/awt/GraphicsConfiguration;II)L" + BI + ";", false);
                        } else if ("javax/imageio/ImageIO".equals(o) && "write".equals(n)
                                && "(Ljava/awt/image/RenderedImage;Ljava/lang/String;Ljavax/imageio/stream/ImageOutputStream;)Z".equals(d)) {
                            edits[0]++;
                            super.visitMethodInsn(op, HOOKS, n, d, false);
                        } else if ("javax/imageio/ImageIO".equals(o) && "read".equals(n)
                                && ("(Ljavax/imageio/stream/ImageInputStream;)L" + BI + ";").equals(d)) {
                            edits[0]++;
                            super.visitMethodInsn(op, HOOKS, n, d, false);
                        } else super.visitMethodInsn(op, o, n, d, itf);
                    }
                };
            }
        }, 0);
        return edits[0] == expected ? w.toByteArray() : null;
    }
}
