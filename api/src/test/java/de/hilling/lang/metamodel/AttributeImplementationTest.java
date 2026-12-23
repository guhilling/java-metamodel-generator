package de.hilling.lang.metamodel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AttributeImplementationTest {

    private final TestImplementation nameAttribute = new TestImplementation();

    @Test
    void checkCorrectInfo() {
        assertEquals("name", nameAttribute.getName());
        assertEquals(String.class, nameAttribute.getJavaType());
        assertEquals(SampleBean.class, nameAttribute.getDeclaringType());
    }

    @Test
    void printsDeclaringTypeAndName() {
        assertEquals("SampleBean.name", nameAttribute.toString());
    }

    static class TestImplementation extends MutableAttributeImplementation<SampleBean, String> {

        public TestImplementation() {
            super("name", SampleBean.class, String.class);
        }
        @Override
        public String readAttribute(SampleBean bean) {
            return bean.getName();
        }

        @Override
        public void writeAttribute(SampleBean bean, String name) {
            bean.setName(name);
        }
    }
}
