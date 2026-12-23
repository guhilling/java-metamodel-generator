package de.hilling.lang.metamodel;

import java.lang.Override;
import java.lang.String;
import java.util.List;

public abstract class ImmutableObject__Metamodel {
    public static final Attribute<ImmutableObject, String> name = new AttributeImplementation<ImmutableObject, String>("name", ImmutableObject.class, String.class) {
        @Override
        public String readAttribute(ImmutableObject object) {
            return object.getName();
        }
    };

    private static final List<Attribute<ImmutableObject, ?>> ATTRIBUTES = List.of(name);

    public static List<Attribute<ImmutableObject, ?>> attributes() {
        return ATTRIBUTES;
    }

}
