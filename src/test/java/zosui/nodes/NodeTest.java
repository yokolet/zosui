package zosui.nodes;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import zosui.parser.Parser;

import javax.xml.xpath.*;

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

    private static Document parseString(String html) {
        Parser parser = Parser.htmlParser();
        parser.setTrackPosition(true);
        parser.setTrackErrors(100);
        return parser.parseInput(html, "");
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
        org.w3c.dom.Node base = findNodes(sharedDoc.getDocumentElement(), "//base").item(0);
        String href = base.getAttributes().getNamedItem("href").getTextContent();
        assertEquals("https://example.com", href);

        Node svg = sharedDoc.getElementsByTagName("svg").item(0);
        NamedNodeMap attributes = svg.getAttributes();
        assertEquals("200", attributes.getNamedItem("width").getTextContent());
        assertEquals("50", attributes.getNamedItem("height").getTextContent());
    }

    /*
    jsoup parser creates cdata node instead of coalescing it to text node.
    XPath function text() doesn't pick up cdata node
     */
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
}
