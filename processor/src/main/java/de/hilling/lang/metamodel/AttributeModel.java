package de.hilling.lang.metamodel;

import java.util.Optional;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.type.TypeMirror;

/**
 * One attribute of the annotated class.
 *
 * @param name   attribute name.
 * @param getter method that reads the attribute.
 * @param setter method that writes it, empty for a read-only attribute.
 */
record AttributeModel(String name, ExecutableElement getter, Optional<ExecutableElement> setter) {

    TypeMirror type() {
        return getter.getReturnType();
    }

    boolean writable() {
        return setter.isPresent();
    }
}
