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
import javax.lang.model.util.SimpleTypeVisitor14;

/**
 * Checks if a class in the given package can name a type, including its type arguments, bounds and array components.
 */
class TypeAccess extends SimpleTypeVisitor14<Boolean, Void> {

    private final Elements       elements;
    private final PackageElement from;

    TypeAccess(Elements elements, PackageElement from) {
        super(true);
        this.elements = elements;
        this.from = from;
    }

    @Override
    public Boolean visitDeclared(DeclaredType type, Void unused) {
        return Stream.<Element>iterate(type.asElement(), Objects::nonNull, Element::getEnclosingElement)
                     .allMatch(this::isAccessible)
               && visit(type.getEnclosingType())
               && type.getTypeArguments().stream().allMatch(this::visit);
    }

    @Override
    public Boolean visitArray(ArrayType type, Void unused) {
        return visit(type.getComponentType());
    }

    @Override
    public Boolean visitWildcard(WildcardType type, Void unused) {
        return isAccessible(type.getExtendsBound()) && isAccessible(type.getSuperBound());
    }

    private boolean isAccessible(TypeMirror bound) {
        return bound == null || visit(bound);
    }

    /** A protected type is inherited by the annotated class, but not by its metamodel. */
    private boolean isAccessible(Element element) {
        return !element.getModifiers().contains(Modifier.PRIVATE)
               && (!element.getModifiers().contains(Modifier.PROTECTED) || elements.getPackageOf(element).equals(from));
    }
}
