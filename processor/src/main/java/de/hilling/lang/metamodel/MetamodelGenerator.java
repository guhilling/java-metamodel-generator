package de.hilling.lang.metamodel;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;
import javax.tools.Diagnostic;

/**
 * Generate static metamodel for classes, abstract classes and interfaces.
 */
public class MetamodelGenerator extends AbstractProcessor {

    static final String ERROR_MESSAGE = "wrong use of annotation: @GenerateModel is only allowed on classes, "
                                        + "abstract classes and interfaces that are not private";

    /** Qualified name of each annotated type by the qualified name of its metamodel. */
    private final Map<String, String> beanByMetamodel = new HashMap<>();

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        List<TypeElement> types = ElementFilter.typesIn(roundEnv.getElementsAnnotatedWith(GenerateModel.class)).stream()
                                               .filter(this::checkAllowed)
                                               .toList();
        // Check all names before writing, so that no file is written for either of two clashing types.
        Set<String> clashing = types.stream().filter(type -> !checkUnique(type)).map(this::metamodelName)
                                    .collect(Collectors.toSet());
        types.stream().filter(type -> !clashing.contains(metamodelName(type))).forEach(this::generateMetamodel);
        return false;
    }

    private void generateMetamodel(TypeElement type) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.NOTE, "processing " + type);
        new AttributeCollector(processingEnv).collect(type)
                                             .ifPresent(attributes -> writeMetaClass(type, attributes));
    }

    /** The generated class is in the same package and has to see the annotated type. */
    private boolean checkAllowed(TypeElement type) {
        boolean allowedKind = type.getKind() == ElementKind.CLASS || type.getKind() == ElementKind.INTERFACE;
        boolean allowed = allowedKind && Stream.<Element>iterate(type, Objects::nonNull, Element::getEnclosingElement)
                                               .noneMatch(element -> element.getModifiers().contains(Modifier.PRIVATE));
        if (!allowed) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, ERROR_MESSAGE, type, annotationOf(type));
        }
        return allowed;
    }

    /** Nested types share a metamodel name if their simple names are equal. */
    private boolean checkUnique(TypeElement type) {
        String other = beanByMetamodel.putIfAbsent(metamodelName(type), type.getQualifiedName().toString());
        if (other == null) {
            return true;
        }
        error(type, "the metamodels of " + other + " and " + type.getQualifiedName() + " have the same name, "
                    + metamodelName(type));
        return false;
    }

    private String metamodelName(TypeElement type) {
        return processingEnv.getElementUtils().getPackageOf(type).getQualifiedName() + "."
               + MetaClassWriter.metaClassName(type);
    }

    private static AnnotationMirror annotationOf(Element element) {
        return element.getAnnotationMirrors().stream()
                      .filter(mirror -> ((TypeElement) mirror.getAnnotationType().asElement())
                              .getQualifiedName().contentEquals(GenerateModel.class.getCanonicalName()))
                      .findFirst()
                      .orElseThrow();
    }

    @Override
    public Set<String> getSupportedAnnotationTypes() {
        return Set.of(GenerateModel.class.getCanonicalName());
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    private void writeMetaClass(TypeElement type, List<AttributeModel> attributes) {
        try {
            new MetaClassWriter(type, attributes).writeTo(processingEnv.getFiler());
        } catch (IOException e) {
            error(type, "Writing metaclass failed: " + e.getMessage());
        }
    }

    private void error(TypeElement type, String message) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message, type);
    }
}
