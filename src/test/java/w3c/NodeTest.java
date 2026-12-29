package w3c;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.w3c.dom.*;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.*;
import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class NodeTest {
    private static String html = """
<!DOCTYPE html>
<html>
<head>
<base href="https://example.com" /><!-- Resolves to https://example.com --><link rel="stylesheet" href="styles.css" />
</head>
<body>
<!-- Resolves to https://example.com --><a href="about.html">About Us</a>
<div class="bg-sky-950"><?start name="placeholder"?>Loading...<?end?>Done</div>
<template for="placeholder"><p>Loaded content replaces the marker range.</p></template>
<svg width="200" height="50"><style><![CDATA[text { font-family: sans-serif; fill: blue; }]]></style><text x="10" y="30">Hello SVG</text></svg>
</body>
</html>
    """;

    /*
    By default, Java's DOM parser (DocumentBuilderFactory) sets isCoalescing() to false. This means it creates distinct
    CDATASection nodes in the DOM tree rather than merging them into standard Text nodes. While the XPath 1.0 data model
    specifies that CDATA sections should not be treated as separate nodes—and should instead be merged with adjacent
    text—OpenJDK's XPath engine evaluates //text() strictly against standard DOM Text nodes unless told otherwise during parsing.
     */
    /*
    jsoup parser's behavior is "factory.setCoalescing(false);" (default)
     */
    private static Document parseString(String html) {
        try  {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            //factory.setCoalescing(true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            InputSource inputSource = new InputSource(new StringReader(html));
            return builder.parse(inputSource);
        } catch (ParserConfigurationException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (SAXException e) {
            throw new RuntimeException(e);
        }
    }

    private static NodeList findNodes(Element element, String xpath) {
        try {
            XPath xPath = XPathFactory.newInstance().newXPath();
            XPathExpression expression = xPath.compile(xpath);
            return (org.w3c.dom.NodeList) expression.evaluate(element, XPathConstants.NODESET);
        } catch (XPathExpressionException e) {
            throw new RuntimeException(e);
        }
    }

    private static Document sharedDoc;

    @BeforeAll
    public static void setUp() {
        //sharedDoc = parseString(html.replace("\n", ""));
        sharedDoc = parseString(html);
    }

    @Test
    public void testGetTextContentOfDocument() {
        assertNull(sharedDoc.getTextContent());
    }

    @Test
    public void testGetTextContentOfDocumentType() {
        assertNull(sharedDoc.getDoctype().getTextContent());
    }

    @Test
    public void testGetTextContentOfRootElement() {
        String text = sharedDoc.getDocumentElement().getTextContent();
        assertNotNull(text);
        text = text.replace("\n", "");
        String expected = "About Us" +
                "Loading...Done" +
                "Loaded content replaces the marker range." +
                "text { font-family: sans-serif; fill: blue; }Hello SVG";
        assertEquals(expected, text);
    }

    @Test
    public void testGetTextContentOfElements() {
        Map<String, String> textMap = Map.of(
                "head", "",
                "base", "",
                "link", "",
                "a", "About Us",
                "div", "Loading...Done",
                "template", "Loaded content replaces the marker range.",
                "p", "Loaded content replaces the marker range.",
                "text", "Hello SVG"
        );
        NodeList nodes = findNodes(sharedDoc.getDocumentElement(), "//*");
        assertEquals(12, nodes.getLength());
        for (int i = 0; i < nodes.getLength(); i++) {
            String nodeName = nodes.item(i).getNodeName();
            if (textMap.containsKey(nodeName)) {
                String content = nodes.item(i).getTextContent();
                assertEquals(textMap.get(nodeName), content.replace("\n", ""));
            }
        }
    }

    @Test
    public void testGetTextContentOfAttributes() {
        Node base = findNodes(sharedDoc.getDocumentElement(), "//base").item(0);
        String href = base.getAttributes().getNamedItem("href").getTextContent();
        assertEquals("https://example.com", href);

        Node svg = findNodes(sharedDoc.getDocumentElement(), "//svg").item(0);
        NamedNodeMap attributes = svg.getAttributes();
        assertEquals("200", attributes.getNamedItem("width").getTextContent());
        assertEquals("50", attributes.getNamedItem("height").getTextContent());
    }

    @Test
    public void testGetTextContentOfText() {
        List<String> texts = List.of(
                "About Us",
                "Loading...",
                "Done",
                "Loaded content replaces the marker range.",
                //"text { font-family: sans-serif; fill: blue; }",
                "Hello SVG"
        );
        NodeList nodes = findNodes(sharedDoc.getDocumentElement(), "//text()");
        for (int i = 0, j = 0; i < nodes.getLength(); i++) {
            String content = nodes.item(i).getTextContent();
            if (!content.equals("\n")) {
                assertEquals(texts.get(j), content);
                j++;
            }
        }
    }

    @Test
    public void testGetTextContentOfComment() {
        NodeList nodes = findNodes(sharedDoc.getDocumentElement(), "//comment()");
        assertEquals(2, nodes.getLength());
        assertEquals(" Resolves to https://example.com ", nodes.item(0).getTextContent());
    }

    @Test
    public void testGetTextContentOfProcessingInstruction() {
        NodeList nodes = findNodes(sharedDoc.getDocumentElement(), "//processing-instruction()");
        assertEquals(2, nodes.getLength());
        assertEquals("name=\"placeholder\"", nodes.item(0).getTextContent());
        assertEquals("", nodes.item(1).getTextContent());
    }

    @Test
    public void getBodyTextContent() {
        String str = "<html><head></head><body id=\"myBody\"><div class=\"baz\"><a href=\"foo\" class=\"bar\">first</a></div></body></html>";
        Document document = parseString(str);
        Element body = (Element) document.getElementsByTagName("body").item(0);
        Text text = document.createTextNode("second");
        Node added = body.appendChild(text);
        String content = body.getTextContent();
        assertEquals("firstsecond", content);
    }

    @Test
    public void testSetTextContentToElement() {
        Document document = parseString(html);
        Element div = (Element) findNodes(document.getDocumentElement(), "//div").item(0);
        div.setTextContent("To be replaced...");
        assertEquals("To be replaced...", div.getTextContent());
        assertTrue(document.getDocumentElement().getTextContent().contains("To be replaced..."));
        assertFalse(document.getDocumentElement().getTextContent().contains("Done"));
    }

    @Test
    public void testSetTextContentToAttribute() {
        Document document = parseString(html);
        Element div = (Element) findNodes(document.getDocumentElement(), "//div").item(0);
        NamedNodeMap attributes = div.getAttributes();
        Attr attr = (Attr) attributes.getNamedItem("class");
        attr.setTextContent("bg-mist-700");
        assertEquals("bg-mist-700", attr.getTextContent());
    }

    @Test
    public void testSetTextContentToText() {
        Document document = parseString(html);
        Element style = (Element) findNodes(document.getDocumentElement(), "//style").item(0);
        assertEquals(1, style.getChildNodes().getLength());
        Node node = style.getChildNodes().item(0);
        assertEquals("text { font-family: sans-serif; fill: blue; }", node.getTextContent());
        node.setTextContent("text { font-family: 'Helvetica Neue', sans-serif; }");
        assertEquals("text { font-family: 'Helvetica Neue', sans-serif; }", node.getTextContent());
        assertTrue(document.getDocumentElement().getTextContent().contains("Helvetica"));
        assertFalse(document.getDocumentElement().getTextContent().contains("blue"));
    }

    @Test
    public void testSetTextContentOfComment() {
        Document document = parseString(html);
        Comment comment = (Comment) findNodes(document.getDocumentElement(), "//comment()").item(0);
        comment.setTextContent(" Base URL should be http://example.com ");
        assertEquals(" Base URL should be http://example.com ", comment.getTextContent());
        assertFalse(comment.getTextContent().contains("Resolves"));
    }

    @Test
    public void testSetTextContentOfProcessingInstruction() {
        Document document = parseString(html);
        ProcessingInstruction end =
                (ProcessingInstruction) findNodes(document.getDocumentElement(),
                        "//processing-instruction('end')").item(0);
        end.setTextContent("This is the end of processing instruction");
        assertEquals("This is the end of processing instruction", end.getTextContent());
    }

    @Test
    public void testSetTextContentThrowsException() {
        Document document = parseString(html);
        document.setTextContent("This is the document content");
        assertNull(document.getTextContent());
        DocumentType documentType = document.getDoctype();
        documentType.setTextContent("This is the document type content");
        assertNull(documentType.getTextContent());
    }
}
