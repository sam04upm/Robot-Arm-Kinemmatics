import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.JavacTask;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import javax.lang.model.element.Modifier;
import javax.tools.ToolProvider;

/** Documentation-only Java parser. No application classes are loaded or modified. */
public final class SourceInventory {
    private static final List<String> rows = new ArrayList<>();
    private static final String HEADER = "source,class,kind,visibility,modifiers,name,type,parameters,extends,implements,origin";

    public static void main(String[] args) throws Exception {
        Path root = (args.length == 0 ? Path.of(".") : Path.of(args[0])).toAbsolutePath().normalize();
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) { throw new IllegalStateException("Use a full JDK, not a JRE."); }
        List<Path> sources = new ArrayList<>();
        for (String tree : List.of("src/main/java", "src/test/java")) {
            try (var files = Files.walk(root.resolve(tree))) {
                sources.addAll(files.filter(p -> p.toString().endsWith(".java")).sorted().toList());
            }
        }
        try (var manager = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            var units = manager.getJavaFileObjectsFromPaths(sources);
            var task = (JavacTask) compiler.getTask(null, manager, null, List.of("-proc:none", "--release", "17"), null, units);
            for (CompilationUnitTree unit : task.parse()) {
                String source = root.relativize(Path.of(unit.getSourceFile().toUri())).toString().replace('\\', '/');
                for (Tree declaration : unit.getTypeDecls()) {
                    if (declaration instanceof ClassTree type) { inspect(source, "", type); }
                }
            }
        }
        Path destination = root.resolve("docs/generated/source-members.csv");
        Files.createDirectories(destination.getParent());
        Files.writeString(destination, HEADER + "\n" + String.join("\n", rows) + "\n", StandardCharsets.UTF_8);
        System.out.println("Parsed " + sources.size() + " Java source files; wrote " + rows.size() + " declarations to " + destination);
    }

    private static void inspect(String source, String outer, ClassTree type) {
        String simple = type.getSimpleName().toString();
        String owner = outer.isEmpty() ? simple : outer + "." + simple;
        String kind = type.getKind().name().toLowerCase();
        Set<Modifier> flags = type.getModifiers().getFlags();
        String visibility = visibility(flags, false);
        add(source, owner, kind, visibility, flags(flags), simple, "", "",
                type.getExtendsClause() == null ? "" : type.getExtendsClause().toString(),
                String.join("; ", type.getImplementsClause().stream().map(Object::toString).toList()), "source");
        List<VariableTree> components = new ArrayList<>();
        List<MethodTree> methods = new ArrayList<>();
        for (Tree member : type.getMembers()) {
            if (member instanceof VariableTree variable) {
                boolean enumValue = kind.equals("enum") && variable.getInitializer() != null
                        && variable.getInitializer().getKind() == Tree.Kind.NEW_CLASS;
                String fieldKind = enumValue ? "enum_value" : "field";
                add(source, owner, fieldKind, visibility(variable.getModifiers().getFlags(), kind.equals("interface")),
                        flags(variable.getModifiers().getFlags()), variable.getName().toString(),
                        variable.getType() == null ? "" : variable.getType().toString(), "", "", "", "source");
                if (kind.equals("record") && !variable.getModifiers().getFlags().contains(Modifier.STATIC)) {
                    components.add(variable);
                }
            } else if (member instanceof MethodTree method) {
                methods.add(method);
                String parameters = String.join(", ", method.getParameters().stream().map(Object::toString).toList());
                boolean constructor = method.getReturnType() == null;
                String thrown = method.getThrows().isEmpty() ? "" : " throws "
                        + String.join(", ", method.getThrows().stream().map(Object::toString).toList());
                add(source, owner, constructor ? "constructor" : "method",
                        visibility(method.getModifiers().getFlags(), kind.equals("interface")),
                        flags(method.getModifiers().getFlags()), constructor ? simple : method.getName().toString(),
                        constructor ? "" : method.getReturnType().toString() + thrown, parameters, "", "", "source");
            } else if (member instanceof ClassTree nested) { inspect(source, owner, nested); }
        }
        if (kind.equals("record")) {
            for (VariableTree component : components) {
                boolean declared = methods.stream().anyMatch(m -> m.getName().contentEquals(component.getName()) && m.getParameters().isEmpty());
                if (!declared) {
                    add(source, owner, "method", "+", "", component.getName().toString(), component.getType().toString(), "", "", "", "implicit record accessor");
                }
            }
            if (methods.stream().noneMatch(m -> m.getReturnType() == null && m.getParameters().size() == components.size())) {
                add(source, owner, "constructor", visibility, "", simple, "",
                        String.join(", ", components.stream().map(c -> c.getType() + " " + c.getName()).toList()),
                        "", "", "implicit canonical constructor");
            }
        } else if (kind.equals("class") && methods.stream().noneMatch(m -> m.getReturnType() == null)) {
            add(source, owner, "constructor", visibility, "", simple, "", "", "", "", "implicit default constructor");
        }
    }

    private static String visibility(Set<Modifier> flags, boolean interfaceMember) {
        if (flags.contains(Modifier.PRIVATE)) { return "-"; }
        if (flags.contains(Modifier.PROTECTED)) { return "#"; }
        if (flags.contains(Modifier.PUBLIC) || interfaceMember) { return "+"; }
        return "~";
    }

    private static String flags(Set<Modifier> flags) {
        return String.join(" ", flags.stream().sorted(Comparator.comparing(Object::toString)).map(Object::toString).toList());
    }

    private static void add(String... cells) {
        rows.add(String.join(",", java.util.Arrays.stream(cells)
                .map(value -> "\"" + value.replaceAll("\\s+", " ").replace("\"", "\"\"") + "\"").toList()));
    }
}
