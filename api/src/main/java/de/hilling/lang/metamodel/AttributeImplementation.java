package de.hilling.lang.metamodel;

/**
 * Base class for the {@link Attribute} implementations in generated metamodels.
 *
 * @param <T> Declaring class of the attribute.
 * @param <A> Type of the attribute.
 */
public abstract class AttributeImplementation<T, A> implements Attribute<T, A> {
    private final   String   name;
    private final   Class<T> declaringType;
    private final   Class<A> javaType;

    @SuppressWarnings({"unchecked", "rawtypes"})
    protected AttributeImplementation(String name, Class declaringType, Class javaType) {
        this.javaType = javaType;
        this.name = name;
        this.declaringType = declaringType;
    }

    @Override
    public final String getName() {
        return name;
    }

    @Override
    public final Class<T> getDeclaringType() {
        return declaringType;
    }

    @Override
    public final Class<A> getJavaType() {
        return javaType;
    }

    /**
     * @return simple name of the declaring type and name of the attribute, e.g. {@code Car.model}.
     */
    @Override
    public String toString() {
        return declaringType.getSimpleName() + "." + name;
    }
}
