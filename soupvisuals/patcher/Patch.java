import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;

/**
 * Patches SoupVisuals so it starts on Android launchers (Pojav / Zalith).
 *
 * usage: java Patch <in.jar> <out.jar> <helper-classes-dir> <version-suffix>
 *
 * 1. DiscordRPC.<clinit>: wrap the native library load in try/catch Throwable and fall back
 *    to padej.soup.android.NoopDiscord when it fails (the jar only has a Windows .dll).
 * 2. fabric.mod.json: version gets "+<suffix>" so the build is easy to tell apart.
 * 3. Adds the NoopDiscord helper classes.
 */
public class Patch implements Opcodes {
    static final String RPC = "padej/soup/api/system/discord/utils/DiscordRPC";
    static final String NOOP = "padej/soup/android/NoopDiscord";

    public static void main(String[] args) throws Exception {
        Path in = Path.of(args[0]);
        Path out = Path.of(args[1]);
        Path helperDir = Path.of(args[2]);
        String suffix = args[3];

        boolean patchedRpc = false;
        boolean patchedJson = false;

        try (ZipFile zf = new ZipFile(in.toFile());
             ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(out))) {
            for (Enumeration<? extends ZipEntry> en = zf.entries(); en.hasMoreElements(); ) {
                ZipEntry e = en.nextElement();
                byte[] data;
                try (InputStream is = zf.getInputStream(e)) {
                    data = is.readAllBytes();
                }
                if (e.getName().equals(RPC + ".class")) {
                    data = patchDiscordRpc(data);
                    patchedRpc = true;
                } else if (e.getName().equals("fabric.mod.json")) {
                    String json = new String(data, StandardCharsets.UTF_8);
                    String patched = json.replaceFirst(
                            "(\"version\"\\s*:\\s*\"[^\"]+?)\"", "$1+" + suffix + "\"");
                    if (patched.equals(json)) throw new IllegalStateException("version not found in fabric.mod.json");
                    data = patched.getBytes(StandardCharsets.UTF_8);
                    patchedJson = true;
                }
                ZipEntry ne = new ZipEntry(e.getName());
                ne.setTime(e.getTime());
                zos.putNextEntry(ne);
                zos.write(data);
                zos.closeEntry();
            }
            // helper classes (padej/soup/android/*)
            List<Path> helpers = new ArrayList<>();
            try (var walk = Files.walk(helperDir)) {
                walk.filter(p -> p.toString().endsWith(".class")).forEach(helpers::add);
            }
            if (helpers.isEmpty()) throw new IllegalStateException("no helper classes in " + helperDir);
            for (Path p : helpers) {
                String name = helperDir.relativize(p).toString().replace('\\', '/');
                ZipEntry ne = new ZipEntry(name);
                ne.setTime(0);
                zos.putNextEntry(ne);
                zos.write(Files.readAllBytes(p));
                zos.closeEntry();
                System.out.println("added " + name);
            }
        }
        if (!patchedRpc) throw new IllegalStateException("DiscordRPC.class not found");
        if (!patchedJson) throw new IllegalStateException("fabric.mod.json not found");
        System.out.println("patched DiscordRPC.<clinit>, version +" + suffix + " -> " + out);
    }

    static byte[] patchDiscordRpc(byte[] bytes) {
        ClassNode cn = new ClassNode();
        new ClassReader(bytes).accept(cn, ClassReader.EXPAND_FRAMES);

        MethodNode clinit = null;
        for (MethodNode m : cn.methods) if (m.name.equals("<clinit>")) clinit = m;
        if (clinit == null) throw new IllegalStateException("<clinit> not found");

        AbstractInsnNode ret = null;
        for (AbstractInsnNode n = clinit.instructions.getFirst(); n != null; n = n.getNext()) {
            if (n.getOpcode() == RETURN) ret = n;
        }
        if (ret == null) throw new IllegalStateException("RETURN not found");

        LabelNode start = new LabelNode();
        LabelNode end = new LabelNode();
        LabelNode handler = new LabelNode();
        clinit.instructions.insert(start);
        clinit.instructions.insertBefore(ret, end);

        InsnList h = new InsnList();
        h.add(handler);
        h.add(new FrameNode(F_NEW, 0, new Object[0], 1, new Object[] {"java/lang/Throwable"}));
        h.add(new InsnNode(POP));
        h.add(new MethodInsnNode(INVOKESTATIC, NOOP, "create", "()L" + RPC + ";", false));
        h.add(new FieldInsnNode(PUTSTATIC, RPC, "INSTANCE", "L" + RPC + ";"));
        h.add(new InsnNode(RETURN));
        clinit.instructions.add(h);
        clinit.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, "java/lang/Throwable"));

        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        return cw.toByteArray();
    }
}
