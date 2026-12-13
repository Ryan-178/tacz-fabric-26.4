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
                        continue;
                    }
                    String shape = checkSignature(targetNode, method);
                    if (shape != null) {
                        problems.add(node.name + "." + method.host + " -> " + target + "." + method.method + " " + shape);
                    }
                }
                // 同名同描述符的私有方法会被 Mixin 当成 overwrite，visibility 冲突时直接崩。
                Map<String, Integer> targetAccess = new HashMap<>();
                for (MethodNode m : targetNode.methods) {
                    targetAccess.put(m.name + m.desc, m.access);
                }
                for (MethodNode m : node.methods) {
                    if (isAnnotated(m)) continue;
                    if (m.name.startsWith("tacz$") || m.name.equals("<init>") || m.name.equals("<clinit>")) continue;
                    Integer access = targetAccess.get(m.name + m.desc);
                    if (access == null) continue;
                    boolean targetPublic = (access & Opcodes.ACC_PUBLIC) != 0;
                    boolean mixinPublic = (m.access & Opcodes.ACC_PUBLIC) != 0;
                    if (targetPublic && !mixinPublic) {
                        problems.add(node.name + "." + m.name + " -> 与 " + target + " 的 public 方法同名同签名（会被当成 overwrite）");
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

    record ProcessedMixin(String host, String method, String desc, int access) {}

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
                    if (v instanceof String s) {
                        out.add(new ProcessedMixin(m.name, s.split("\\(")[0], m.desc, m.access));
                    } else if (v instanceof List<?> list) {
                        for (Object o : list) {
                            if (o instanceof String s) {
                                out.add(new ProcessedMixin(m.name, s.split("\\(")[0], m.desc, m.access));
                            }
                        }
                    }
                }
            }
        }
        return out;
    }

    /**
     * 校验注入方法的参数形状：去掉末尾的 CallbackInfo / CallbackInfoReturnable 后
     * 必须与目标类某个同名重载的参数列表一致，且 static 属性一致。
     */
    private static String checkSignature(ClassNode target, ProcessedMixin mixin) {
        List<String> mixinArgs = new ArrayList<>();
        for (Type t : Type.getArgumentTypes(mixin.desc)) mixinArgs.add(t.getDescriptor());
        boolean hasCallback = false;
        String callback = null;
        if (!mixinArgs.isEmpty()) {
            String last = mixinArgs.get(mixinArgs.size() - 1);
            if (last.startsWith("Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo")) {
                hasCallback = true;
                callback = last;
                mixinArgs.remove(mixinArgs.size() - 1);
            }
        }
        if (!hasCallback) return null;
        boolean mixinStatic = (mixin.access & Opcodes.ACC_STATIC) != 0;
        boolean wantReturnable = callback.contains("CallbackInfoReturnable");
        for (MethodNode m : target.methods) {
            if (!m.name.equals(mixin.method)) continue;
            List<String> args = new ArrayList<>();
            for (Type t : Type.getArgumentTypes(m.desc)) args.add(t.getDescriptor());
            if (!args.equals(mixinArgs)) continue;
            boolean targetStatic = (m.access & Opcodes.ACC_STATIC) != 0;
            if (targetStatic != mixinStatic) {
                return "static 属性不一致（目标 " + (targetStatic ? "static" : "实例") + "）";
            }
            Type ret = Type.getReturnType(m.desc);
            if (wantReturnable && ret.getSort() == Type.VOID) {
                return "目标返回 void，但注入了 CallbackInfoReturnable";
            }
            if (!wantReturnable && ret.getSort() != Type.VOID) {
                return "目标返回 " + ret + "，应注入 CallbackInfoReturnable";
            }
            return null;
        }
        return "参数列表不匹配（注入 " + mixinArgs + "）";
    }

    private static boolean isAnnotated(MethodNode m) {
        if (m.invisibleAnnotations != null) {
            for (AnnotationNode a : m.invisibleAnnotations) {
                if (a.desc.startsWith("Lorg/spongepowered/asm/mixin/")
                        || a.desc.startsWith("Lcom/llamalad7/mixinextras/")) return true;
            }
        }
        if (m.visibleAnnotations != null) {
            for (AnnotationNode a : m.visibleAnnotations) {
                if (a.desc.startsWith("Lorg/spongepowered/asm/mixin/")
                        || a.desc.startsWith("Lcom/llamalad7/mixinextras/")) return true;
            }
        }
        return false;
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
