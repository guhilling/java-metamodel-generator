package de.hilling.lang.metamodel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;

/**
 * Finds the attributes of a class: every getter is an attribute, a setter of the same type makes it writable.
 * Accessors that cannot be used are reported at the method.
 */
class AttributeCollector {

    private static final int PREFIX_LENGTH = 3;

    private final Messager messager;
    private final Types    types;
    private final Elements elements;
    private boolean        valid = true;

    AttributeCollector(ProcessingEnvironment environment) {
        messager = environment.getMessager();
        types = environment.getTypeUtils();
        elements = environment.getElementUtils();
    }

    /**
     * @param type the annotated class.
     * @return the attributes in declaration order, or empty if an error was reported.
     */
    Optional<List<AttributeModel>> collect(TypeElement type) {
        if (isGeneric(type)) {
            error(type, "a class with type parameters, its own or of an outer class, cannot have a metamodel");
            return Optional.empty();
        }
        List<ExecutableElement> methods = ElementFilter.methodsIn(type.getEnclosedElements());
        methods.stream()
               .filter(AttributeCollector::isGetterWithoutName)
               .forEach(method -> error(method, "get() is a getter without an attribute name"));
        List<ExecutableElement> getters = methods.stream().filter(method -> isAccessor(method, "get", 0)).toList();
        List<ExecutableElement> setters = methods.stream().filter(method -> isAccessor(method, "set", 1)).toList();

        List<AttributeModel> attributes = new ArrayList<>();
        Set<String> getterNames = new HashSet<>();
        for (ExecutableElement getter : getters) {
            String name = attributeName(getter);
            getterNames.add(name);
            if (isUsable(getter, name)) {
                attributes.add(new AttributeModel(name, getter, findSetter(name, getter, setters),
                                                  types.erasure(getter.getReturnType())));
            }
        }
        setters.stream()
               .filter(setter -> !getterNames.contains(attributeName(setter)))
               .forEach(setter -> messager.printMessage(Diagnostic.Kind.WARNING,
                                                        setter.getSimpleName() + " is ignored: no matching getter",
                                                        setter));
        return valid ? Optional.of(attributes) : Optional.empty();
    }

    /** An inner class that is not static can use the type parameters of its outer class. */
    private static boolean isGeneric(TypeElement type) {
        if (!type.getTypeParameters().isEmpty()) {
            return true;
        }
        return !type.getModifiers().contains(Modifier.STATIC)
               && type.getEnclosingElement() instanceof TypeElement outer && isGeneric(outer);
    }

    private static boolean isGetterWithoutName(ExecutableElement method) {
        return method.getSimpleName().contentEquals("get") && method.getParameters().isEmpty();
    }

    /** JavaBeans names only: the prefix is followed by an upper-case letter. */
    private static boolean isAccessor(ExecutableElement method, String prefix, int parameters) {
        String name = method.getSimpleName().toString();
        return name.startsWith(prefix) && name.length() > PREFIX_LENGTH
               && Character.isUpperCase(name.charAt(PREFIX_LENGTH))
               && method.getParameters().size() == parameters;
    }

    private static String attributeName(ExecutableElement accessor) {
        String name = accessor.getSimpleName().toString().substring(PREFIX_LENGTH);
        return name.substring(0, 1).toLowerCase(Locale.ROOT) + name.substring(1);
    }

    private boolean isUsable(ExecutableElement getter, String name) {
        if (!SourceVersion.isName(name)) {
            return error(getter, "'" + name + "' cannot be used as attribute name");
        }
        if (getter.getReturnType().getKind() == TypeKind.VOID) {
            return error(getter, "a getter must not return void");
        }
        if (!getter.getTypeParameters().isEmpty()) {
            return error(getter, "a getter must not declare a type variable");
        }
        if (!new TypeAccess(elements, elements.getPackageOf(getter)).isAccessible(getter.getReturnType())) {
            return error(getter, "the metamodel cannot access the type " + getter.getReturnType());
        }
        return isCallable(getter);
    }

    private Optional<ExecutableElement> findSetter(String name, ExecutableElement getter,
                                                   List<ExecutableElement> setters) {
        List<ExecutableElement> candidates = setters.stream()
                                                    .filter(setter -> attributeName(setter).equals(name))
                                                    .toList();
        Optional<ExecutableElement> match = candidates.stream()
                                                      .filter(setter -> sameType(setter, getter.getReturnType()))
                                                      .findFirst();
        if (match.isPresent()) {
            return match.filter(this::isCallable);
        }
        candidates.forEach(setter -> error(setter, "the parameter type differs from the type of the getter, "
                                                   + getter.getReturnType()));
        return Optional.empty();
    }

    private boolean sameType(ExecutableElement setter, TypeMirror type) {
        return types.isSameType(setter.getParameters().get(0).asType(), type);
    }

    /** The generated class is in the same package and calls the method on an instance. */
    private boolean isCallable(ExecutableElement accessor) {
        for (Modifier modifier : List.of(Modifier.PRIVATE, Modifier.STATIC)) {
            if (accessor.getModifiers().contains(modifier)) {
                return error(accessor, "an accessor must not be " + modifier);
            }
        }
        if (accessor.getThrownTypes().stream().anyMatch(this::isChecked)) {
            return error(accessor, "an accessor must not throw a checked exception");
        }
        return true;
    }

    private boolean isChecked(TypeMirror exception) {
        return !isSubtype(exception, RuntimeException.class) && !isSubtype(exception, Error.class);
    }

    private boolean isSubtype(TypeMirror type, Class<?> superType) {
        return types.isSubtype(type, elements.getTypeElement(superType.getCanonicalName()).asType());
    }

    /** @return false, so that a check can report and fail in one statement. */
    private boolean error(Element element, String message) {
        messager.printMessage(Diagnostic.Kind.ERROR, message, element);
        valid = false;
        return false;
    }
}
