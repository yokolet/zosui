package zosui.nodes;

import org.junit.jupiter.api.Test;
import zosui.helper.Html5Util;
import zosui.parser.Parser;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static zosui.nodes.Document.OutputSettings.Syntax.xml;

public class JsoupProcessingInstructionTest {
    @Test
    public void testExposesTargetAndData() {
        ProcessingInstruction instruction = new ProcessingInstruction("target", "some data");

        assertEquals("#processing-instruction", instruction.nodeName());
        assertEquals("target", instruction.target());
        assertEquals("some data", instruction.data());
        assertEquals("some data", instruction.nodeValue());
    }

    @Test
    public void testSerializesForHtmlAndXml() {
        ProcessingInstruction empty = new ProcessingInstruction("target", "");
        ProcessingInstruction data = new ProcessingInstruction("target", "some data");

        assertEquals("<?target ?>", empty.outerHtml());
        assertEquals("<?target some data?>", data.outerHtml());

        Document xmlDocument = new Document("");
        xmlDocument.outputSettings().syntax(xml).prettyPrint(false);
        xmlDocument.appendChild(empty).appendChild(data);
        assertEquals("<?target?><?target some data?>", xmlDocument.outerHtml());
    }

    @Test
    public void testParsesDataWhenAttributesAreAccessed() {
        ProcessingInstruction instruction = new ProcessingInstruction("target", "one='1' two = unquoted");

        assertEquals("one='1' two = unquoted", instruction.data());
        assertEquals("1", instruction.attr("one"));
        assertEquals("one=\"1\" two=\"unquoted\"", instruction.data());

        instruction.attr("three", "3").attr("empty", "");
        assertEquals("one=\"1\" two=\"unquoted\" three=\"3\" empty=\"\"", instruction.data());
    }

    @Test
    public void testStopsParsingAttributesAtCloser() {
        ProcessingInstruction instruction = new ProcessingInstruction("target", "foo=bar><a href>text");

        assertEquals("bar", instruction.attr("foo"));
        assertEquals("foo=\"bar\"", instruction.data());

        instruction.attr("added", "value");
        assertEquals("foo=\"bar\" added=\"value\"", instruction.data());
    }

    @Test
    public void testDataSetterUpdatesParsedAttributes() {
        ProcessingInstruction instruction = new ProcessingInstruction("target", "one='1'");
        Attributes attributes = instruction.attributes();

        instruction.data("Two='2'");

        assertSame(attributes, instruction.attributes());
        assertFalse(attributes.hasKey("one"));
        assertEquals("2", attributes.get("two"));
        assertEquals("two=\"2\"", instruction.data());

        attributes.put("three", "3");
        assertEquals("two=\"2\" three=\"3\"", instruction.data());
    }

    @Test
    public void testAttributeNamedLikeNodePreservesInstructionData() {
        ProcessingInstruction instruction = new ProcessingInstruction("target", "one='1'");

        instruction.attr(instruction.nodeName(), "value");

        assertEquals("1", instruction.attr("one"));
        assertEquals("value", instruction.attr(instruction.nodeName()));
    }

    @Test
    public void testParsesAttributesWithDocumentParser() {
        ProcessingInstruction html = (ProcessingInstruction) Parser.parse("<body><?target Mixed='1'>", "")
                .body().childNode(0);
        ProcessingInstruction detached = new ProcessingInstruction("target", "Mixed='1'");

        html.attributes();
        detached.attributes();

        assertEquals("mixed=\"1\"", html.data());
        assertEquals("mixed=\"1\"", detached.data());
        assertEquals("1", html.attr("mixed"));
        assertEquals("1", detached.attr("mixed"));
    }

    @Test
    public void testParsingAttributesDoesNotChangeDocumentParserErrors() {
        Parser parser = Parser.htmlParser().setTrackErrors(10);
        Document document = parser.parseInput("<body></span><?target one='1'>", "");
        int errors = parser.getErrors().size();
        ProcessingInstruction instruction = document.nodeStream(ProcessingInstruction.class).findFirst()
                .orElseThrow(() -> new AssertionError("processing instruction missing"));

        assertTrue(errors > 0);
        instruction.attributes();
        assertEquals(errors, parser.getErrors().size());
    }

    @Test
    public void testSerializesAttributesWithDocumentSettings() {
        Document html = Parser.parse("<body></body>", "");
        ProcessingInstruction htmlInstruction = new ProcessingInstruction("target", "checked=''");
        html.body().appendChild(htmlInstruction);
        htmlInstruction.attributes().put("added", "1");

        assertEquals("checked added=\"1\"", htmlInstruction.data());
        assertEquals("<?target checked added=\"1\"?>", htmlInstruction.outerHtml());
    }

    @Test
    public void testSerializesAttributesWithUniqueRepairedNames() {
        ProcessingInstruction instruction = new ProcessingInstruction("target", "");
        instruction.attributes()
                .put("a b", "1")
                .put("a_b", "2");

        assertEquals("_a_b=\"1\" a_b=\"2\"", instruction.data());
    }

    @Test
    public void testCloneIsIndependent() {
        ProcessingInstruction original = new ProcessingInstruction("target", "one='1'");
        original.attr("metadata", "original");
        ProcessingInstruction clone = original.clone();

        clone.data("two='2'").attr("metadata", "clone");

        assertEquals("one=\"1\" metadata=\"original\"", original.data());
        assertEquals("original", original.attr("metadata"));
        assertEquals("two=\"2\" metadata=\"clone\"", clone.data());
        assertEquals("clone", clone.attr("metadata"));
    }

    @Test
    public void testHtmlAndXmlParsersCreateProcessingInstructions() {
        ProcessingInstruction html = (ProcessingInstruction) Parser.parse("<body><?target one='1'>", "")
                .body().childNode(0);
        assertEquals("one='1'", html.data());
    }

    @Test
    public void testMovesTemplateContentToEarlierMarker() {
        String html = "<select id='countries'><?marker name='country-options'?></select>\n" +
                "<template for=country-options><option>Antigua</option><option>Barbuda</option></template>";
        Document document = Parser.parse(html, "");
        Element select = document.getElementsByTag("select").first();
        Element template = Html5Util.selectFirstElement(document, "//template[@for]"); // document.expectFirst("template[for]");
        org.w3c.dom.NodeList nodeList =
                Html5Util.selectElements(document, "//processing-instruction('marker')");
        assertEquals(1, nodeList.getLength());
        assertEquals(ProcessingInstruction.class, nodeList.item(0).getClass());
        ProcessingInstruction marker = (ProcessingInstruction) nodeList.item(0);
        assertEquals(template.attr("for"), marker.attr("name"));

        marker.replaceWith(template);
        template.unwrap();

        document.outputSettings().prettyPrint(false);
        assertEquals("<select id=\"countries\"><option>Antigua</option><option>Barbuda</option></select>", select.outerHtml());
    }

    @Test
    public void testReplaceAllTemplateMarkers() {
        String html = "<main>" +
                "<select id=countries><?marker name=country-options?></select>" +
                "<ul id=animals><?marker name=animal-items?></ul>" +
                "</main>" +
                "<template for=animal-items><li>Alpaca</li><li>Bear</li></template>" +
                "<template for=country-options><option>Antigua</option><option>Barbuda</option></template>";
        Document document = Parser.parse(html, "");
        org.w3c.dom.NodeList piList = Html5Util.selectElements(document, "//processing-instruction('marker')");
        Map<String, ProcessingInstruction> piMap = new HashMap<String, ProcessingInstruction>();
        for (int i = 0; i < piList.getLength(); i++) {
            ProcessingInstruction pi = (ProcessingInstruction) piList.item(i);
            piMap.put(pi.getData(), pi);
        }
        org.w3c.dom.NodeList templates = Html5Util.selectElements(document, "//template[@for]");
        for (int i = 0; i < templates.getLength(); i++) {
            Element template = (Element) templates.item(i);
            String data = "name=" + template.attr("for");
            ProcessingInstruction marker = piMap.get(data);
            assertNotNull(marker);
            marker.replaceWith(template);
            template.unwrap();
        }

        document.outputSettings().prettyPrint(false);
        assertEquals("<main><select id=\"countries\"><option>Antigua</option><option>Barbuda</option></select>" +
                "<ul id=\"animals\"><li>Alpaca</li><li>Bear</li></ul></main>", document.body().html());
    }

    @Test
    public void testProcessingInstructionDoesNotMakeAnElementNonEmpty() {
        Document document = Parser.parse("<div><?target data></div><div>text</div>", "");

        org.w3c.dom.NodeList nodes = Html5Util.selectElements(document, "//div[not(*) and not(text())]");
        assertEquals(1, nodes.getLength());
        Node node = (Node)nodes.item(0).getFirstChild();
        assertTrue(node instanceof ProcessingInstruction);
    }
}
