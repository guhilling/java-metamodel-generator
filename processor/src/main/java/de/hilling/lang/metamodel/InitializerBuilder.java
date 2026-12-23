package de.hilling.lang.metamodel;

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

/**
 * Creates the initializers for the attributes.
 * <p>
 *     This class generates the code for the getter and setter access.
 * </p>
 */
class InitializerBuilder {
    private static final String BEAN_PARAMETER_NAME = "object";

    private final TypeName      attributeTypeName;
    private final TypeName      classTypeName;
    private final AttributeModel attribute;

    InitializerBuilder(TypeElement beanType, AttributeModel attribute) {
        this.attribute = attribute;
        attributeTypeName = TypeName.get(attribute.type()).box();
        classTypeName = TypeName.get(beanType.asType());
    }

    CodeBlock invoke() {
        final CodeBlock.Builder builder = CodeBlock.builder();
        builder.addStatement("$N = $L", attribute.name(), createAttributeImplementation());
        return builder.build();
    }

    private TypeSpec createAttributeImplementation() {
        final ParameterizedTypeName superinterface = implementationTypeName();
        final List<MethodSpec> methods = new ArrayList<>();
        methods.add(
        MethodSpec.methodBuilder("readAttribute").addAnnotation(Override.class).addModifiers(Modifier.PUBLIC)
                  .addParameter(classTypeName, BEAN_PARAMETER_NAME).returns(attributeTypeName)
                  .addStatement("return $N.$N()", BEAN_PARAMETER_NAME, attribute.getter().getSimpleName()).build());
        attribute.setter().ifPresent(setter ->
            methods.add(
            MethodSpec.methodBuilder("writeAttribute").addAnnotation(Override.class).addModifiers(Modifier.PUBLIC)
                      .addParameter(classTypeName, BEAN_PARAMETER_NAME).addParameter(attributeTypeName, "value")
                      .addStatement("$N.$N($N)", BEAN_PARAMETER_NAME, setter.getSimpleName(), "value").build()));
        return TypeSpec.anonymousClassBuilder("$S, $T.class, $T.class", attribute.name(), classTypeName, unparametrizedName(attributeTypeName))
                       .addSuperinterface(superinterface).addMethods(methods).build();
    }

    private TypeName unparametrizedName(TypeName attributeTypeName) {
        if(attributeTypeName instanceof ParameterizedTypeName parameterizedTypeName) {
            return parameterizedTypeName.rawType;
        } else {
            return attributeTypeName;
        }
    }

    private ParameterizedTypeName implementationTypeName() {
        final Class<?> implementationClass;
        if (attribute.writable()) {
            implementationClass = MutableAttributeImplementation.class;
        } else {
            implementationClass = AttributeImplementation.class;
        }
        return ParameterizedTypeName.get(ClassName.get(implementationClass), classTypeName, attributeTypeName);
    }
}
