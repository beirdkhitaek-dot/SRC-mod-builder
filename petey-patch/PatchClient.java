import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Makes the Petey client skip ImGui on phones.
 *
 * usage: java PatchClient <in.jar> <out.jar> <version-suffix>
 *
 * ImGuiManager.renderIfActive() and ImGuiManager.reserveContext() now return at once when the
 * system property "petey.plainmenu" is true. The Petey+ addon sets that property on Pojav / Android
 * (or you can pass -Dpetey.plainmenu=true yourself). Without it nothing changes.
 * fabric.mod.json gets "+<suffix>" on the version.
 */
public class PatchClient implements Opcodes {
    static final String MANAGER = "com/petey/core/imgui/ImGuiManager";

    public static void main(String[] args) throws Exception {
        Path in = Path.of(args[0]);
        Path out = Path.of(args[1]);
        String suffix = args[2];
        boolean manager = false, json = false;

        try (ZipFile zf = new ZipFile(in.toFile()); ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(out))) {
            for (Enumeration<? extends ZipEntry> en = zf.entries(); en.hasMoreElements(); ) {
                ZipEntry e = en.nextElement();
                byte[] data;
                try (InputStream is = zf.getInputStream(e)) {
                    data = is.readAllBytes();
                }
                if (e.getName().equals(MANAGER + ".class")) {
                    data = patchManager(data);
                    manager = true;
                } else if (e.getName().equals("fabric.mod.json")) {
                    String s = new String(data, StandardCharsets.UTF_8);
                    String p = s.replaceFirst("(\"version\"\\s*:\\s*\"[^\"]+?)\"", "$1+" + suffix + "\"");
                    if (p.equals(s)) throw new IllegalStateException("version not found in fabric.mod.json");
                    data = p.getBytes(StandardCharsets.UTF_8);
                    json = true;
                }
                ZipEntry ne = new ZipEntry(e.getName());
                ne.setTime(e.getTime());
                zos.putNextEntry(ne);
                zos.write(data);
                zos.closeEntry();
            }
        }
        if (!manager) throw new IllegalStateException("ImGuiManager.class not found");
        if (!json) throw new IllegalStateException("fabric.mod.json not found");
        System.out.println("patched ImGuiManager, version +" + suffix + " -> " + out);
    }

    static byte[] patchManager(byte[] bytes) {
        ClassNode cn = new ClassNode();
        new ClassReader(bytes).accept(cn, ClassReader.EXPAND_FRAMES);
        int patched = 0;
        for (MethodNode m : cn.methods) {
            if ((m.name.equals("renderIfActive") || m.name.equals("reserveContext")) && m.desc.equals("()V")
                    && (m.access & ACC_STATIC) == 0) {
                InsnList pre = new InsnList();
                LabelNode go = new LabelNode();
                pre.add(new LdcInsnNode("petey.plainmenu"));
                pre.add(new MethodInsnNode(INVOKESTATIC, "java/lang/Boolean", "getBoolean", "(Ljava/lang/String;)Z", false));
                pre.add(new JumpInsnNode(IFEQ, go));
                pre.add(new InsnNode(RETURN));
                pre.add(go);
                pre.add(new FrameNode(F_NEW, 1, new Object[] {MANAGER}, 0, new Object[0]));
                m.instructions.insert(pre);
                patched++;
            }
        }
        if (patched != 2) throw new IllegalStateException("expected to patch 2 methods, patched " + patched);
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        return cw.toByteArray();
    }
}
