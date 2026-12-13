import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.nio.file.*;
import java.util.*;

/**
 * 离线校验所有 Mixin 的注入点方法名在目标类里真实存在。
 *
 * <p>服务端跑不起来客户端 mixin，而 26.4 的注入点是字符串方法名，
 * 写错只会在客户端启动时炸。这个脚本把「炸点」提前到构建阶段。</p>
 */
public class MixinCheck {
    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        Path classRoot = Path.of(args[1]);
        List<Path> mixinClasses = Files.walk(classRoot)
                .filter(p -> p.toString().endsWith(".class"))
                .toList();
        int checked = 0;
        List<String> problems = new ArrayList<>();
        for (Path p : mixinClasses) {
            byte[] bytes = Files.readAllBytes(p);
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            if (node.invisibleAnnotations == null) continue;
            AnnotationNode mixinAnn = node.invisibleAnnotations.stream()
                    .filter(a -> a.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")).findFirst().orElse(null);
            if (mixinAnn == null) {
                continue;
            }

            List<String> targets = new ArrayList<>();
            for (int i = 0; i < mixinAnn.values.size(); i += 2) {
                String key = (String) mixinAnn.values.get(i);
                Object value = mixinAnn.values.get(i + 1);
                if (!"value".equals(key)) continue;
                if (!(value instanceof java.util.List)) continue;
                java.util.List<?> list = (java.util.List<?>) value;
                for (Object o : list) {
                    if (o instanceof Type) targets.add(((Type) o).getInternalName());
                }
            }
            for (String target : targets) {
                ClassNode targetNode = readFromJar(jar, target);
                if (targetNode == null) {
                    problems.add(node.name + " -> 目标类不存在: " + target);
                    continue;
                }
                Set<String> names = new HashSet<>();
                for (MethodNode m : targetNode.methods) names.add(m.name);
                for (ProcessedMixin method : injectedMethods(node)) {
                    checked++;
                    if (!names.contains(method.method)) {
                        problems.add(node.name + "." + method.host + " -> " + target + " 没有方法 " + method.method);
                    }
                }
            }
        }
        System.out.println("已校验注入点: " + checked);
        if (problems.isEmpty()) {
            System.out.println("全部通过");
        } else {
            problems.forEach(p -> System.out.println("FAIL " + p));
            System.exit(1);
        }
    }

    record ProcessedMixin(String host, String method) {}

    private static List<ProcessedMixin> injectedMethods(ClassNode node) {
        List<ProcessedMixin> out = new ArrayList<>();
        for (MethodNode m : node.methods) {
            java.util.List<AnnotationNode> anns = new java.util.ArrayList<>();
            if (m.invisibleAnnotations != null) anns.addAll(m.invisibleAnnotations);
            if (m.visibleAnnotations != null) anns.addAll(m.visibleAnnotations);
            for (AnnotationNode a : anns) {
                String desc = a.desc;
                if (!desc.startsWith("Lorg/spongepowered/asm/mixin/injection/")
                        && !desc.startsWith("Lcom/llamalad7/mixinextras/")) continue;
                for (int i = 0; i < a.values.size(); i += 2) {
                    if (!"method".equals(a.values.get(i))) continue;
                    Object v = a.values.get(i + 1);
                    if (v instanceof String s) out.add(new ProcessedMixin(m.name, s.split("\\(")[0]));
                    else if (v instanceof List<?> list) {
                        for (Object o : list) if (o instanceof String s) out.add(new ProcessedMixin(m.name, s.split("\\(")[0]));
                    }
                }
            }
        }
        return out;
    }

    private static ClassNode readFromJar(Path jar, String internalName) throws Exception {
        try (var fs = FileSystems.newFileSystem(jar)) {
            Path entry = fs.getPath(internalName + ".class");
            if (!Files.exists(entry)) return null;
            ClassNode n = new ClassNode();
            new ClassReader(Files.readAllBytes(entry)).accept(n, 0);
            return n;
        }
    }
}
