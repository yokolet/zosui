package zosui.nodes;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.w3c.dom.NodeList;
import zosui.helper.TextUtil;
import zosui.parser.ParseSettings;
import zosui.parser.Parser;
import zosui.parser.Tag;
import zosui.select.Evaluator;

import javax.xml.xpath.*;
import java.io.*;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class JsoupDocumentTest {
    private static final String charsetUtf8 = "UTF-8";
    private static final String charsetIso8859 = "ISO-8859-1";

    public static File getFile(String resourceName) throws URISyntaxException {
        URL resource = JsoupDocumentTest.class.getResource(resourceName);
        return resource != null ? new File(resource.toURI()) : null;
    }

    private Document createHtmlDocument(String charset) {
        final Document doc = Document.createShell("");
        doc.head().appendElement("meta").attr("charset", charset);
        doc.head().appendElement("meta").attr("name", "charset").attr("content", charset);

        return doc;
    }

    @Test
    public void setTextPreservesDocumentStructure() {
        zosui.nodes.Document document = Parser.htmlParser().parseInput("<p>Hello</p>", "");
        document.text("Replaced");
        assertEquals("Replaced", document.text());
        assertEquals("Replaced", document.body().text());
    }

    @Test
    public void testTitles() {
        zosui.nodes.Document noTitle = Parser.htmlParser().parseInput("<p>Hello</p>", "");
        zosui.nodes.Document withTitle = Parser.htmlParser().parseInput("<title>First</title><title>Ignore</title><p>Hello</p>", "");
        assertEquals("", noTitle.title());
        noTitle.title("Hello");
        assertEquals("Hello", noTitle.title());;

        assertEquals("First", withTitle.title());
        withTitle.title("Hello");
        assertEquals("Hello", withTitle.title());

        zosui.nodes.Document normaliseTitle = Parser.htmlParser().parseInput("<title>   Hello\nthere   \n   now   \n", "");
        assertEquals("Hello there now", normaliseTitle.title());
    }

    @Test
    public void testOutputEncoding() {
        zosui.nodes.Document doc = Parser.htmlParser().parseInput("<p title=π>π & < > </p>", "");
        // default is utf-8
        assertEquals("<p title=\"π\">π &amp; &lt; &gt;</p>", doc.body().html());
        assertEquals("UTF-8", doc.outputSettings().charset().name());

        doc.outputSettings().charset("ascii");
        assertEquals(zosui.nodes.Entities.EscapeMode.base, doc.outputSettings().escapeMode());
        assertEquals("<p title=\"&#x3c0;\">&#x3c0; &amp; &lt; &gt;</p>", doc.body().html());

        doc.outputSettings().escapeMode(zosui.nodes.Entities.EscapeMode.extended);
        assertEquals("<p title=\"&pi;\">&pi; &amp; &lt; &gt;</p>", doc.body().html());
    }

    @Test
    public void testXhtmlReferences() {
        zosui.nodes.Document doc = Parser.htmlParser().parseInput("&lt; &gt; &amp; &quot; &apos; &times;", "");
        doc.outputSettings().escapeMode(zosui.nodes.Entities.EscapeMode.xhtml);
        assertEquals("&lt; &gt; &amp; \" ' ×", doc.body().html());
    }

    @Test
    public void testNormalisesStructure() {
        zosui.nodes.Document doc = Parser.htmlParser()
                .parseInput("<html><head><script>one</script><noscript><p>two</p></noscript></head><body><p>three</p></body><p>four</p></html>", "");
        assertEquals("<html><head><script>one</script><noscript><p>two</p></noscript></head><body><p>three</p><p>four</p></body></html>",
                TextUtil.stripNewlines(doc.html()));
        // ^ noscript content gets round-tripped correctly
    }

    @Test
    public void accessorsWillNormalizeStructure() {
        zosui.nodes.Document doc = new zosui.nodes.Document("");
        assertEquals("", doc.html());

        zosui.nodes.Element body = doc.body();
        assertEquals("body", body.tagName());
        zosui.nodes.Element head = doc.head();
        assertEquals("head", head.tagName());
        assertEquals("<html><head></head><body></body></html>", TextUtil.stripNewlines(doc.html()));
    }

    @Test
    public void accessorsAreCaseInsensitive() {
        Parser parser = Parser.htmlParser().settings(ParseSettings.preserveCase);
        zosui.nodes.Document doc =
                parser.parseInput("<!DOCTYPE html><HTML><HEAD><TITLE>SHOUTY</TITLE></HEAD><BODY>HELLO</BODY></HTML>", "");

        zosui.nodes.Element body = doc.body();
        assertEquals("BODY", body.tagName());
        assertEquals("body", body.normalName());
        zosui.nodes.Element head = doc.head();
        assertEquals("HEAD", head.tagName());
        assertEquals("body", body.normalName());

        zosui.nodes.Element root = doc.selectFirst(new Evaluator.Tag("html"));
        assertEquals("HTML", root.tagName());
        assertEquals("html", root.normalName());
        assertEquals("SHOUTY", doc.title());
    }

    @Test
    public void testClone() {
        zosui.nodes.Document doc = Parser.htmlParser().parseInput("<title>Hello</title> <p>One<p>Two", "");
        zosui.nodes.Document clone = doc.clone();
        assertNotSame(doc, clone);
        assertTrue(doc.hasSameValue(clone));
        assertSame(doc.parser(), clone.parser());
        assertNotSame(doc.outputSettings(), clone.outputSettings());

        assertEquals("<html><head><title>Hello</title></head><body><p>One</p><p>Two</p></body></html>", TextUtil.stripNewlines(clone.html()));
        clone.title("Hello there");
        assertFalse(doc.hasSameValue(clone));
        clone.selectFirst(new Evaluator.Tag("p")).text("One more").attr("id", "1");
        assertEquals("<html><head><title>Hello there</title></head><body><p id=\"1\">One more</p><p>Two</p></body></html>", TextUtil.stripNewlines(clone.html()));
        assertEquals("<html><head><title>Hello</title></head><body><p>One</p><p>Two</p></body></html>", TextUtil.stripNewlines(doc.html()));
    }

    @Test
    @Disabled
    void cloneHasIndependentChildElements() {
        zosui.nodes.Document doc = Parser.htmlParser().parseInput("<p>One</p><p>Two</p>", "");
        List<Element> originalChildren = doc.childElementsList(); // keep the weakly cached list alive
        Document copy = doc.clone();

        assertSame(copy.childNode(0), copy.child(0));
        assertSame(copy, copy.child(0).parent());
        assertNotSame(originalChildren.get(0), copy.child(0));
        assertSame(originalChildren, doc.childElementsList());
    }

    @Test
    void testBasicIndent() {
        zosui.nodes.Document doc = Parser.htmlParser().parseInput("<title>Hello</title> <p>One\n<p>Two\n", "");
        String expect = "<html>\n <head>\n  <title>Hello</title>\n </head>\n <body>\n  <p>One</p>\n  <p>Two</p>\n </body>\n</html>";
        String html = doc.html();
        assertEquals(expect, html);
    }

    @Test
    public void testClonesDeclarations() {
        zosui.nodes.Document doc = Parser.htmlParser().parseInput("<!DOCTYPE html><html><head><title>Doctype test", "");
        zosui.nodes.Document clone = doc.clone();

        assertEquals(doc.html(), clone.html());
        assertEquals("<!doctype html><html><head><title>Doctype test</title></head><body></body></html>",
                TextUtil.stripNewlines(clone.html()));
    }

    @Test
    public void testLocation() {
        // tests location vs base href
        try {
            File in = getFile("/htmltests/basehref.html");
            Charset charset = Charset.forName("UTF-8");
            Reader reader = new FileReader(in, charset);
            Document doc = Parser.htmlParser().parseInput(reader, "http://example.com/");
            String location = doc.location();
            String baseUri = doc.baseUri();
            assertEquals("http://example.com/", location);
            assertEquals("https://example.com/path/file.html?query", baseUri);
            assertEquals("./anotherfile.html", doc.selectFirst(new Evaluator.Tag("a")).attr("href"));
            assertEquals("https://example.com/path/anotherfile.html", doc.selectFirst(new Evaluator.Tag("a")).attr("abs:href"));
        } catch (URISyntaxException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testLocationFromString() {
        Document doc = Parser.htmlParser().parseInput("<p>Hello", "");
        assertEquals("", doc.location());
    }

    @Test
    public void testHtmlAndXmlSyntax() {
        String h = "<!DOCTYPE html><body><img async checked='checked' src='&<>\"'>&lt;&gt;&amp;&quot;<foo />bar";
        Parser parser = Parser.htmlParser();
        parser.tagSet().valueOf("foo", Parser.NamespaceHtml).set(Tag.SelfClose); // customize foo to allow self close
        Document doc = parser.parseInput(h, "");

        doc.outputSettings().syntax(Document.OutputSettings.Syntax.html);
        assertEquals("<!doctype html>\n" +
                "<html>\n" +
                " <head></head>\n" +
                " <body>\n" +
                "  <img async checked src=\"&amp;&lt;&gt;&quot;\">&lt;&gt;&amp;\"<foo></foo>bar\n" + // html won't include self-closing
                " </body>\n" +
                "</html>", doc.html());

        doc.outputSettings().syntax(Document.OutputSettings.Syntax.xml);
        assertEquals("<!DOCTYPE html>\n" +
                "<html>\n" +
                " <head></head>\n" +
                " <body>\n" +
                "  <img async=\"\" checked=\"checked\" src=\"&amp;&lt;&gt;&quot;\" />&lt;&gt;&amp;\"<foo />bar\n" + // xml will
                " </body>\n" +
                "</html>", doc.html());
    }

    @Test
    public void htmlParseDefaultsToHtmlOutputSyntax() {
        Document doc = Parser.htmlParser().parseInput("x", "");
        assertEquals(Document.OutputSettings.Syntax.html, doc.outputSettings().syntax());
    }

    @Test public void testHtmlAppendable() {
        String htmlContent = "<html><head><title>Hello</title></head><body><p>One</p><p>Two</p></body></html>";
        Document document = Parser.htmlParser().parseInput(htmlContent, "");
        Document.OutputSettings outputSettings = new Document.OutputSettings();

        outputSettings.prettyPrint(false);
        document.outputSettings(outputSettings);
        assertEquals(htmlContent, document.html(new StringWriter()).toString());
    }

    @Test
    void outerHtmlAppendableMatchesString() {
        Document doc = Parser.htmlParser().parseInput("<title>One</title><p>Two</p>", "");
        String expected = "<html>\n" +
                " <head>\n" +
                "  <title>One</title>\n" +
                " </head>\n" +
                " <body>\n" +
                "  <p>Two</p>\n" +
                " </body>\n" +
                "</html>";

        assertEquals(expected, doc.outerHtml());

        StringBuilder accum = new StringBuilder("Before ");
        assertSame(accum, doc.outerHtml(accum));
        assertEquals("Before " + expected, accum.toString());
    }

    @Test
    public void testOverflowClone() {
        StringBuilder sb = new StringBuilder();
        sb.append("<head><base href='https://jsoup.org/'>");
        for (int i = 0; i < 100000; i++) {
            sb.append("<div>");
        }
        sb.append("<p>Hello <a href='/example.html'>there</a>");

        Document doc = Parser.htmlParser().parseInput(sb.toString(), "");

        String expectedLink = "https://jsoup.org/example.html";
        assertEquals(expectedLink, doc.selectFirst(new Evaluator.Tag("a")).attr("abs:href"));
        Document clone = doc.clone();
        doc.hasSameValue(clone);
        assertEquals(expectedLink, clone.selectFirst(new Evaluator.Tag("a")).attr("abs:href"));
    }

    @Test
    public void DocumentsWithSameContentAreEqual() {
        Document docA = Parser.htmlParser().parseInput("<div/>One","");
        Document docB = Parser.htmlParser().parseInput("<div/>One","");
        Document docC = Parser.htmlParser().parseInput("<div/>Two", "");

        assertNotEquals(docA, docB);
        assertEquals(docA, docA);
        assertEquals(docA.hashCode(), docA.hashCode());
        assertNotEquals(docA.hashCode(), docC.hashCode());
    }

    @Test
    public void DocumentsWithSameContentAreVerifiable() {
        Document docA = Parser.htmlParser().parseInput("<div/>One","");
        Document docB = Parser.htmlParser().parseInput("<div/>One","");
        Document docC = Parser.htmlParser().parseInput("<div/>Two", "");

        assertTrue(docA.hasSameValue(docB));
        assertFalse(docA.hasSameValue(docC));
    }

    @Test
    public void testMetaCharsetUpdateUtf8() {
        final Document doc = createHtmlDocument("changeThis");
        doc.charset(Charset.forName(charsetUtf8));

        final String htmlCharsetUTF8 = "<html>\n" +
                " <head>\n" +
                "  <meta charset=\"" + charsetUtf8 + "\">\n" +
                " </head>\n" +
                " <body></body>\n" +
                "</html>";
        assertEquals(htmlCharsetUTF8, doc.toString());

        try {
            XPath xPath = XPathFactory.newInstance().newXPath();
            XPathExpression expression = xPath.compile("//meta[@charset]");
            NodeList nodeList = (NodeList) expression.evaluate(doc, XPathConstants.NODESET);
            assertEquals(1, nodeList.getLength());
            Element selectedElement = (Element) nodeList.item(0);
            assertEquals(charsetUtf8, doc.charset().name());
            assertEquals(charsetUtf8, selectedElement.attr("charset"));
            assertEquals(doc.charset(), doc.outputSettings().charset());
        } catch (XPathExpressionException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testMetaCharsetUpdateIso8859() {
        final Document doc = createHtmlDocument("changeThis");
        doc.charset(Charset.forName(charsetIso8859));

        final String htmlCharsetISO = "<html>\n" +
                " <head>\n" +
                "  <meta charset=\"" + charsetIso8859 + "\">\n" +
                " </head>\n" +
                " <body></body>\n" +
                "</html>";
        assertEquals(htmlCharsetISO, doc.toString());

        try {
            XPath xPath = XPathFactory.newInstance().newXPath();
            XPathExpression expression = xPath.compile("//meta[@charset]");
            NodeList nodeList = (NodeList) expression.evaluate(doc, XPathConstants.NODESET);
            assertEquals(1, nodeList.getLength());
            Element selectedElement = (Element) nodeList.item(0);
            assertEquals(charsetIso8859, doc.charset().name());
            assertEquals(charsetIso8859, selectedElement.attr("charset"));
            assertEquals(doc.charset(), doc.outputSettings().charset());
        } catch (XPathExpressionException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testMetaCharsetUpdateNoCharset() {
        final Document docNoCharset = Document.createShell("");
        docNoCharset.charset(Charset.forName(charsetUtf8));

        final String htmlCharsetUTF8 = "<html>\n" +
                " <head>\n" +
                "  <meta charset=\"" + charsetUtf8 + "\">\n" +
                " </head>\n" +
                " <body></body>\n" +
                "</html>";
        assertEquals(htmlCharsetUTF8, docNoCharset.toString());

        try {
            XPath xPath = XPathFactory.newInstance().newXPath();
            XPathExpression expression = xPath.compile("//meta[@charset]");
            NodeList nodeList = (NodeList) expression.evaluate(docNoCharset, XPathConstants.NODESET);
            assertEquals(1, nodeList.getLength());
            Element selectedElement = (Element) nodeList.item(0);
            assertEquals(charsetUtf8, selectedElement.attr("charset"));
        } catch (XPathExpressionException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testMetaCharsetUpdateDisabled() {
        final Document docDisabled = Document.createShell("");

        final String htmlNoCharset = "<html>\n" +
                " <head></head>\n" +
                " <body></body>\n" +
                "</html>";
        assertEquals(htmlNoCharset, docDisabled.toString());

        try {
            XPath xPath = XPathFactory.newInstance().newXPath();
            XPathExpression expression = xPath.compile("//meta[@charset]");
            NodeList nodeList = (NodeList) expression.evaluate(docDisabled, XPathConstants.NODESET);
            assertEquals(0, nodeList.getLength());
        } catch (XPathExpressionException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testMetaCharsetUpdateDisabledNoChanges() {
        final Document doc = createHtmlDocument("dontTouch");

        final String htmlCharset = "<html>\n" +
                " <head>\n" +
                "  <meta charset=\"dontTouch\">\n" +
                "  <meta name=\"charset\" content=\"dontTouch\">\n" +
                " </head>\n" +
                " <body></body>\n" +
                "</html>";
        assertEquals(htmlCharset, doc.toString());

        try {
            XPath xPath = XPathFactory.newInstance().newXPath();
            XPathExpression expression = xPath.compile("//meta[@charset]");
            NodeList nodeList = (NodeList) expression.evaluate(doc, XPathConstants.NODESET);
            assertEquals(1, nodeList.getLength());
            Element selectedElement = (Element) nodeList.item(0);
            assertNotNull(selectedElement);
            assertEquals("dontTouch", selectedElement.attr("charset"));

            expression = xPath.compile("//meta[@name=\"charset\"]");
            nodeList = (NodeList) expression.evaluate(doc, XPathConstants.NODESET);
            assertEquals(1, nodeList.getLength());
            selectedElement = (Element) nodeList.item(0);
            assertNotNull(selectedElement);
            assertEquals("dontTouch", selectedElement.attr("content"));
        } catch (XPathExpressionException e) {
            throw new RuntimeException(e);
        }
    }
}