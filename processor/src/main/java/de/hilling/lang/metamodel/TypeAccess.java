package de.hilling.lang.metamodel;

import java.util.Objects;
import java.util.stream.Stream;

import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.PackageElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.WildcardType;
import javax.lang.model.util.Elements;

/**
 * Checks if a class in the given package can name a type, including its type arguments, bounds and array components.
 */
class TypeAccess {

    private final Elements       elements;
    private final PackageElement from;

    TypeAccess(Elements elements, PackageElement from) {
        this.elements = elements;
        this.from = from;
    }

    boolean isAccessible(TypeMirror type) {
        return switch (type.getKind()) {
            case DECLARED -> isDeclaredAccessible((DeclaredType) type);
            case ARRAY -> isAccessible(((ArrayType) type).getComponentType());
            case WILDCARD -> Stream.of(((WildcardType) type).getExtendsBound(), ((WildcardType) type).getSuperBound())
                                   .filter(Objects::nonNull)
                                   .allMatch(this::isAccessible);
            default -> true;
        };
    }

    private boolean isDeclaredAccessible(DeclaredType type) {
        return Stream.iterate(type.asElement(), Objects::nonNull, Element::getEnclosingElement)
                     .allMatch(this::isVisible)
               && isAccessible(type.getEnclosingType())
               && type.getTypeArguments().stream().allMatch(this::isAccessible);
    }

    /** A protected type is inherited by the annotated class, but not by its metamodel. */
    private boolean isVisible(Element element) {
        return !element.getModifiers().contains(Modifier.PRIVATE)
               && (!element.getModifiers().contains(Modifier.PROTECTED) || elements.getPackageOf(element).equals(from));
    }
}
