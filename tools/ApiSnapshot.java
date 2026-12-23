import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedOptions;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.RecordComponentElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.TypeParameterElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.TypeVariable;
import javax.lang.model.type.WildcardType;
import javax.lang.model.util.ElementFilter;
import javax.tools.Diagnostic;

/**
 * Writes the signatures of the public API to a file, for docs/api/signatures.txt. An annotation processor, since javac
 * knows what the class files and javap lose or print differently from version to version.
 *
 *     javac -proc:only -processorpath build/tools -processor ApiSnapshot -Aout=build/api.txt <sources>
 *
 * A type is a part of the API if it and the types around it are public or protected and none is marked @Internal.
 * A signature of the API which names a type of the kit that is not a part of it is an error. Names of parameters are left
 * out: a change of them breaks nobody. Of the class R of the resources only the names are written.
 */
@SupportedAnnotationTypes("*")
@SupportedOptions("out")
public final class ApiSnapshot extends AbstractProcessor {
    private final TreeMap<String, String> types = new TreeMap<>();
    private final TreeSet<String> packages = new TreeSet<>();
    private final TreeSet<String> resources = new TreeSet<>();
    private final List<TypeElement> roots = new ArrayList<>();

    @Override public SourceVersion getSupportedSourceVersion() { return SourceVersion.latest(); }

    @Override public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        roots.addAll(ElementFilter.typesIn(round.getRootElements()));
        if (!round.processingOver()) return false;
        for (TypeElement type : roots) packages.add(packageOf(type));
        for (TypeElement type : roots) {
            if (type.getSimpleName().contentEquals("R")) resources(type);
            else add(type);
        }
        StringBuilder text = new StringBuilder("# The public API of the kit, written by \"bash test.sh --update-api\". Do not edit.\n");
        types.values().forEach(text::append);
        if (!resources.isEmpty()) text.append("\nresources\n");
        for (String name : resources) text.append("    ").append(name).append('\n');
        try {
            Files.writeString(Path.of(processingEnv.getOptions().get("out")), text);
        } catch (IOException e) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, e.toString());
        }
        return false;
    }

    private void resources(TypeElement r) {
        for (TypeElement kind : ElementFilter.typesIn(r.getEnclosedElements())) {
            for (VariableElement name : ElementFilter.fieldsIn(kind.getEnclosedElements())) {
                resources.add(kind.getSimpleName() + " " + name.getSimpleName());
            }
        }
    }

    private void add(TypeElement type) {
        if (!isApi(type)) return;
        StringBuilder text = new StringBuilder("\n");
        text.append(modifiers(type)).append(kind(type)).append(' ').append(type.getQualifiedName())
                .append(parameters(type.getTypeParameters(), type));
        boolean record = type.getKind() == ElementKind.RECORD;
        List<String> components = new ArrayList<>();
        for (RecordComponentElement c : type.getRecordComponents()) {
            components.add(name(c.asType(), type) + " " + c.getSimpleName());
        }
        if (record) text.append('(').append(String.join(", ", components)).append(')');
        TypeMirror parent = type.getSuperclass();
        if (parent.getKind() != TypeKind.NONE && !record && type.getKind() != ElementKind.ENUM
                && !parent.toString().equals("java.lang.Object")) text.append(" extends ").append(name(parent, type));
        if (!type.getInterfaces().isEmpty()) {
            text.append(type.getKind().isInterface() ? " extends " : " implements ").append(names(type.getInterfaces(), type));
        }
        text.append('\n');

        TreeSet<String> constructors = new TreeSet<>();
        TreeMap<String, String> fields = new TreeMap<>(), methods = new TreeMap<>();   // by name
        for (Element member : type.getEnclosedElements()) {
            if (!isVisible(member) || member.getKind() == ElementKind.RECORD_COMPONENT) continue;
            if (member.getKind() == ElementKind.ENUM_CONSTANT) {
                text.append("    ").append(member.getSimpleName()).append('\n');   // in the order of the source: compareTo
            } else if (member instanceof VariableElement field) {
                Object value = field.getConstantValue();
                fields.put(field.getSimpleName().toString(), modifiers(field) + name(field.asType(), field) + " " + field.getSimpleName()
                        + (value == null ? "" : " = " + processingEnv.getElementUtils().getConstantExpression(value)));
            } else if (member instanceof ExecutableElement method) {
                boolean constructor = method.getKind() == ElementKind.CONSTRUCTOR;
                if (record && isOfRecord(method, type) || type.getKind() == ElementKind.ENUM && isOfEnum(method)) continue;
                String line = signature(method, type, constructor);
                if (constructor) constructors.add(line);
                else methods.put(method.getSimpleName() + " " + line, line);
            }
        }
        for (Collection<String> lines : List.of(fields.values(), constructors, methods.values())) {
            for (String line : lines) text.append("    ").append(line).append('\n');
        }
        types.put(type.getQualifiedName().toString(), text.toString());
        ElementFilter.typesIn(type.getEnclosedElements()).forEach(this::add);
    }

    private String signature(ExecutableElement method, TypeElement type, boolean constructor) {
        StringBuilder text = new StringBuilder(modifiers(method));
        String generics = parameters(method.getTypeParameters(), method);
        if (!generics.isEmpty()) text.append(generics).append(' ');
        if (!constructor) text.append(name(method.getReturnType(), method)).append(' ');
        text.append(constructor ? type.getSimpleName() : method.getSimpleName());
        String parameters = names(types(method.getParameters()), method);
        if (method.isVarArgs()) parameters = parameters.substring(0, parameters.length() - 2) + "...";
        text.append('(').append(parameters).append(')');
        if (!method.getThrownTypes().isEmpty()) text.append(" throws ").append(names(method.getThrownTypes(), method));
        return text.toString();
    }

    private static List<TypeMirror> types(List<? extends Element> elements) {
        return elements.stream().map(Element::asType).collect(Collectors.toList());
    }

    /** What every record has: the constructor and the accessors of its components, equals and the like. */
    private static boolean isOfRecord(ExecutableElement method, TypeElement record) {
        List<? extends RecordComponentElement> components = record.getRecordComponents();
        String name = method.getSimpleName().toString();
        return method.getKind() == ElementKind.CONSTRUCTOR
                ? types(method.getParameters()).toString().equals(types(components).toString())
                : components.stream().anyMatch(c -> method.equals(c.getAccessor()))
                || (name.equals("toString") || name.equals("hashCode")) && method.getParameters().isEmpty()
                || name.equals("equals") && types(method.getParameters()).toString().equals("[java.lang.Object]");
    }

    private static boolean isOfEnum(ExecutableElement method) {
        return method.getSimpleName().contentEquals("values") && method.getParameters().isEmpty()
                || method.getSimpleName().contentEquals("valueOf") && types(method.getParameters()).toString().equals("[java.lang.String]");
    }

    /** A protected member of a final class is out of reach of everybody. */
    private static boolean isVisible(Element e) {
        Set<Modifier> modifiers = e.getModifiers();
        return modifiers.contains(Modifier.PUBLIC) || modifiers.contains(Modifier.PROTECTED)
                && !e.getEnclosingElement().getModifiers().contains(Modifier.FINAL);
    }

    private static boolean isApi(TypeElement type) {
        for (Element e = type; e instanceof TypeElement; e = e.getEnclosingElement()) {
            if (!isVisible(e) || e.getAnnotationMirrors().stream()
                    .anyMatch(a -> a.getAnnotationType().asElement().getSimpleName().contentEquals("Internal"))) return false;
        }
        return true;
    }

    private String modifiers(Element e) {
        StringBuilder text = new StringBuilder(processingEnv.getElementUtils().isDeprecated(e) ? "@Deprecated " : "");
        boolean type = e instanceof TypeElement;
        for (Modifier m : e.getModifiers()) {
            if (m == Modifier.SYNCHRONIZED || m == Modifier.NATIVE || m == Modifier.STRICTFP || m == Modifier.TRANSIENT
                    || m == Modifier.VOLATILE) continue;
            // What the kind of the type says already
            if (type && (m == Modifier.ABSTRACT && e.getKind().isInterface() || m == Modifier.STATIC && e.getKind() != ElementKind.CLASS
                    || m == Modifier.FINAL && e.getKind() != ElementKind.CLASS)) continue;
            text.append(m).append(' ');
        }
        return text.toString();
    }

    private static String kind(TypeElement type) {
        return switch (type.getKind()) {
            case ENUM -> "enum";
            case RECORD -> "record";
            case INTERFACE -> "interface";
            case ANNOTATION_TYPE -> "@interface";
            default -> "class";
        };
    }

    private String parameters(List<? extends TypeParameterElement> parameters, Element user) {
        if (parameters.isEmpty()) return "";
        List<String> names = new ArrayList<>();
        for (TypeParameterElement p : parameters) {
            List<String> bounds = new ArrayList<>();
            for (TypeMirror bound : p.getBounds()) {
                if (!bound.toString().equals("java.lang.Object")) bounds.add(name(bound, user));
            }
            names.add(p.getSimpleName() + (bounds.isEmpty() ? "" : " extends " + String.join(" & ", bounds)));
        }
        return "<" + String.join(", ", names) + ">";
    }

    private String names(List<? extends TypeMirror> types, Element user) {
        return types.stream().map(t -> name(t, user)).collect(Collectors.joining(", "));
    }

    /** The name of a type, java.lang without its package. */
    private String name(TypeMirror type, Element user) {
        if (type instanceof ArrayType array) return name(array.getComponentType(), user) + "[]";
        if (type instanceof TypeVariable variable) return variable.asElement().getSimpleName().toString();
        if (type instanceof WildcardType wildcard) {
            return wildcard.getExtendsBound() != null ? "? extends " + name(wildcard.getExtendsBound(), user)
                    : wildcard.getSuperBound() != null ? "? super " + name(wildcard.getSuperBound(), user) : "?";
        }
        if (!(type instanceof DeclaredType declared)) return type.getKind().toString().toLowerCase(java.util.Locale.ROOT);
        TypeElement element = (TypeElement) declared.asElement();
        if (packages.contains(packageOf(element)) && !isApi(element)) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR,
                    "the public API names " + element.getQualifiedName() + ", which is not a part of it", user);
        }
        String name = element.getQualifiedName().toString();
        if (packageOf(element).equals("java.lang")) name = name.substring("java.lang.".length());
        return name + (declared.getTypeArguments().isEmpty() ? "" : "<" + names(declared.getTypeArguments(), user) + ">");
    }

    private String packageOf(Element e) {
        return processingEnv.getElementUtils().getPackageOf(e).getQualifiedName().toString();
    }
}
