package zosui.nodes;

import org.junit.jupiter.api.Test;
import zosui.parser.ParseSettings;
import zosui.parser.Parser;

import static org.junit.jupiter.api.Assertions.*;

public class JsoupAttributeTest {
    @Test
    public void testHtml() {
        Attribute attr = new Attribute("key", "value &");
        assertEquals("key=\"value &amp;\"", attr.html());
        assertEquals(attr.html(), attr.toString());
    }

    @Test
    public void testHtmlWithLtAndGtInValue() {
        Attribute attr = new Attribute("key", "<value>");
        assertEquals("key=\"&lt;value&gt;\"", attr.html());
    }

    @Test
    public void testWithSupplementaryCharacterInAttributeKeyAndValue() {
        String s = new String(Character.toChars(135361));
        Attribute attr = new Attribute(s, "A" + s + "B");
        assertEquals(s + "=\"A" + s + "B\"", attr.html());
        assertEquals(attr.html(), attr.toString());
    }

    @Test
    public void testValidatesKeysNotEmpty() {
        assertThrows(IllegalArgumentException.class, () -> new Attribute(" ", "Check"));
    }

    @Test
    public void testValidatesKeysNotEmptyViaSet() {
        assertThrows(IllegalArgumentException.class, () -> {
            Attribute attr = new Attribute("One", "Check");
            attr.setKey(" ");
        });
    }

    @Test
    public void testBooleanAttributesAreEmptyStringValues() {
        Document doc = Parser.parse("<div hidden>", "");
        Attributes attributes = doc.body().child(0).attributes();
        assertEquals("", attributes.get("hidden"));

        Attribute first = attributes.iterator().next();
        assertEquals("hidden", first.getKey());
        assertEquals("", first.getValue());
        assertFalse(first.hasDeclaredValue());
        assertTrue(Attribute.isBooleanAttribute(first.getKey()));
    }

    @Test
    public void testSettersOnOrphanAttribute() {
        Attribute attr = new Attribute("one", "two");
        attr.setKey("three");
        attr.setValue("four");
        assertEquals("three", attr.getKey());
        assertEquals("four", attr.getValue());
        assertNull(attr.parent);
    }

    @Test
    public void testSettersAfterParentRemoval() {
        // tests key and value set on a retained attribute after disconnected from parent
        Attributes attrs = new Attributes();
        attrs.put("foo", "bar");
        Attribute attr = attrs.attribute("foo");
        assertNotNull(attr);
        attrs.remove("foo");
        assertEquals("foo", attr.getKey());
        assertEquals("bar", attr.getValue());
        attr.setKey("new");
        attr.setValue("newer");
        assertEquals("new", attr.getKey());
        assertEquals("newer", attr.getValue());
    }

    @Test
    public void testHasValue() {
        Attribute a1 = new Attribute("one", "");
        Attribute a2 = new Attribute("two", null);
        Attribute a3 = new Attribute("thr", "thr");

        assertTrue(a1.hasDeclaredValue());
        assertFalse(a2.hasDeclaredValue());
        assertTrue(a3.hasDeclaredValue());
    }

    @Test
    public void testCanSetValueToNull() {
        Attribute attr = new Attribute("one", "val");
        attr.setValue(null);
        assertEquals("one", attr.html());
        assertEquals("", attr.getValue());
    }

    @Test
    public void testBooleanAttributesAreNotCaseSensitive() {
        assertTrue(Attribute.isBooleanAttribute("required"));
        assertTrue(Attribute.isBooleanAttribute("REQUIRED"));
        assertTrue(Attribute.isBooleanAttribute("rEQUIREd"));
        assertFalse(Attribute.isBooleanAttribute("random string"));

        String html = "<a href=autofocus REQUIRED>One</a>";
        Document doc = Parser.parse(html, "");
        assertEquals("<a href=\"autofocus\" required>One</a>", doc.getElementsByTag("a").first().outerHtml());

        Parser parser = Parser.htmlParser().settings(ParseSettings.preserveCase);
        Document doc2 = parser.parseInput(html, "");
        assertEquals("<a href=\"autofocus\" REQUIRED>One</a>", doc2.getElementsByTag("a").first().outerHtml());
    }

    @Test
    public void testOrphanNamespace() {
        Attribute attr = new Attribute("one", "two");
        assertEquals("", attr.namespace());
    }

    @Test
    public void testTrimsWhitespaceButPreservesNameControls() {
        Attribute attr = new Attribute(" \tDATA-X\u0001\n", "one");
        assertEquals("DATA-X\u0001", attr.getKey());
        attr.setKey(" \r\u0001\f");
        assertEquals("\u0001", attr.getKey());
        assertEquals("_=\"one\"", attr.html()); // serialization still repairs invalid HTML names
    }
}
