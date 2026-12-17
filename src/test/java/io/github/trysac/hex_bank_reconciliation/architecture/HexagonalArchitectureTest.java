package io.github.trysac.hex_bank_reconciliation.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.library.Architectures;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Enforces the hexagonal layer rules: dependencies point inward, the domain is framework-free,
 * ports are interfaces, and no adapter is called from the domain or the application core.
 */
class HexagonalArchitectureTest {

  private static JavaClasses classes;

  /** An import option that skips the compiled test classes. */
  private static final ImportOption MAIN_CLASSES_ONLY =
      location -> !location.toString().contains("test-classes");

  @BeforeAll
  static void importClasses() {
    classes =
        new ClassFileImporter()
            .withImportOption(MAIN_CLASSES_ONLY)
            .importPackages("io.github.trysac.hex_bank_reconciliation");
  }

  @Test
  void layersPointInward() {
    Architectures.layeredArchitecture()
        .consideringAllDependencies()
        .layer("Domain")
        .definedBy("..domain..")
        .layer("Application")
        .definedBy("..application..")
        .layer("Adapters")
        .definedBy("..adapters..")
        .layer("Bootstrap")
        .definedBy("..bootstrap..")
        .whereLayer("Bootstrap")
        .mayNotBeAccessedByAnyLayer()
        .whereLayer("Adapters")
        .mayOnlyBeAccessedByLayers("Adapters", "Bootstrap")
        .whereLayer("Application")
        .mayOnlyBeAccessedByLayers("Application", "Adapters", "Bootstrap")
        .whereLayer("Domain")
        .mayOnlyBeAccessedByLayers("Domain", "Application", "Adapters", "Bootstrap")
        .because("dependencies must point inward: domain, application, adapters, bootstrap")
        .check(classes);
  }

  @Test
  void domainIsFrameworkFree() {
    noClasses()
        .that()
        .resideInAPackage("..domain..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(
            "..application..",
            "..adapters..",
            "..bootstrap..",
            "org..",
            "com..",
            "net..",
            "jakarta..")
        .because("the domain layer is pure JDK Java with no framework imports")
        .check(classes);
  }

  @Test
  void applicationDependsOnlyOnDomain() {
    noClasses()
        .that()
        .resideInAPackage("..application..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage("..adapters..", "..bootstrap..", "org..", "com..", "net..", "jakarta..")
        .because("the application core may only import the domain and the JDK")
        .check(classes);
  }

  @Test
  void portsAreInterfaces() {
    classes()
        .that()
        .resideInAnyPackage("..port..")
        .should()
        .beInterfaces()
        .because("ports are boundaries defined by interfaces")
        .check(classes);
  }

  @Test
  void adaptersAreNeverCalledByDomainOrApplication() {
    noClasses()
        .that()
        .resideInAnyPackage("..domain..", "..application..")
        .should()
        .dependOnClassesThat()
        .resideInAPackage("..adapters..")
        .because("adapters are invoked only by the composition root")
        .check(classes);
  }
}
