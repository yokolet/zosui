package w3c;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.ProcessingInstruction;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.*;
import java.io.IOException;
import java.io.StringReader;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class ProcessingInstructionTest {
    private static String input = """
            <root>
                <?custom-target key="value"?>
                <select id="countries"><?marker name="country-options"?></select>
                <item>Data</item>
            </root>
            """;
    private static Document document;

    private static Document parseInput(String string) {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = null;
        try {
            builder = factory.newDocumentBuilder();
            InputSource inputSource = new InputSource(new StringReader(string));
            Document doc = builder.parse(inputSource);
            return doc;
        } catch (ParserConfigurationException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (SAXException e) {
            throw new RuntimeException(e);
        }
    }

    @BeforeAll
    public static void setUp() {
        document = parseInput(input);
    }

    @Test
    public void testFindPI() {
        try {
            XPath xPath = XPathFactory.newInstance().newXPath();
            XPathExpression expression = xPath.compile("//processing-instruction('marker')");
            NodeList nodeList = (NodeList) expression.evaluate(document, XPathConstants.NODESET);
            assertEquals(1, nodeList.getLength());
            Node node = nodeList.item(0);
            assertInstanceOf(ProcessingInstruction.class, node);
            ProcessingInstruction processingInstruction = (ProcessingInstruction) node;
            assertEquals("marker", processingInstruction.getTarget());
            assertEquals("name=\"country-options\"", processingInstruction.getData());

            expression = xPath.compile("//processing-instruction('custom-target')");
            nodeList = (NodeList) expression.evaluate(document, XPathConstants.NODESET);
            assertEquals(1, nodeList.getLength());
            processingInstruction = (ProcessingInstruction) nodeList.item(0);
            assertEquals("custom-target", processingInstruction.getTarget());
            assertEquals("key=\"value\"", processingInstruction.getData());
        } catch (XPathExpressionException e) {
            throw new RuntimeException(e);
        }
    }

    private static ProcessingInstruction findProcessingInstruction(Document document, String target) {
        try {
            XPath xPath = XPathFactory.newInstance().newXPath();
            XPathExpression expression = xPath.compile("//processing-instruction()");
            NodeList nodeList = (NodeList) expression.evaluate(document, XPathConstants.NODESET);
            for (int i = 0; i < nodeList.getLength(); i++) {
                ProcessingInstruction processingInstruction = (ProcessingInstruction) nodeList.item(i);
                if (target.equals(processingInstruction.getTarget())) {
                    return processingInstruction;
                }
            }
        } catch (XPathExpressionException e) {
            throw new RuntimeException(e);
        }
        return null;
    }

    @Test
    public void testGetNodeName() {
        ProcessingInstruction pi = findProcessingInstruction(document, "marker");
        assertEquals("marker", pi.getNodeName());
    }

    @Test
    public void testGetNodeValue() {
        ProcessingInstruction pi = findProcessingInstruction(document, "marker");
        assertEquals("name=\"country-options\"", pi.getNodeValue());
    }

    @Test
    public void testSetNodeValue() {
        ProcessingInstruction pi = document.createProcessingInstruction("my-target", "value=\"my-options\"");
        pi.setNodeValue("my-option-values");
        assertEquals("my-option-values", pi.getNodeValue());

        pi.setNodeValue(null);
        assertNull(pi.getNodeValue());
    }

    @Test
    public void testGetNodeType() {
        ProcessingInstruction pi = findProcessingInstruction(document, "marker");
        assertEquals(Node.PROCESSING_INSTRUCTION_NODE, pi.getNodeType());
    }

    @Test
    public void testGetParentNode() {
        ProcessingInstruction pi = findProcessingInstruction(document, "marker");
        Element parent = (Element) pi.getParentNode();
        assertEquals("select", parent.getNodeName());

        ProcessingInstruction created = document.createProcessingInstruction("my-target", "value=\"my-options\"");
        assertNull(created.getParentNode());
    }

    @Test
    public void testGetChildNodes() {
        ProcessingInstruction pi = findProcessingInstruction(document, "marker");
        NodeList nodeList = (NodeList) pi.getChildNodes();
        assertEquals(0, nodeList.getLength());
    }

    @Test
    public void testGetFirstChild() {
        ProcessingInstruction pi = findProcessingInstruction(document, "custom-target");
        assertNull(pi.getFirstChild());
    }

    @Test
    public void testGetLastChild() {
        ProcessingInstruction pi = findProcessingInstruction(document, "custom-target");
        assertNull(pi.getLastChild());
    }

    private String str = """
            <root>
                <?custom-target key="value"?><?another-target tag="another-node"?>
                <item>Data</item>
            </root>
            """;

    @Test
    public void testGetPreviousSibling() {
        Document doc = parseInput(str);
        ProcessingInstruction pi = findProcessingInstruction(doc, "another-target");
        Node previousSibling = pi.getPreviousSibling();
        assertNotNull(previousSibling);
        assertInstanceOf(ProcessingInstruction.class, previousSibling);
        assertEquals("custom-target", previousSibling.getNodeName());
    }

    private String withTemplate = """
            <root>
             <main>
               <select id="countries"><?marker name="country-options"?></select>
               <ul id="animals"><?marker name="animal-items"?></ul>
             </main>
             <template for="animal-items"><li>Alpaca</li><li>Bear</li></template>
             <template for="country-options"><option>Antigua</option><option>Barbuda</option></template>
            </root>
            """;
    @Test
    public void testReplaceByTemplate() {
        Document doc = parseInput(withTemplate);
        NodeList templates = doc.getElementsByTagName("template");
        Map<String, Element> templateMap = new HashMap<>();
        for (int i = 0; i < templates.getLength(); i++) {
            Element template = (Element) templates.item(i);
            String data = "name=\"" + template.getAttribute("for") + "\"";
            templateMap.put(data, template);
        }
        try {
            XPath xPath = XPathFactory.newInstance().newXPath();
            XPathExpression expression = xPath.compile("//processing-instruction('marker')");
            NodeList nodeList = (NodeList) expression.evaluate(doc, XPathConstants.NODESET);
            assertEquals(2, nodeList.getLength());
            String output = "";
            for (int i = 0; i < nodeList.getLength(); i++) {
                ProcessingInstruction pi = (ProcessingInstruction) nodeList.item(i);
                String data = pi.getData();
                Element template = templateMap.get(data);
                assertEquals(2, template.getChildNodes().getLength());
                Node parent = pi.getParentNode();
                while (template.hasChildNodes()) {
                    parent.insertBefore(template.getFirstChild(), pi);
                }
                parent.removeChild(pi);
                template.getParentNode().removeChild(template);
            }
            output = Utils.toXmlString(doc);
            assertFalse(output.contains("template"));
            assertFalse(output.contains("marker"));
            assertTrue(output.contains("Antigua"));
            assertTrue(output.contains("Barbuda"));
            assertTrue(output.contains("Alpaca"));
            assertTrue(output.contains("Bear"));
        } catch (XPathExpressionException e) {
            throw new RuntimeException(e);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
