package zosui.nodes;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.w3c.dom.DOMException;
import org.w3c.dom.NodeList;

import zosui.parser.Parser;

import javax.xml.xpath.*;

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

    @BeforeAll
    public static void setUp() {
        document = Parser.parse(input, "");
    }

    @Test
    public void testFindPI() {
        try {
            XPath xPath = XPathFactory.newInstance().newXPath();
            XPathExpression expression = xPath.compile("//processing-instruction('marker')");
            NodeList nodeList = (NodeList) expression.evaluate(document, XPathConstants.NODESET);
            assertEquals(1, nodeList.getLength());
            Node node = (Node) nodeList.item(0);
            assertInstanceOf(org.w3c.dom.ProcessingInstruction.class, node);
            org.w3c.dom.ProcessingInstruction processingInstruction = (org.w3c.dom.ProcessingInstruction) node;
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
        ProcessingInstruction pi = (ProcessingInstruction) document.createProcessingInstruction("my-target", "value=\"my-options\"");
        pi.setNodeValue("my-option-values");
        assertEquals("my-option-values", pi.getNodeValue());

        assertThrows(DOMException.class, () -> pi.setNodeValue(null));
    }

    @Test
    public void testGetNodeType() {
        org.w3c.dom.ProcessingInstruction pi = findProcessingInstruction(document, "marker");
        assertEquals(org.w3c.dom.Node.PROCESSING_INSTRUCTION_NODE, pi.getNodeType());
    }

    @Test
    public void testGetParentNode() {
        org.w3c.dom.ProcessingInstruction pi = findProcessingInstruction(document, "marker");
        org.w3c.dom.Element parent = (Element) pi.getParentNode();
        assertEquals("select", parent.getNodeName());

        org.w3c.dom.ProcessingInstruction created = document.createProcessingInstruction("my-target", "value=\"my-options\"");
        assertNull(created.getParentNode());
    }

    @Test
    public void testGetChildNodes() {
        org.w3c.dom.ProcessingInstruction pi = findProcessingInstruction(document, "marker");
        NodeList nodeList = pi.getChildNodes();
        assertEquals(0, nodeList.getLength());
    }

    @Test
    public void testGetFirstChild() {
        ProcessingInstruction pi = findProcessingInstruction(document, "custom-target");
        assertNull(pi.getFirstChild());
    }

    @Test
    public void testGetLastChild() {
        org.w3c.dom.ProcessingInstruction pi = findProcessingInstruction(document, "custom-target");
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
        Document doc = Parser.parse(str, "");
        org.w3c.dom.ProcessingInstruction pi = findProcessingInstruction(doc, "another-target");
        org.w3c.dom.Node previousSibling = pi.getPreviousSibling();
        assertNotNull(previousSibling);
        assertInstanceOf(org.w3c.dom.ProcessingInstruction.class, previousSibling);
        assertEquals("custom-target", previousSibling.getNodeName());
    }
}
