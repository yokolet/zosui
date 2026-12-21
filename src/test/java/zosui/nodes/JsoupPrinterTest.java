package zosui.nodes;

import org.junit.jupiter.api.Test;
import zosui.parser.Parser;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class JsoupPrinterTest {
    private static File getFile(String resourceName) {
        try {
            URL resource = JsoupPrinterTest.class.getResource(resourceName);
            return resource != null ? new File(resource.toURI()) : null;
        } catch (URISyntaxException e) {
            throw new RuntimeException(e);
        }
    }

    private static String getFileAsString(File file) {
        byte[] bytes = null;
        try {
            bytes = Files.readAllBytes(file.toPath());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return new String(bytes);
    }

    @Test
    public void testPretty() {
        File file = getFile("/printertests/input-1.html");
        try {
            Document doc = Parser.htmlParser().parseInput(new FileReader(file), "");
            String expected = getFileAsString(getFile("/printertests/pretty-1.html"));
            String html = doc.html();
            assertEquals(expected, html);
            assertEquals(html, doc.outerHtml());
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testPassThru() {
        File file = getFile("/printertests/input-1.html");
        try {
            Document doc = Parser.htmlParser().parseInput(new FileReader(file), "");
            doc.outputSettings().prettyPrint(false);
            String expected = getFileAsString(getFile("/printertests/passthru-1.html"));
            String html = doc.html();
            assertEquals(expected, html);
            assertEquals(html, doc.outerHtml());
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testOutline() {
        File file = getFile("/printertests/input-1.html");
        try {
            Document doc = Parser.htmlParser().parseInput(new FileReader(file), "");
            doc.outputSettings().outline(true);
            String expected = getFileAsString(getFile("/printertests/outline-1.html"));
            String html = doc.html();
            assertEquals(expected, html);
            assertEquals(html, doc.outerHtml());
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void testSequentialTextNodesDontCollapse() {
        Document doc = Parser.parse("<div><div></div>Hello</div>", ""); // needs to be text that would indent
        Element div = doc.getElementsByTag("div").first();
        TextNode hello = (TextNode) div.childNode(1);
        hello.after(" there.");
        assertEquals("Hello", hello.getWholeText());
        assertEquals(" there.", ((TextNode) hello.nextSibling()).getWholeText());

        assertEquals("Hello there.", div.text());
        assertEquals("<div></div>\nHello there.", div.html());
        assertEquals("<div>\n <div></div>\n Hello there.\n</div>", div.outerHtml());
    }

    @Test
    public void testSequentialTextNodesCollapseAdjacentWhitespace() {
        Document doc = Parser.parseBodyFragment("Before <span> </span> After", "");
        doc.getElementsByTag("span")
                .first()
                .after(new TextNode("")).after(new TextNode("")).after(new TextNode(" ")).after(new TextNode(""))
                .remove();
        assertEquals(6, doc.body().textNodes().size()); // no collapse before printing
        assertEquals("Before After", doc.body().html());
    }

    @Test
    public void testDontCollapseTextAfterNonElements() {
        Document doc = Parser.parse("<div><div></div>Hello <!-- -_- --> there</div>", "");
        Element body = doc.body();
        assertEquals("Hello there", body.text());
        assertEquals("<div>\n <div></div>\n Hello <!-- -_- -->\n  there\n</div>", body.html());
    }

    @Test
    public void testSpaceAfterSpanInBlock() {
        String html = "<div> <span>Span</span> \n Text  <span>Follow</span></div> <p> <span>Span</span>  Text <span>Follow</span> </p>";
        Document doc = Parser.parse(html, "");
        Element body = doc.body();
        assertEquals("Span Text Follow Span Text Follow", body.text());
        assertEquals("<div>\n <span>Span</span> Text <span>Follow</span>\n</div>\n<p><span>Span</span> Text <span>Follow</span></p>", body.html());
    }
}
