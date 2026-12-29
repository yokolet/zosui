package zosui.nodes;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import zosui.parser.Parser;

import javax.xml.parsers.DocumentBuilderFactory;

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
}
