package de.hilling.lang.metamodel;

import static com.google.testing.compile.CompilationSubject.assertThat;
import static com.google.testing.compile.Compiler.javac;

import javax.tools.JavaFileObject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.testing.compile.Compilation;
import com.google.testing.compile.Compiler;
import com.google.testing.compile.JavaFileObjects;

/**
 * Golden files: the generated source is compared as a syntax tree with the expected source next to the bean. The edge
 * cases are in {@link EdgeCaseTableTest}.
 */
public class MetamodelGeneratorTest {

    private Compiler compiler;

    @BeforeEach
    public void setUpCompiler() {
        compiler = javac().withProcessors(new MetamodelVerifier(), new MetamodelGenerator());
    }

    @Test
    public void generateWritableBean() {
        Compilation compilation = compiler.compile(source(SimpleObject.class));

        assertThat(compilation).succeeded();
        assertThat(compilation).generatedSourceFile(SimpleObject__Metamodel.class.getCanonicalName())
                               .hasSourceEquivalentTo(source(SimpleObject__Metamodel.class));
    }

    @Test
    public void generateReadOnlyBean() {
        Compilation compilation = compiler.compile(source(ImmutableObject.class));

        assertThat(compilation).succeeded();
        assertThat(compilation).generatedSourceFile(ImmutableObject__Metamodel.class.getCanonicalName())
                               .hasSourceEquivalentTo(source(ImmutableObject__Metamodel.class));
    }

    @Test
    public void failOnIllegalAnnotation() {
        JavaFileObject illegalSource = source(IllegallyUsedAnnotation.class);
        Compilation compilation = compiler.compile(illegalSource);

        assertThat(compilation).failed();
        assertThat(compilation).hadErrorContaining(MetamodelVerifier.ERROR_MESSAGE)
                               .inFile(illegalSource)
                               .onLine(3)
                               .atColumn(1);
    }

    private JavaFileObject source(Class<?> clazz) {
        return JavaFileObjects.forResource(clazz.getCanonicalName().replace('.', '/') + ".java");
    }
}
