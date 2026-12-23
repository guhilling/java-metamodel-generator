package de.hilling.lang.metamodel;

import java.lang.Integer;
import java.lang.Override;
import java.lang.String;
import java.util.List;

public abstract class SimpleObject__Metamodel {
    public static final MutableAttribute<SimpleObject, String> name = new MutableAttributeImplementation<SimpleObject, String>("name", SimpleObject.class, String.class) {
        @Override
        public String readAttribute(SimpleObject object) {
            return object.getName();
        }

        @Override
        public void writeAttribute(SimpleObject object, String value) {
            object.setName(value);
        }
    };

    public static final Attribute<SimpleObject, Integer> age = new AttributeImplementation<SimpleObject, Integer>("age", SimpleObject.class, int.class) {
        @Override
        public Integer readAttribute(SimpleObject object) {
            return object.getAge();
        }
    };

    public static final MutableAttribute<SimpleObject, List<String>> friends = new MutableAttributeImplementation<SimpleObject, List<String>>("friends", SimpleObject.class, List.class) {
        @Override
        public List<String> readAttribute(SimpleObject object) {
            return object.getFriends();
        }

        @Override
        public void writeAttribute(SimpleObject object, List<String> value) {
            object.setFriends(value);
        }
    };

    private static final List<Attribute<SimpleObject, ?>> ATTRIBUTES = List.of(name, age, friends);

    public static List<Attribute<SimpleObject, ?>> attributes() {
        return ATTRIBUTES;
    }
}
