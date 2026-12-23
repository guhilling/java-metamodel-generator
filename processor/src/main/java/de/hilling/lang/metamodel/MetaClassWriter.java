package de.hilling.lang.metamodel;

import java.io.IOException;
import java.util.List;

import javax.annotation.processing.Filer;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

/**
 * Create meta model class for given Type.
 */
class MetaClassWriter {

    private static final String SUFFIX           = "__Metamodel";
    private static final String ATTRIBUTES_FIELD = "ATTRIBUTES";

    private final TypeElement beanType;
    private final List<AttributeModel> attributes;

    /**
     * Initialize class with {@link TypeElement} and its attributes.
     * @param beanType the bean class.
     * @param attributes attributes in declaration order.
     */
    MetaClassWriter(TypeElement beanType, List<AttributeModel> attributes) {
        this.beanType = beanType;
        this.attributes = attributes;
    }

    static String metaClassName(TypeElement beanType) {
        return beanType.getSimpleName() + SUFFIX;
    }

    /**
     * Create the Metamodel class.
     * @throws IOException if source file cannot be written.
     */
    void writeTo(Filer filer) throws IOException {
        TypeSpec.Builder classBuilder = TypeSpec.classBuilder(metaClassName(beanType))
                                                .addOriginatingElement(beanType)
                                                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT);
        attributes.forEach(attribute -> classBuilder.addField(createFieldSpec(attribute)));
        // after the attributes, which it refers to
        classBuilder.addField(createAttributeListField());

        classBuilder.addMethod(MethodSpec.methodBuilder("attributes")
                                         .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                                         .returns(ParameterizedTypeName.get(List.class, Attribute.class))
                                         .addStatement("return $L", ATTRIBUTES_FIELD)
                                         .build());

        JavaFile javaFile = JavaFile.builder(ClassName.get(beanType).packageName(), classBuilder.build()).indent("    ")
                                    .build();
        javaFile.writeTo(filer);
    }

    private FieldSpec createAttributeListField() {
        CodeBlock names = attributes.stream().map(attribute -> CodeBlock.of("$N", attribute.name()))
                                    .collect(CodeBlock.joining(", "));
        return FieldSpec.builder(ParameterizedTypeName.get(List.class, Attribute.class), ATTRIBUTES_FIELD)
                        .addModifiers(Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                        .initializer("$T.of($L)", List.class, names).build();
    }

    private FieldSpec createFieldSpec(AttributeModel attribute) {
        final ParameterizedTypeName fieldType = declarationTypeName(attribute);
        return FieldSpec.builder(fieldType, attribute.name())
                        .addModifiers(Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
                        .initializer("$L", new InitializerBuilder(beanType, attribute).build()).build();
    }

    private ParameterizedTypeName declarationTypeName(AttributeModel attribute) {
        final TypeName attributeTypeName = TypeName.get(attribute.type()).box();
        final TypeName classTypeName = TypeName.get(beanType.asType());
        final Class<?> declaredClass;
        if (attribute.writable()) {
            declaredClass = MutableAttribute.class;
        } else {
            declaredClass = Attribute.class;
        }
        return ParameterizedTypeName.get(ClassName.get(declaredClass), classTypeName, attributeTypeName);
    }

}
