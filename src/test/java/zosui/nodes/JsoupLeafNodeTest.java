package zosui.nodes;

import org.junit.jupiter.api.Test;
import zosui.helper.Html5Util;
import zosui.parser.Parser;
import zosui.select.Elements;
import zosui.select.NodeFilter;

import static org.junit.jupiter.api.Assertions.*;

public class JsoupLeafNodeTest {
    @Test
    public void testDoesNotGetAttributesTooEasily() {
        // test to make sure we're not setting attributes on all nodes right away
        String body = "<p>One <!-- Two --> Three<![CDATA[Four]]></p>";
        Document doc = Parser.parse(body, "https://example.com/");
        assertTrue(hasAnyAttributes(doc)); // should have one - the base uri on the doc

        assertFalse(hasAnyAttributes(Parser.parse("<div>None</div>", ""))); // no base uri

        Element html = doc.child(0);
        assertFalse(hasAnyAttributes(html));

        String s = doc.outerHtml();
        assertFalse(hasAnyAttributes(html));

        Elements els = doc.getElementsByTag("p");
        Element p = els.first();
        assertEquals(1, els.size());
        assertFalse(hasAnyAttributes(html));

        String id = p.id();
        assertEquals("", id);
        assertFalse(p.hasClass("Foobs"));
        assertFalse(hasAnyAttributes(html));

        p.addClass("Foobs");
        assertTrue(p.hasClass("Foobs"));
        assertTrue(hasAnyAttributes(html));
        assertTrue(hasAnyAttributes(p));

        Attributes attributes = p.attributes();
        assertTrue(attributes.hasKey("class"));
        p.clearAttributes();
        assertFalse(hasAnyAttributes(p));
        assertFalse(hasAnyAttributes(html));
        assertFalse(attributes.hasKey("class"));
    }

    private boolean hasAnyAttributes(Node node) {
        final boolean[] found = new boolean[1];
        node.filter(new NodeFilter() {
            @Override
            public FilterResult head(Node node, int depth) {
                boolean nodeWithAttributes = switch (node.nodeName()) {
                    case "#document" -> ((Document) node).hasAttributesInner();
                    case "#comment" -> ((Comment) node).hasAttributesInner();
                    case "#doctype" -> ((DocumentType)node).hasAttributesInner();
                    case "#processing-instruction" -> ((ProcessingInstruction)node).hasAttributesInner();
                    case "#text" -> ((TextNode) node).hasAttributesInner();
                    default -> node.hasAttributes();
                };
                if (nodeWithAttributes) {
                    found[0] = true;
                    return FilterResult.STOP;
                } else {
                    return FilterResult.CONTINUE;
                }
            }

            @Override
            public FilterResult tail(Node node, int depth) {
                return FilterResult.CONTINUE;
            }
        });
        return found[0];
    }
}
