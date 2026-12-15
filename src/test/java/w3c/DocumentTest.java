package w3c;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;
import org.w3c.dom.*;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.*;
import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.URISyntaxException;

import static org.junit.jupiter.api.Assertions.*;

public class DocumentTest {
    private static String html = "<html><head></head><body id=\"myBody\"><div class=\"baz\"><a href=\"foo\" class=\"bar\">first</a></div></body></html>";

    private static org.w3c.dom.Document document;
    private static DocumentBuilder builder;

    @BeforeAll
    public static void setUp() {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        builder = null;
        try {
            builder = factory.newDocumentBuilder();
            InputSource inputSource = new InputSource(new StringReader(html));
            document = builder.parse(inputSource);
            System.out.println("document parsed successfully");
        } catch (ParserConfigurationException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (SAXException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testGetNodeName() {
        assertEquals("#document", document.getNodeName());
    }

    @Test
    public void testGetNodeValue() {
        assertNull(document.getNodeValue());
    }

    @Test
    public void testGetNodeType() {
        assertEquals(Node.DOCUMENT_NODE, document.getNodeType());
    }

    @Test
    public void testGetParentNode() {
        assertNull(document.getParentNode());
    }

    @Test
    public void testGetChildNodes() {
        NodeList children = document.getChildNodes();
        assertEquals(1, children.getLength());
    }

    @Test
    public void testGetFirstChild() {
        Node node = document.getFirstChild();
        assertEquals("html", node.getNodeName());
    }

    @Test
    public void testGetLastChild() {
        Node node = document.getLastChild();
        assertEquals("html", node.getNodeName());
    }

    @Test
    public void testGetPreviousSibling() {
        Node node = document.getPreviousSibling();
        assertNull(node);
    }

    @Test
    public void testGetNextSibling() {
        Node node = document.getNextSibling();
        assertNull(node);
    }

    @Test
    public void testGetAttributeNode() {
        NamedNodeMap attributes = document.getAttributes();
        assertNull(attributes);
    }

    @Test
    public void testGetOwnerDocument() {
        assertNull(document.getOwnerDocument());
    }

    @Test
    public void testHasChildNodes() {
        assertTrue(document.hasChildNodes());
    }

    @Test
    public void testCloneNode() {
        Node cloned = document.cloneNode(true);
        assertInstanceOf(org.w3c.dom.Document.class, cloned);
        org.w3c.dom.Document clonedDoc = (org.w3c.dom.Document) cloned;
        assertFalse(document.isSameNode(clonedDoc));
        assertEquals(1, clonedDoc.getChildNodes().getLength());
    }

    @Test
    public void testIsSupported() {
        assertFalse(document.isSupported("feature", "version"));
    }

    @Test
    public void testGetNamespaceURI() {
        assertNull(document.getNamespaceURI());
    }

    @Test
    public void testGetPrefix() {
        assertNull(document.getPrefix());
    }

    @Test
    public void testGetLocalName() {
        assertNull(document.getLocalName());
    }

    @Test
    public void testHasAttributes() {
        assertFalse(document.hasAttributes());
    }

    @Test
    public void testGetBaseURI() {
        assertNull(document.getBaseURI());
    }

    @Test
    public void testCompareDocumentPosition() {
        try {
            org.w3c.dom.Node node = document.getFirstChild();
            short position = document.compareDocumentPosition(node);
            assertEquals(Node.DOCUMENT_POSITION_CONTAINED_BY | Node.DOCUMENT_POSITION_FOLLOWING, position);
        } catch (DOMException ex) {
            fail(ex.getMessage());
        }
    }

    @Test
    public void testGetTextContent() {
        String str = document.getTextContent();
        assertNull(document.getTextContent());
    }

    @Test
    public void testIsSameNode() {
        assertTrue(document.isSameNode(document));
        assertFalse(document.isSameNode(document.getFirstChild()));
    }

    @Test
    public void testLookupPrefix() {
        String namespaceURI = document.getNamespaceURI();
        assertNull(document.lookupPrefix(namespaceURI));
    }

    @Test
    public void testIsDefaultNamespace() {
        String namespace = "http://www.w3.org/1999/xhtml";
        assertFalse(document.isDefaultNamespace(namespace));
    }

    @Test
    public void testLookupNamespaceURI() {
        String namespaceURI = document.lookupNamespaceURI(null);
        assertNull(document.lookupNamespaceURI(namespaceURI));
        namespaceURI = document.lookupNamespaceURI("");
        assertNull(document.lookupNamespaceURI(namespaceURI));
    }

    @Test
    public void testIsEqualNode() {
        org.w3c.dom.Document cloned = (org.w3c.dom.Document) document.cloneNode(true);
        assertFalse(document.isSameNode(cloned));
        assertTrue(document.isEqualNode(cloned));
    }

    @Test
    public void testUserData() {
        document.setUserData("key", "value", null);
        assertEquals("value", document.getUserData("key"));
        document.setUserData("key", null, null);
        assertNull(document.getUserData("key"));
    }

    @Test
    public void testGetDoctype() {
        assertNull(document.getDoctype());
    }

    @Test
    public void testGetImplementation() {
        DOMImplementation domImpl = document.getImplementation();
        assertNotNull(domImpl);
        assertInstanceOf(DOMImplementation.class, domImpl);
    }

    @Test
    public void testGetDocumentElement() {
        assertNotNull(document.getDocumentElement());
        org.w3c.dom.Element element = document.getDocumentElement();
        assertEquals("html", element.getNodeName());
    }

    @Test
    public void testGetElementsByTagName() {
        NodeList list = document.getElementsByTagName("html");
        assertEquals(1, list.getLength());
        assertEquals("html", list.item(0).getNodeName());
        list = document.getElementsByTagName("head");
        assertEquals(1, list.getLength());
        assertEquals("head", list.item(0).getNodeName());
        list = document.getElementsByTagName("body");
        assertEquals(1, list.getLength());
        assertEquals("body", list.item(0).getNodeName());
        list = document.getElementsByTagName("div");
        assertEquals(1, list.getLength());
        assertEquals("div", list.item(0).getNodeName());
        list = document.getElementsByTagName("a");
        assertEquals(1, list.getLength());
        assertEquals("a", list.item(0).getNodeName());
    }

    @Test
    public void testGetElementsByTagNameWithStart() {
        NodeList list = document.getElementsByTagName("*");
        assertEquals(5, list.getLength());
    }

    @Test
    public void testGetElementsByTagNameNS() {
        NodeList list = document.getElementsByTagNameNS("*", "*");
        assertEquals(5, list.getLength());
    }

    @Test
    public void testGetElementById() {
        NodeList list = document.getElementsByTagName("body");
        Element body = (Element) list.item(0);
        body.setIdAttribute("id", true);
        Element element = document.getElementById("myBody");
        assertEquals("myBody", element.getAttribute("id"));
    }

    @Test
    public void testGetInputEncoding() {
        String encoding = document.getInputEncoding();
        assertNull(encoding);
    }

    @Test
    public void testGetDocumentURI() {
        assertNull(document.getDocumentURI());
    }

    @Test
    public void testGetDomConfig() {
        DOMConfiguration domConfig = document.getDomConfig();
        assertNotNull(domConfig);
    }

    @Test
    public void testCreateElement() {
        org.w3c.dom.Element element = document.createElement("div");
        assertEquals("div", element.getNodeName());
        assertEquals(document, element.getOwnerDocument());
        assertNull(element.getParentNode());
    }

    @Test
    public void testAdoptNode() {
        try {
            InputSource inputSource = new InputSource(new StringReader(html));
            Document base = builder.parse(inputSource);
            NodeList list = base.getElementsByTagName("div");
            assertEquals(1, list.getLength());
            Node divNode = list.item(0);
            Document another = builder.newDocument();
            assertNotEquals(another, divNode.getOwnerDocument());

            another.adoptNode(divNode);
            assertEquals(another, divNode.getOwnerDocument());
            assertNull(divNode.getParentNode());
            NamedNodeMap attributes = divNode.getAttributes();
            assertEquals(1, attributes.getLength());
            Attr attribute = (Attr)attributes.item(0);
            assertEquals(another, attribute.getOwnerDocument());
            assertTrue(attribute.getSpecified());
            assertEquals(divNode, attribute.getOwnerElement());
            NodeList childNodes = divNode.getChildNodes();
            for (int i = 0; i < childNodes.getLength(); i++) {
                Node child = childNodes.item(i);
                assertEquals(another, child.getOwnerDocument());
            }
            list = base.getElementsByTagName("div");
            assertEquals(0, list.getLength());
        } catch (SAXException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testAdoptAttr() {
        try {
            InputSource inputSource = new InputSource(new StringReader(html));
            Document base = builder.parse(inputSource);
            NodeList list = base.getElementsByTagName("div");
            assertEquals(1, list.getLength());
            Node divNode = list.item(0);
            NamedNodeMap attributes = divNode.getAttributes();
            assertEquals(1, attributes.getLength());
            Attr attribute = (Attr) attributes.item(0);
            Document another = builder.newDocument();
            assertNotEquals(another, attribute.getOwnerDocument());
            assertNotNull(attribute.getOwnerElement());

            another.adoptNode(attribute);
            assertEquals(another, attribute.getOwnerDocument());
            assertNull(attribute.getOwnerElement());
            assertEquals(0, divNode.getAttributes().getLength());
        }  catch (SAXException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testAdoptCharacterData() {
        try {
            InputSource inputSource = new InputSource(new StringReader(html));
            Document base = builder.parse(inputSource);
            NodeList list = base.getElementsByTagName("a");
            assertEquals(1, list.getLength());
            Node aNode = list.item(0);
            Node textNode = aNode.getFirstChild();
            assertEquals(base, textNode.getOwnerDocument());
            assertEquals(aNode, textNode.getParentNode());
            Document another = builder.newDocument();
            assertNotEquals(another, textNode.getOwnerDocument());

            another.adoptNode(textNode);
            assertEquals(another, textNode.getOwnerDocument());
            assertNull(textNode.getParentNode());
            assertEquals(0, aNode.getChildNodes().getLength());
        } catch  (SAXException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testRenameNode() {
        try {
            InputSource inputSource = new InputSource(new StringReader(html));
            Document base = builder.parse(inputSource);
            Node body = base.getElementsByTagName("body").item(0);
            assertEquals("div", body.getFirstChild().getNodeName());
            NodeList list = base.getElementsByTagName("div");
            assertEquals(1, list.getLength());
            Node node = list.item(0);
            Node renamed = base.renameNode(node, null, "p");
            assertEquals("p", body.getFirstChild().getNodeName());
            assertEquals(node, renamed);
            assertEquals("a", renamed.getFirstChild().getNodeName());
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (SAXException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testRenameNodeWithNamespace() {
        try {
            InputSource inputSource = new InputSource(new StringReader(html));
            Document base = builder.parse(inputSource);
            Node body = base.getElementsByTagName("body").item(0);
            assertEquals("div", body.getFirstChild().getNodeName());
            NodeList list = base.getElementsByTagName("div");
            assertEquals(1, list.getLength());
            Node node = list.item(0);
            Node renamed = base.renameNode(node, "http://www.w3.org/1998/Math/MathML", "math");
            assertEquals("math", body.getFirstChild().getNodeName());
            assertNotEquals(node, renamed);
            assertEquals("a", renamed.getFirstChild().getNodeName());
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (SAXException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testRenameAttribute() {
        String str = "<html><head></head><body id=\"myBody\"><div class=\"baz\"><img src=\"example.jpg\" alt=\"An example image\" width=\"300\" /><a href=\"foo\" class=\"bar\">first</a></div></body></html>";
        try {
            InputSource inputSource = new InputSource(new StringReader(str));
            Document base = builder.parse(inputSource);
            Node div = base.getElementsByTagName("div").item(0);
            assertEquals(2, div.getChildNodes().getLength());
            Node img = div.getFirstChild();
            NamedNodeMap attributes = img.getAttributes();
            assertEquals(3, attributes.getLength());
            Attr attribute = (Attr) attributes.getNamedItem("width");
            Node renamed = base.renameNode(attribute, null, "height");
            assertInstanceOf(Attr.class, img.getAttributes().getNamedItem("height"));
            assertEquals(img, ((Attr)renamed).getOwnerElement());
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (SAXException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testSetBaseURI() {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        String html = "<html><head></head><body><a href='./one/two.html'>One</a></body></html>";
        String baseURI = "http://example.com";

        try {
            DocumentBuilder builder = factory.newDocumentBuilder();
            InputSource inputSource = new InputSource(new StringReader(html));
            inputSource.setSystemId(baseURI);
            document = builder.parse(inputSource);
            assertEquals(baseURI, document.getBaseURI());
            assertFalse(document.hasAttributes());
        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testGetAttributeValueWithBaseURI() {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        String html = "<html><head></head><body><a href='./one/two.html'>One</a></body></html>";
        String baseURI = "http://example.com";

        try {
            DocumentBuilder builder = factory.newDocumentBuilder();
            InputSource inputSource = new InputSource(new StringReader(html));
            inputSource.setSystemId(baseURI);
            document = builder.parse(inputSource);

            XPath xPath = XPathFactory.newInstance().newXPath();
            XPathExpression expression = xPath.compile("//a[@href]");
            Node node = (Node) expression.evaluate(document, XPathConstants.NODE);
            Attr attribute = (Attr) node.getAttributes().getNamedItem("href");
            String href = attribute.getNodeValue();
            assertEquals("./one/two.html", href);
            URI base = new URI(document.getBaseURI());
            URI resolvedUri = base.resolve(href);
            assertEquals("http://example.com/one/two.html", resolvedUri.toString());
        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw new RuntimeException(e);
        } catch (XPathExpressionException e) {
            throw new RuntimeException(e);
        } catch (URISyntaxException e) {
            throw new RuntimeException(e);
        }
    }
}
