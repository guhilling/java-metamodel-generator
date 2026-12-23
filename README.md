[![Build](https://github.com/guhilling/java-metamodel-generator/actions/workflows/maven.yml/badge.svg)](https://github.com/guhilling/java-metamodel-generator/actions/workflows/maven.yml)
[![CodeQL](https://github.com/guhilling/java-metamodel-generator/actions/workflows/codeql-analysis.yml/badge.svg)](https://github.com/guhilling/java-metamodel-generator/actions/workflows/codeql-analysis.yml)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=guhilling_java-metamodel-generator&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=guhilling_java-metamodel-generator)
[![Maven Central](https://img.shields.io/maven-central/v/de.hilling.lang.metamodel/metamodel-generator.svg)](http://search.maven.org/#search|gav|1|g:"de.hilling.lang.metamodel"%20AND%20a:"metamodel-generator")
# Static Metamodel Generator

## Introduction

Sometimes you'd like to have a _real_, typesafe metamodel of your java classes.
This library (metamodel-generator) provides an annotation-processor that will create such a metamodel.

## Setup

Requires Java 17 or later.

Include the `api` artifact as a normal dependency.
The processor is not a dependency: register it with the compiler as an annotation processor.
Since JDK 23, javac does not run annotation processors found on the class path by default.

The current version is shown in the Maven Central badge above; use it for `${metamodel.version}` (Maven) or `${metamodelVersion}` (Gradle).

Maven:
```xml
    <dependencies>
        <dependency>
            <groupId>de.hilling.lang.metamodel</groupId>
            <artifactId>api</artifactId>
            <version>${metamodel.version}</version>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <artifactId>maven-compiler-plugin</artifactId>
                <configuration>
                    <annotationProcessorPaths>
                        <path>
                            <groupId>de.hilling.lang.metamodel</groupId>
                            <artifactId>processor</artifactId>
                            <version>${metamodel.version}</version>
                        </path>
                    </annotationProcessorPaths>
                </configuration>
            </plugin>
        </plugins>
    </build>
```

Gradle:
```groovy
dependencies {
    implementation "de.hilling.lang.metamodel:api:${metamodelVersion}"
    annotationProcessor "de.hilling.lang.metamodel:processor:${metamodelVersion}"
}
```

See [integration-tests/pom.xml](integration-tests/pom.xml) for a working set-up.
You may also want to read this [Blog Post](https://jax.de/blog/core-java-jvm-languages/java-annotation-processing-das-koennte-auch-ein-computer-erledigen/)
(in German).

## Usage

Just annotate the classes that need a metamodel with the ```@GenerateModel``` annotation,
like [Car.java](integration-tests/src/main/java/de/hilling/lang/metamodel/testing/Car.java):

```java
@GenerateModel
public class Car {
    private       String model;
    private final int    year;
    private final List<String> owners = new ArrayList();

    public Car(int year) {
        this.year = year;
    }
    public String getModel() {
        return model;
    }
    public void setModel(String model) {
        this.model = model;
    }
    public int getYear() {
        return year;
    }

    public List<String> getOwners() {
        return owners;
    }
}
```

For the above example the following metamodel class will be generated:

```java
public abstract class Car__Metamodel {
    public static final MutableAttribute<Car, String> model = [...];

    public static final Attribute<Car, Integer> year = [...];

    public static final Attribute<Car, List<String>> owners = [...];

    private static final List<Attribute<Car, ?>> ATTRIBUTES = List.of(model, year, owners);

    public static List<Attribute<Car, ?>> attributes() {
        return ATTRIBUTES;
    }
}
```

And you can query as follows (from [CarTest.java](integration-tests/src/test/java/de/hilling/lang/metamodel/testing/CarTest.java)):

```java
    @Test
    void readAttributes() {
        assertEquals("Golf", Car__Metamodel.model.readAttribute(car));
        assertEquals((Integer) 1974, Car__Metamodel.year.readAttribute(car));
        List<String> owners = Car__Metamodel.owners.readAttribute(car);
        assertEquals(2, owners.size());
        assertEquals("Erna", owners.get(0));
        assertEquals("Gunnar", owners.get(1));
    }

    @Test
    void writeAttributes() {
        Car__Metamodel.model.writeAttribute(car, "Polo");
        assertEquals("Polo", car.getModel());
    }
```

You can also inspect dynamically using the ```attributes()``` method which is kind of the point of the whole processor!
The attributes are returned in the order in which the getters are declared in the class.
`getJavaType()` is the declared type: `int.class` for `int`, `List.class` for `List<String>`.

## Rules

* `@GenerateModel` is allowed on classes, abstract classes and interfaces.
  Enums, records and annotation types are errors, as are types that are private or nested in a private class.
* A getter is a method named `get` plus a name that starts with an upper-case letter, without parameters.
  `getName()` gives the attribute `name`. Methods like `getaway()` are ordinary methods.
  `get()` without parameters has no attribute name and is an error, so a `Supplier` cannot be annotated.
* A setter is `set` plus the name, with one parameter. If its parameter type is the same as the getter's return type,
  the attribute is writable.
* A setter without a getter is ignored with a warning. This includes `is` getters: `isActive()` is not a getter.
* These are errors, reported at the method: a getter that returns `void` or declares a type variable, a getter
  or setter that is private, static or throws a checked exception, and a setter whose parameter type differs from
  the getter's return type (also `int` against `Integer`).
* The type of a getter must be accessible for the metamodel, which is a class of its own in the same package. A private
  nested type is an error, also as array component or type argument (`List<Hidden>`), and so is a protected nested type
  from another package.
* A generic class (with type parameters) is an error.
* The metamodel of a nested class is named after its simple name (`Outer.Inner` gives `Inner__Metamodel`).
  Two such classes with the same name in one package are an error.
* Only methods declared in the annotated class are used. Inherited getters and setters are not part of the metamodel.

## Possible enhancements

* Access attributes via map.
* Support for generic method-inspection.
* General infos about class structure.
* Support `is` getters for `boolean` attributes.
* Support records.

Most of these things would be easy to do. Feel free to create a pull request!
