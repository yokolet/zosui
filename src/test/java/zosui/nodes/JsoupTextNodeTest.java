package zosui.nodes;

import org.junit.jupiter.api.Test;
import zosui.helper.Html5Util;
import zosui.helper.TextUtil;
import zosui.helper.ValidationException;
import zosui.internal.StringUtil;
import zosui.parser.Parser;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class JsoupTextNodeTest {
    @Test
    public void testIsBlank() {
        TextNode one = new TextNode("");
        TextNode two = new TextNode("     ");
        TextNode three = new TextNode("  \n\n   ");
        TextNode four = new TextNode("Hello");
        TextNode five = new TextNode("  \nHello ");

        assertTrue(one.isBlank());
        assertTrue(two.isBlank());
        assertTrue(three.isBlank());
        assertFalse(four.isBlank());
        assertFalse(five.isBlank());
    }

    @Test
    public void testTextBean() {
        Document doc = Parser.parse("<p>One <span>two &amp;</span> three &amp;</p>", "");
        Element p = doc.getElementsByTag("p").first();

        Element span = doc.getElementsByTag("span").first();
        assertEquals("two &", span.text());
        TextNode spanText = (TextNode) span.childNode(0);
        assertEquals("two &", spanText.text());

        TextNode tn = (TextNode) p.childNode(2);
        assertEquals(" three &", tn.text());

        tn.text(" POW!");
        assertEquals("One <span>two &amp;</span> POW!", TextUtil.stripNewlines(p.html()));

        tn.attr(tn.nodeName(), "kablam &");
        assertEquals("kablam &", tn.text());
        assertEquals("One <span>two &amp;</span>kablam &amp;", TextUtil.stripNewlines(p.html()));
    }

    @Test
    public void testSplitText() {
        Document doc = Parser.parse("<div>Hello there</div>", "");
        Element div = doc.getElementsByTag("div").first();
        TextNode tn = (TextNode) div.childNode(0);
        TextNode tail = tn.splitText(6);
        assertEquals("Hello ", tn.getWholeText());
        assertEquals("there", tail.getWholeText());
        tail.text("there!");
        assertEquals("Hello there!", div.text());
        assertSame(tn.parent(), tail.parent());
    }

    @Test
    public void testSplitAndEmbolden() {
        Document doc = Parser.parse("<div>Hello there</div>", "");
        Element div = doc.getElementsByTag("div").first();
        TextNode tn = (TextNode) div.childNode(0);
        TextNode tail = tn.splitText(6);
        tail.wrap("<b></b>");

        assertEquals("Hello <b>there</b>", div.html());
    }

    @Test
    public void testSplitTextValidation() {
        Document doc = Parser.parse("<div>Hello there</div>", "");
        Element div = doc.getElementsByTag("div").first();
        TextNode tn = (TextNode) div.childNode(0);
        Throwable ex = assertThrows(ValidationException.class,
                () -> tn.splitText(-5));
        assertEquals("Split offset must be not be negative", ex.getMessage());

        ex = assertThrows(ValidationException.class,
                () -> tn.splitText(500));
        assertEquals("Split offset must not be greater than current text length", ex.getMessage());
    }

    @Test
    public void testWithSupplementaryCharacter(){
        Document doc = Parser.parse(new String(Character.toChars(135361)), "");
        TextNode t = doc.body().textNodes().get(0);
        assertEquals(new String(Character.toChars(135361)), t.outerHtml().trim());
    }

    @Test
    public void testLeadNodesHaveNoChildren() {
        Document doc = Parser.parse("<div>Hello there</div>", "");
        Element div = doc.getElementsByTag("div").first();
        TextNode tn = (TextNode) div.childNode(0);
        List<Node> nodes = tn.childNodes();
        assertEquals(0, nodes.size());
    }

    @Test
    public void testSpaceNormalise() {
        String whole = "Two  spaces";
        String norm = "Two spaces";
        TextNode tn = new TextNode(whole); // there are 2 spaces between the words
        assertEquals(whole, tn.getWholeText());
        assertEquals(norm, tn.text());
        assertEquals(norm, tn.outerHtml());
        assertEquals(norm, tn.toString());

        Element el = new Element("p");
        el.appendChild(tn); // this used to change the context
        assertSame(el, tn.parent());
        assertEquals(whole, tn.getWholeText());
        assertEquals(norm, tn.text());
        assertEquals(norm, tn.outerHtml());
        assertEquals(norm, tn.toString());

        assertEquals("<p>" + norm + "</p>", el.outerHtml());
        assertEquals(norm, el.html());
        assertEquals(whole, el.wholeText());
    }

    @Test
    public
    void testClone() {
        TextNode x = new TextNode("zzz");
        TextNode y = x.clone();

        assertNotSame(x, y);
        assertEquals(x.outerHtml(), y.outerHtml());

        y.text("yyy");
        assertNotEquals(x.outerHtml(), y.outerHtml());
        assertEquals("zzz", x.text());

        x.attributes(); // already cloned so no impact
        y.text("xxx");
        assertEquals("zzz", x.text());
        assertEquals("xxx", y.text());
    }

    @Test
    public void testCloneAfterAttributesHit() {
        TextNode x = new TextNode("zzz");
        x.attributes(); // moves content from leafnode value to attributes, which were missed in clone
        TextNode y = x.clone();
        y.text("xxx");
        assertEquals("zzz", x.text());
        assertEquals("xxx", y.text());
    }

    @Test
    public void testHasTextWhenIterating() {
        Document doc = Parser.parse("<div>One <p>Two <p>Three", "");
        boolean foundFirst = false;
        for (Element el : doc.getAllElements()) {
            for (Node node : el.childNodes()) {
                if (node instanceof TextNode) {
                    TextNode textNode = (TextNode) node;
                    assertFalse(StringUtil.isBlank(textNode.text()));
                    if (!foundFirst) {
                        foundFirst = true;
                        assertEquals("One ", textNode.text());
                        assertEquals("One ", textNode.getWholeText());
                    }
                }
            }
        }
        assertTrue(foundFirst);
    }

    @Test
    public void testCreateFromEncoded() {
        TextNode tn = TextNode.createFromEncoded("&lt;One&gt;");
        assertEquals("<One>", tn.text());
    }

    @Test
    public void testNormalizeWhiteSpace() {
        assertEquals(" One Two ", TextNode.normaliseWhitespace("  One \n Two\n"));
    }

    @Test
    public void testStripLeadingWhitespace() {
        assertEquals("One Two  ", TextNode.stripLeadingWhitespace("\n One Two  "));
    }

    @Test
    public void testLeafNodeAttributes() {
        TextNode t = new TextNode("First");

        // will hit the !hasAttributes flow
        t.attr(t.nodeName(), "One");
        assertEquals("One", t.attr(t.nodeName()));
        assertFalse(t.hasAttributes());

        Attributes attr = t.attributes();
        assertEquals(1, attr.asList().size()); // vivifies 'One' as an attribute
        assertEquals("One", attr.get(t.nodeName()));
        t.coreValue("Two");
        assertEquals("Two", t.text());

        // arbitrary attributes
        assertFalse(t.hasAttr("foo"));
        t.attr("foo", "bar");
        assertTrue(t.hasAttr("foo"));
        t.removeAttr("foo");
        assertFalse(t.hasAttr("foo"));

        assertEquals("", t.baseUri());
        t.attr("href", "/foo.html");
        assertEquals("", t.absUrl("href")); // cannot abs

        Element p = new Element("p");
        p.doSetBaseUri("https://example.com/");
        p.appendChild(t);
        assertEquals("https://example.com/foo.html", t.absUrl("href"));

        assertEquals(0, t.childNodeSize());
        assertSame(t, t.empty());
        assertEquals(0, t.ensureChildNodes().size());

        TextNode clone = t.clone();
        assertTrue(t.hasSameValue(clone));
        assertEquals("/foo.html", clone.attr("href"));
        assertEquals("Two", clone.text());
    }

    @Test
    public void teestParentElement() {
        Document doc = Parser.parse("<p>Text</p>", "");
        TextNode text = (TextNode) Html5Util.selectElements(doc, "//text()").item(0);
        assertNotNull(text);
        Element p = text.parent();
        assertNotNull(p);
        p = text.parentElement();
        assertNotNull(p);
    }
}
