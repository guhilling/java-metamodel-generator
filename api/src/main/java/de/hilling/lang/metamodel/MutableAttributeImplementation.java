package de.hilling.lang.metamodel;

/**
 * Base class for the {@link MutableAttribute} implementations in generated metamodels.
 *
 * @param <T> Declaring class of the attribute.
 * @param <A> Type of the attribute.
 */
public abstract class MutableAttributeImplementation<T, A>
        extends AttributeImplementation<T, A>
        implements MutableAttribute<T, A> {

    @SuppressWarnings("rawtypes")
    protected MutableAttributeImplementation(String name, Class declaringType, Class javaType) {
        super(name, declaringType, javaType);
    }
}
