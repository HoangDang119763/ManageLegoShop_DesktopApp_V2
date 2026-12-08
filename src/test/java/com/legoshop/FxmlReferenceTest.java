package com.legoshop;

import org.junit.jupiter.api.Test;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FxmlReferenceTest {
    private static final String FX_NAMESPACE = "http://javafx.com/fxml/1";

    @Test
    void fxmlControllersAndRelativeIncludesResolve() throws Exception {
        Path root = Path.of("src/main/resources/GUI");
        Set<String> unresolvedControllers = new HashSet<>();
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);

        try (var files = Files.list(root)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".fxml")).toList()) {
                var document = factory.newDocumentBuilder().parse(file.toFile());
                var nodes = document.getElementsByTagName("*");
                for (int index = 0; index < nodes.getLength(); index++) {
                    var element = (org.w3c.dom.Element) nodes.item(index);
                    String controller = element.getAttributeNS(FX_NAMESPACE, "controller");
                    if (!controller.isBlank()) {
                        try {
                            Class.forName(controller, false, getClass().getClassLoader());
                        } catch (ClassNotFoundException e) {
                            unresolvedControllers.add(file.getFileName() + ": " + controller);
                        }
                    }
                    if (FX_NAMESPACE.equals(element.getNamespaceURI())
                            && "include".equals(element.getLocalName())) {
                        Path included = file.getParent().resolve(element.getAttribute("source")).normalize();
                        assertTrue(Files.isRegularFile(included), () -> file + " includes missing " + included);
                    }
                }
            }
        }

        // These three unused legacy views already referenced nonexistent classes
        // before the package move. They need a feature decision, not a guessed controller.
        assertEquals(Set.of(
                "AccountUI.fxml: GUI.AccountController",
                "AccountModal.fxml: GUI.AccountModalController",
                "Selling.fxml: GUI.SellingController"), unresolvedControllers);
    }
}
