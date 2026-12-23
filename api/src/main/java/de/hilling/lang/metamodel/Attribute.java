package de.hilling.lang.metamodel;

/**
 * Description for a read-only attribute of a bean-style class.
 * @param <T> Declaring class of the attribute.
 * @param <A> Type of the attribute.
 */
public interface Attribute<T, A> {
    /**
     * Return the name of the attribute.
     *
     * @return name
     */
    String getName();

    /**
     * Return the managed type representing the type in which
     * the attribute was declared.
     *
     * @return declaring type
     */
    Class<T> getDeclaringType();

    /**
     * Return the declared Java type of the represented attribute.
     * <p>
     * For a primitive attribute this is the primitive type, e.g. {@code int.class}. {@link #readAttribute(Object)}
     * returns the wrapper, so {@link Class#isInstance(Object)} is false for its values and {@link Class#cast(Object)}
     * fails.
     * </p><p>
     * For a generic type this is the erased type, e.g. {@code List.class} for {@code List<String>}.
     * </p>
     *
     * @return Java type
     */
    Class<A> getJavaType();

    /**
     * Retrieve the attribute value from declaring object.
     *
     * @param object the object.
     *
     * @return value of the attribute in given object.
     */
    A readAttribute(T object);
}
