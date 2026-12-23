package de.hilling.lang.metamodel;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Messager;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;

/**
 * Generate static metamodel for classes, abstract classes and interfaces.
 */
public class MetamodelGenerator extends AbstractProcessor {

    static final String ERROR_MESSAGE = "wrong use of annotation: @GenerateModel is only allowed on classes, "
                                        + "abstract classes and interfaces that are not private";

    private int round;

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        roundEnv.getElementsAnnotatedWith(GenerateModel.class).forEach(this::generateMetamodel);
        if (!roundEnv.processingOver() && round > 20) {
            messager().printMessage(Diagnostic.Kind.ERROR, "possible processing loop detected (21)");
        }
        round++;
        return false;
    }

    private void generateMetamodel(Element element) {
        TypeElement typeElement = (TypeElement) element;
        if (!isAllowed(typeElement)) {
            messager().printMessage(Diagnostic.Kind.ERROR, ERROR_MESSAGE, element, annotationOf(element));
            return;
        }
        messager().printMessage(Diagnostic.Kind.NOTE, "processing " + element);
        new AttributeCollector(processingEnv).collect(typeElement)
                                             .ifPresent(attributes -> writeMetaClass(typeElement, attributes));
    }

    /** The generated class is in the same package and has to see the annotated type. */
    private static boolean isAllowed(TypeElement type) {
        boolean allowedKind = type.getKind() == ElementKind.CLASS || type.getKind() == ElementKind.INTERFACE;
        return allowedKind && Stream.<Element>iterate(type, Objects::nonNull, Element::getEnclosingElement)
                                    .noneMatch(element -> element.getModifiers().contains(Modifier.PRIVATE));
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
        return Collections.singleton(GenerateModel.class.getCanonicalName());
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    private void writeMetaClass(TypeElement element, List<AttributeModel> attributes) {
        try {
            new MetaClassWriter(element, attributes).writeTo(processingEnv.getFiler());
        } catch (IOException e) {
            messager().printMessage(Diagnostic.Kind.ERROR, "Writing metaclass failed", element);
        }
    }

    private Messager messager() {
        return processingEnv.getMessager();
    }

}
