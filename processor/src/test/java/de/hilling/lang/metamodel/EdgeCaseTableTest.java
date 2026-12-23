package de.hilling.lang.metamodel;

import static com.google.testing.compile.Compiler.javac;
import static javax.tools.Diagnostic.Kind.ERROR;
import static javax.tools.Diagnostic.Kind.WARNING;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import javax.tools.Diagnostic;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.google.testing.compile.Compilation;
import com.google.testing.compile.JavaFileObjects;

/**
 * One row per input the processor can meet, with the outcome it has today.
 * <p>
 * A row that works as intended has one outcome. A row with a known defect has two: {@code today}, which the test pins,
 * and {@code wanted}, the behaviour decided for 3.0.0. When a change makes such a row behave as wanted, the test fails
 * and asks to turn the row into a plain one; when it changes the row in any other way, the test fails too. So every
 * change of behaviour is visible here.
 * <p>
 * The outcome of a working row is read the way a client reads it: the generated class is loaded and
 * {@code attributes()} is called, so names, order, Java type and writability are checked, not the generated text.
 * The text is checked by the golden files in {@link MetamodelGeneratorTest}.
 */
class EdgeCaseTableTest {

    static Stream<Row> rows() {
        return Stream.of(
                // --- accessors that work
                works("01", "getter without setter",
                      bean("class A", "public String getName() { return null; }"),
                      model(ro("name", String.class))),
                works("02", "getter with a parameter and setter with two are not accessors",
                      bean("class A",
                           "public String getId() { return null; }",
                           "public String getName(boolean upper) { return null; }",
                           "public void setName(String name, boolean trim) { }"),
                      model(ro("id", String.class))),
                defect("03", "primitive getter", "#177",
                       bean("class A", "public int getAge() { return 0; }"),
                       model(ro("age", Integer.class)),
                       model(ro("age", int.class))),
                works("04", "parameterized type with setter: erased Java type",
                      bean("class A",
                           "public java.util.List<String> getFriends() { return null; }",
                           "public void setFriends(java.util.List<String> friends) { }"),
                      model(rw("friends", List.class))),
                works("05", "attributes() keeps declaration order",
                      bean("class A",
                           "public String getZeta() { return null; }",
                           "public String getAlpha() { return null; }",
                           "public String getMiddle() { return null; }"),
                      model(ro("zeta", String.class), ro("alpha", String.class), ro("middle", String.class))),
                works("06", "overloaded setters, one matching the getter",
                      bean("class A",
                           "public String getX() { return null; }",
                           "public void setX(String x) { }",
                           "public void setX(int x) { }"),
                      model(rw("x", String.class))),
                works("07", "wildcards and arrays",
                      bean("class A",
                           "public java.util.List<? extends Number> getNumbers() { return null; }",
                           "public String[] getTags() { return null; }",
                           "public int[] getIds() { return null; }"),
                      model(ro("numbers", List.class), ro("tags", String[].class), ro("ids", int[].class))),

                // --- setters without a getter (#174: skipped with a warning at the setter)
                works("08", "setter without getter",
                      bean("class A", "public void setName(String name) { }"),
                      model(warning(4, "no matching getter"))),
                works("09", "boolean bean: is-getter is not an accessor, so its setter has no getter",
                      bean("class A",
                           "public boolean isActive() { return false; }",
                           "public void setActive(boolean active) { }"),
                      model(warning(5, "no matching getter"))),
                works("10", "only the setter is overridden in the annotated subclass",
                      List.of(src("p.B", "package p;",
                                  "public class B {",
                                  "    public String getName() { return null; }",
                                  "    public void setName(String name) { }",
                                  "}"),
                              src("p.A", "package p;",
                                  "@de.hilling.lang.metamodel.GenerateModel",
                                  "public class A extends B {",
                                  "    @Override public void setName(String name) { }",
                                  "}")),
                      model(warning(4, "no matching getter"))),

                // --- accessor names (#174: only get/set followed by an upper-case letter are candidates)
                works("11", "lower-case remainder: getaway() is an ordinary method",
                      bean("class A", "public String getaway() { return null; }"),
                      model()),
                works("12", "lower-case remainder: settle(int) is an ordinary method",
                      bean("class A", "public void settle(int x) { }"),
                      model()),
                works("13", "get() has no attribute name and is an ordinary method, as in Supplier",
                      bean("class A", "public String get() { return null; }"),
                      model()),
                works("14", "keyword as attribute name: getDefault()",
                      bean("class A", "public String getDefault() { return null; }"),
                      rejected(error(4, "attribute name"))),
                defect("15", "attribute named like the generator's local variable", "#176",
                       bean("class A", "public String getAttributesList() { return null; }"),
                       broken("incompatible types"),
                       model(ro("attributesList", String.class))),

                // --- accessors that cannot be modelled (#174: compile error at the method)
                works("16", "void getter",
                      bean("class A", "public void getReady() { }"),
                      rejected(error(4, "void"))),
                works("17", "private getter",
                      bean("class A", "private String getSecret() { return null; }"),
                      rejected(error(4, "private"))),
                works("18", "static getter",
                      bean("class A", "public static A getInstance() { return null; }"),
                      rejected(error(4, "static"))),
                works("19", "getter throwing a checked exception",
                      bean("class A", "public String getName() throws java.io.IOException { return null; }"),
                      rejected(error(4, "exception"))),
                works("20", "setter type differs from the getter type",
                      bean("class A",
                           "public String getX() { return null; }",
                           "public void setX(int x) { }"),
                      rejected(error(5, "type"))),
                works("21", "getter with its own type variable",
                      bean("class A", "public <X> X getFoo() { return null; }"),
                      rejected(error(4, "type variable"))),

                works("32", "private setter",
                      bean("class A",
                           "public String getX() { return null; }",
                           "private void setX(String x) { }"),
                      rejected(error(5, "private"))),
                works("33", "setter throwing a checked exception",
                      bean("class A",
                           "public String getX() { return null; }",
                           "public void setX(String x) throws Exception { }"),
                      rejected(error(5, "exception"))),
                works("34", "unchecked exceptions are allowed",
                      bean("class A",
                           "public String getX() throws IllegalStateException { return null; }",
                           "public void setX(String x) throws IllegalArgumentException, Error { }"),
                      model(rw("x", String.class))),
                works("35", "setter of a primitive attribute takes the wrapper type",
                      bean("class A",
                           "public int getX() { return 0; }",
                           "public void setX(Integer x) { }"),
                      rejected(error(5, "type"))),
                works("36", "every unusable accessor is reported, not only the first",
                      bean("class A",
                           "public void getX() { }",
                           "private String getY() { return null; }"),
                      rejected(error(4, "void"), error(5, "private"))),
                works("37", "setter returning the bean",
                      bean("class A",
                           "public String getX() { return null; }",
                           "public A setX(String x) { return this; }"),
                      model(rw("x", String.class))),
                works("38", "type-use annotation on the getter only",
                      List.of(src("p.Nullable",
                                  "package p;",
                                  "@java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)",
                                  "public @interface Nullable { }"),
                              bean("class A",
                                   "public @Nullable String getX() { return null; }",
                                   "public void setX(String x) { }")),
                      model(rw("x", String.class))),

                // --- annotated types (#175: classes, abstract classes and interfaces only)
                works("22", "abstract class",
                      bean("abstract class A", "public abstract String getName();"),
                      model(ro("name", String.class))),
                works("23", "interface",
                      bean("interface A", "String getName();"),
                      model(ro("name", String.class))),
                works("24", "enum",
                      bean("enum A", "RED;", "public String getLabel() { return null; }"),
                      rejected(error(2, "wrong use of annotation"))),
                works("25", "record",
                      bean("record A(int x, int y)"),
                      rejected(error(2, "wrong use of annotation"))),
                works("26", "annotation type",
                      bean("@interface A"),
                      rejected(error(2, "wrong use of annotation"))),
                works("27", "generic class",
                      bean("class A<T>", "public String getName() { return null; }"),
                      rejected(error(3, "type parameter"))),
                works("28", "class in the default package",
                      List.of(src("A",
                                  "@de.hilling.lang.metamodel.GenerateModel",
                                  "public class A {",
                                  "    public String getName() { return null; }",
                                  "}")),
                      "A__Metamodel",
                      model(ro("name", String.class))),
                works("29", "static nested class: metamodel named after the simple name",
                      List.of(src("p.Outer",
                                  "package p;",
                                  "public class Outer {",
                                  "    @de.hilling.lang.metamodel.GenerateModel",
                                  "    public static class Inner {",
                                  "        public String getName() { return null; }",
                                  "    }",
                                  "}")),
                      "p.Inner__Metamodel",
                      model(ro("name", String.class))),
                defect("30", "two nested classes with the same simple name", "#176",
                       List.of(nested("Outer1"), nested("Outer2")),
                       "p.Inner__Metamodel",
                       rejectedButWritten(error("p/Outer2.java", 4, "Writing metaclass failed")),
                       rejected(error("p/Outer2.java", 4, "Outer1.Inner", "Outer2.Inner"))),

                works("39", "private nested class",
                      List.of(src("p.Outer",
                                  "package p;",
                                  "public class Outer {",
                                  "    @de.hilling.lang.metamodel.GenerateModel",
                                  "    private static class Inner {",
                                  "        public String getName() { return null; }",
                                  "    }",
                                  "}")),
                      "p.Inner__Metamodel",
                      rejected(error("p/Outer.java", 3, "wrong use of annotation"))),
                works("40", "nested class in a private class",
                      List.of(src("p.Outer",
                                  "package p;",
                                  "public class Outer {",
                                  "    private static class Hidden {",
                                  "        @de.hilling.lang.metamodel.GenerateModel",
                                  "        public static class Inner {",
                                  "            public String getName() { return null; }",
                                  "        }",
                                  "    }",
                                  "}")),
                      "p.Inner__Metamodel",
                      rejected(error("p/Outer.java", 4, "wrong use of annotation"))),

                // --- build environment
                works("31", "build machine with Turkish default locale",
                      bean("class A", "public String getId() { return null; }"),
                      model(ro("id", String.class)))
                        .withLocale(Locale.forLanguageTag("tr-TR")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rows")
    void row(Row row) {
        Outcome observed = observe(row);
        if (row.wanted() == null) {
            check(row.today(), observed).ifPresent(problem -> fail(problem + "\nobserved: " + observed));
            return;
        }
        if (check(row.wanted(), observed).isEmpty()) {
            fail("row " + row.id() + " now behaves as wanted (" + row.issue() + "): make it a plain row with that outcome");
        }
        check(row.today(), observed).ifPresent(problem -> fail(
                "row " + row.id() + " changed, but not into the wanted outcome (" + row.issue() + "): " + problem
                + "\nobserved: " + observed + "\nwanted:   " + row.wanted()));
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Rows

    private static final Class<?> A_CLASS = Bean.class;

    /** Placeholder for "the annotated class itself", which only exists inside the compilation. */
    private static final class Bean {
    }

    record Row(String id, String title, List<JavaFileObject> sources, String metamodel, Outcome today, Outcome wanted,
               String issue, Locale locale) {

        Row withLocale(Locale newLocale) {
            return new Row(id, title, sources, metamodel, today, wanted, issue, newLocale);
        }

        @Override
        public String toString() {
            return id + " " + title + (wanted == null ? "" : " [" + issue + "]");
        }
    }

    private static Row works(String id, String title, JavaFileObject source, Outcome outcome) {
        return works(id, title, List.of(source), "p.A__Metamodel", outcome);
    }

    private static Row works(String id, String title, List<JavaFileObject> sources, String metamodel, Outcome outcome) {
        return new Row(id, title, sources, metamodel, outcome, null, null, null);
    }

    private static Row works(String id, String title, List<JavaFileObject> sources, Outcome outcome) {
        return works(id, title, sources, "p.A__Metamodel", outcome);
    }

    private static Row defect(String id, String title, String issue, JavaFileObject source, Outcome today,
                              Outcome wanted) {
        return defect(id, title, issue, List.of(source), "p.A__Metamodel", today, wanted);
    }

    private static Row defect(String id, String title, String issue, List<JavaFileObject> sources, Outcome today,
                              Outcome wanted) {
        return defect(id, title, issue, sources, "p.A__Metamodel", today, wanted);
    }

    private static Row defect(String id, String title, String issue, List<JavaFileObject> sources, String metamodel,
                              Outcome today, Outcome wanted) {
        return new Row(id, title, sources, metamodel, today, wanted, issue, null);
    }

    /** {@code p.A} with the annotation on line 2, the declaration on line 3 and the members from line 4. */
    private static JavaFileObject bean(String declaration, String... members) {
        List<String> lines = new ArrayList<>(List.of("package p;", "@de.hilling.lang.metamodel.GenerateModel",
                                                     "public " + declaration + " {"));
        Arrays.stream(members).map(member -> "    " + member).forEach(lines::add);
        lines.add("}");
        return src("p.A", lines.toArray(String[]::new));
    }

    private static JavaFileObject nested(String outer) {
        return src("p." + outer,
                   "package p;",
                   "public class " + outer + " {",
                   "    @de.hilling.lang.metamodel.GenerateModel",
                   "    public static class Inner {",
                   "        public String getName() { return null; }",
                   "    }",
                   "}");
    }

    private static JavaFileObject src(String qualifiedName, String... lines) {
        return JavaFileObjects.forSourceString(qualifiedName, String.join("\n", lines));
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Outcomes

    sealed interface Outcome permits Model, Rejected, Broken, Crash {
    }

    /** Compiles; the metamodel has these attributes in this order, and the processor reported these warnings. */
    record Model(List<Attr> attributes, List<Message> warnings) implements Outcome {
    }

    /** Fails with these errors in the client's sources; {@code written}: the metamodel file was written anyway. */
    record Rejected(List<Message> errors, boolean written) implements Outcome {
    }

    /** Fails because the generated metamodel does not compile. */
    record Broken(String text) implements Outcome {
    }

    /** The processor throws; {@code exception} is the simple name of the root cause. */
    record Crash(String exception) implements Outcome {
    }

    record Attr(String name, Class<?> javaType, boolean mutable) {
    }

    /** {@code texts} are fragments the message must contain. */
    record Message(Diagnostic.Kind kind, String file, long line, List<String> texts) {
    }

    private static Model model(Object... parts) {
        return new Model(Arrays.stream(parts).filter(Attr.class::isInstance).map(Attr.class::cast).toList(),
                         Arrays.stream(parts).filter(Message.class::isInstance).map(Message.class::cast).toList());
    }

    private static Attr ro(String name, Class<?> javaType) {
        return new Attr(name, javaType, false);
    }

    private static Attr rw(String name, Class<?> javaType) {
        return new Attr(name, javaType, true);
    }

    private static Rejected rejected(Message... errors) {
        return new Rejected(List.of(errors), false);
    }

    private static Rejected rejectedButWritten(Message... errors) {
        return new Rejected(List.of(errors), true);
    }

    private static Broken broken(String text) {
        return new Broken(text);
    }

    private static Crash crash(String exception) {
        return new Crash(exception);
    }

    private static Message warning(long line, String... texts) {
        return new Message(WARNING, "p/A.java", line, List.of(texts));
    }

    private static Message error(long line, String... texts) {
        return error("p/A.java", line, texts);
    }

    private static Message error(String file, long line, String... texts) {
        return new Message(ERROR, file, line, List.of(texts));
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Observing and comparing

    private static Outcome observe(Row row) {
        Locale previous = Locale.getDefault();
        if (row.locale() != null) {
            Locale.setDefault(row.locale());
        }
        try {
            Compilation compilation;
            try {
                compilation = javac().withProcessors(new MetamodelGenerator())
                                     .compile(row.sources());
            } catch (RuntimeException e) {
                return new Crash(rootCause(e).getClass().getSimpleName());
            }
            return classify(row, compilation);
        } finally {
            Locale.setDefault(previous);
        }
    }

    private static Outcome classify(Row row, Compilation compilation) {
        List<Message> errors = messages(compilation, ERROR);
        Optional<Message> inGenerated = errors.stream().filter(m -> m.file().contains("__Metamodel")).findFirst();
        if (inGenerated.isPresent()) {
            return new Broken(inGenerated.get().texts().get(0));
        }
        if (compilation.status() == Compilation.Status.FAILURE) {
            return new Rejected(errors, writtenDespiteFailure(row));
        }
        return new Model(attributes(compilation, row.metamodel()), messages(compilation, WARNING));
    }

    /**
     * compile-testing hides generated files once compilation has failed, so the sources are compiled once more with
     * plain javac into a temporary directory.
     */
    private static boolean writtenDespiteFailure(Row row) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        Path output = null;
        try (StandardJavaFileManager files = compiler.getStandardFileManager(null, Locale.ROOT, StandardCharsets.UTF_8)) {
            output = Files.createTempDirectory("edge-case-table");
            files.setLocationFromPaths(StandardLocation.SOURCE_OUTPUT, List.of(output));
            files.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(output));
            JavaCompiler.CompilationTask task = compiler.getTask(Writer.nullWriter(), files, diagnostic -> { }, null,
                                                                 null, row.sources());
            task.setProcessors(List.of(new MetamodelGenerator()));
            task.call();
            return Files.exists(output.resolve(row.metamodel().replace('.', '/') + ".java"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            delete(output);
        }
    }

    private static void delete(Path directory) {
        if (directory == null) {
            return;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<Message> messages(Compilation compilation, Diagnostic.Kind kind) {
        return compilation.diagnostics().stream()
                          .filter(d -> d.getKind() == kind
                                       || kind == WARNING && d.getKind() == Diagnostic.Kind.MANDATORY_WARNING)
                          .map(d -> new Message(kind, d.getSource() == null ? "" : path(d.getSource()),
                                                d.getLineNumber(), List.of(d.getMessage(Locale.ROOT))))
                          .toList();
    }

    private static String path(JavaFileObject file) {
        String path = file.toUri().getPath();
        return path.startsWith("/") ? path.substring(1) : path;
    }

    /** Loads the generated classes and reads {@code attributes()} as a client would. */
    private static List<Attr> attributes(Compilation compilation, String metamodel) {
        try {
            Class<?> metamodelClass = new GeneratedClasses(compilation).loadClass(metamodel);
            List<?> attributes = (List<?>) metamodelClass.getMethod("attributes").invoke(null);
            List<Attr> result = new ArrayList<>();
            for (Object attribute : attributes) {
                Attribute<?, ?> typed = (Attribute<?, ?>) attribute;
                Class<?> javaType = typed.getJavaType() == typed.getDeclaringType() ? A_CLASS : typed.getJavaType();
                result.add(new Attr(typed.getName(), javaType, typed instanceof MutableAttribute));
            }
            return result;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("cannot read attributes() of " + metamodel, e);
        }
    }

    private static Optional<String> check(Outcome expected, Outcome observed) {
        if (expected.getClass() != observed.getClass()) {
            return Optional.of("expected " + expected + " but observed " + observed.getClass().getSimpleName());
        }
        if (expected instanceof Model model) {
            Model actual = (Model) observed;
            if (!model.attributes().equals(actual.attributes())) {
                return Optional.of("attributes: expected " + model.attributes() + " but were " + actual.attributes());
            }
            return checkMessages("warnings", model.warnings(), actual.warnings());
        }
        if (expected instanceof Rejected rejected) {
            Rejected actual = (Rejected) observed;
            if (rejected.written() != actual.written()) {
                return Optional.of("metamodel file written: expected " + rejected.written() + " but was " + actual.written());
            }
            return checkMessages("errors", rejected.errors(), actual.errors());
        }
        if (expected instanceof Broken broken) {
            String text = ((Broken) observed).text();
            return text.contains(broken.text())
                   ? Optional.empty()
                   : Optional.of("generated code error should contain '" + broken.text() + "' but was: " + text);
        }
        return expected.equals(observed) ? Optional.empty() : Optional.of("expected " + expected);
    }

    private static Optional<String> checkMessages(String what, List<Message> expected, List<Message> actual) {
        if (expected.size() != actual.size()) {
            return Optional.of(what + ": expected " + expected + " but were " + actual);
        }
        for (int i = 0; i < expected.size(); i++) {
            Message want = expected.get(i);
            Message got = actual.get(i);
            String text = got.texts().get(0);
            boolean matches = want.kind() == got.kind() && want.file().equals(got.file()) && want.line() == got.line()
                              && want.texts().stream().allMatch(text::contains);
            if (!matches) {
                return Optional.of(what + ": expected " + want + " but was " + got);
            }
        }
        return Optional.empty();
    }

    private static Throwable rootCause(Throwable throwable) {
        Throwable root = throwable;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root;
    }

    /** The class files of one compilation, loaded on top of the test class path (which has the API). */
    private static final class GeneratedClasses extends ClassLoader {

        private final Map<String, byte[]> classes = new HashMap<>();

        GeneratedClasses(Compilation compilation) {
            super(EdgeCaseTableTest.class.getClassLoader());
            for (JavaFileObject file : compilation.generatedFiles()) {
                if (file.getKind() == JavaFileObject.Kind.CLASS) {
                    String path = path(file);
                    String name = path.substring(path.indexOf('/') + 1, path.length() - ".class".length());
                    classes.put(name.replace('/', '.'), read(file));
                }
            }
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            byte[] bytes = classes.get(name);
            if (bytes == null) {
                throw new ClassNotFoundException(name);
            }
            return defineClass(name, bytes, 0, bytes.length);
        }

        private static byte[] read(JavaFileObject file) {
            try (InputStream in = file.openInputStream()) {
                return in.readAllBytes();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
