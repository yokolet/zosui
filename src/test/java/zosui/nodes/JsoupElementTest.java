package zosui.nodes;

import org.junit.jupiter.api.Test;

import zosui.helper.Html5Util;
import zosui.parser.ParseSettings;
import zosui.parser.Parser;
import zosui.select.Elements;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class JsoupElementTest {
    private final String reference = "<div id=div1><p>Hello</p><p>Another <b>element</b></p><div id=div2><img src=foo.png></div></div>";

    @Test
    public void testId() {
        Document doc = Parser.parse("<div id=Foo>", "");
        org.w3c.dom.NodeList nodeList = doc.getElementsByTagName("div");
        assertTrue(nodeList.getLength() > 0);
        Element element = (Element) nodeList.item(0);
        assertEquals("Foo", element.id());
    }

    @Test
    public void testSetId() {
        Document doc = Parser.parse("<div id=Boo>", "");
        org.w3c.dom.NodeList nodeList = doc.getElementsByTagName("div");
        assertTrue(nodeList.getLength() > 0);
        Element element = (Element) nodeList.item(0);
        element.id("Foo");
        assertEquals("Foo", element.id());
    }

    @Test
    public void testGetElementsByTag() {
        Document doc = Parser.parse(reference, "");
        List<Element> divs = doc.getElementsByTag("div");
        assertEquals(2, divs.size());
        assertEquals("div1", divs.get(0).id());
        assertEquals("div2", divs.get(1).id());

        List<Element> ps = doc.getElementsByTag("p");
        assertEquals(2, ps.size());
        assertEquals("Hello", ((TextNode) ps.get(0).childNode(0)).getWholeText());
        assertEquals("Another ", ((TextNode) ps.get(1).childNode(0)).getWholeText());
        List<Element> ps2 = doc.getElementsByTag("P");
        assertEquals(ps, ps2);

        List<Element> imgs = doc.getElementsByTag("img");
        assertEquals("foo.png", imgs.get(0).attr("src"));

        List<Element> empty = doc.getElementsByTag("wtf");
        assertEquals(0, empty.size());
    }

    @Test
    public void testGetNamespacedElementsByTag() {
        Document doc = Parser.parse("<div><abc:def id=1>Hello</abc:def></div>", "");
        List<Element> els = doc.getElementsByTag("abc:def");
        assertEquals(1, els.size());
        assertEquals("1", els.get(0).id());
        assertEquals("abc:def", els.get(0).tagName());
    }

    @Test
    public void testGetElementById() {
        Document doc = Parser.parse(reference, "");
        Element div = doc.getElementById("div1");
        assertEquals("div1", div.id());
        assertNull(doc.getElementById("none"));

        Document doc2 = Parser.parse("<div id=1><div id=2><p>Hello <span id=2>world!</span></p></div></div>", "");
        Element div2 = doc2.getElementById("2");
        assertEquals("div", div2.tagName()); // not the span
        Element span = div2.child(0).getElementById("2"); // called from <p> context should be span
        assertEquals("span", span.tagName());
    }

    @Test
    public void testGetText() {
        Document doc = Parser.parse(reference, "");
        assertEquals("Hello Another element", doc.text());
        assertEquals("Another element", doc.getElementsByTag("p").get(1).text());
    }

    @Test
    public void testGetChildText() {
        Document doc = Parser.parse("<p>Hello <b>there</b> now", "");
        Element p = doc.getElementsByTag("p").first();
        assertEquals("Hello there now", p.text());
        assertEquals("Hello now", p.ownText());
    }

    @Test
    public void testNormalisesText() {
        String h = "<p>Hello<p>There.</p> \n <p>Here <b>is</b> \n s<b>om</b>e text.";
        Document doc = Parser.parse(h, "");
        String text = doc.text();
        assertEquals("Hello There. Here is some text.", text);
    }

    @Test
    public void testKeepsPreText() {
        String h = "<p>Hello \n \n there.</p> <div><pre>  What's \n\n  that?</pre>";
        Document doc = Parser.parse(h, "");
        assertEquals("Hello there.   What's \n\n  that?", doc.text());
    }

    @Test
    public void testKeepsPreTextInCode() {
        String h = "<pre><code>code\n\ncode</code></pre>";
        Document doc = Parser.parse(h, "");
        assertEquals("code\n\ncode", doc.text());
        assertEquals("<pre><code>code\n\ncode</code></pre>", doc.body().html());
    }

    @Test
    public void testKeepsPreTextAtDepth() {
        String h = "<pre><code><span><b>code\n\ncode</b></span></code></pre>";
        Document doc = Parser.parse(h, "");
        assertEquals("code\n\ncode", doc.text());
        assertEquals("<pre><code><span><b>code\n\ncode</b></span></code></pre>", doc.body().html());
    }

    @Test
    public void testNotWrapBlocksInPre() {
        String h = "<pre><span><foo><div>TEST\n TEST</div></foo></span></pre>";
        Document doc = Parser.parse(h, "");
        assertEquals("TEST\n TEST", doc.wholeText());
        assertEquals(h, doc.body().html());
    }

    @Test
    public void testBrHasSpace() {
        String h = "<p>Hello<br>there</p>";
        Document doc = Parser.parse(h, "");
        assertEquals("Hello there", doc.text());
        assertEquals("Hello there", doc.getElementsByTag("p").first().ownText());

        h = "<p>Hello <br> there</p>";
        doc = Parser.parse(h, "");
        assertEquals("Hello there", doc.text());
    }

    @Test
    public void testBrHasSpaceCaseSensitive() {
        String h = "<p>Hello<br>there<BR>now</p>";
        Parser parser = Parser.htmlParser().settings(ParseSettings.preserveCase);
        Document doc = parser.parse(h, "");
        assertEquals("Hello there now", doc.text());
        assertEquals("Hello there now", doc.getElementsByTag("p").first().ownText());

        h = "<p>Hello <br> there <BR> now</p>";
        doc = Parser.parse(h, "");
        assertEquals("Hello there now", doc.text());
    }

    @Test
    public void testTextHasSpacesAfterBlock() {
        String h = "<div>One</div><div>Two</div><span>Three</span><p>Fou<i>r</i></p>";
        Document doc = Parser.parse(h, "");
        String text = doc.text();
        String wholeText = doc.wholeText();

        assertEquals("One Two Three Four", text);
        assertEquals("OneTwoThreeFour",wholeText);

        h = "<span>One</span><span>Two</span>";
        doc = Parser.parse(h, "");
        assertEquals("OneTwo", doc.text());
    }

    @Test
    public void testWholeText() {
        Document doc = Parser.parse("<p> Hello\nthere &nbsp;  </p>", "");
        assertEquals(" Hello\nthere    ", doc.wholeText());

        doc = Parser.parse("<p>Hello  \n  there</p>", "");
        assertEquals("Hello  \n  there", doc.wholeText());

        doc = Parser.parse("<p>Hello  <div>\n  there</div></p>", "");
        assertEquals("Hello  \n  there", doc.wholeText());
    }

    @Test
    public void testWholeTextRuns() {
        Document doc = Parser.parse("<div><p id=1></p><p id=2> </p><p id=3>.  </p>", "");
        Element p1 = Html5Util.selectFirstElement(doc, "//*[@id='1']");
        Element p2 = Html5Util.selectFirstElement(doc, "//*[@id='2']");
        Element p3 = Html5Util.selectFirstElement(doc, "//*[@id='3']");

        assertEquals("", p1.wholeText());
        assertEquals(" ", p2.wholeText());
        assertEquals(".  ", p3.wholeText());
    }

    @Test
    public void testButtonTextHasSpaces() {
        Document doc = Parser.parse("<html><button>Reply</button><button>All</button></html>", "");
        String text = doc.body().text();
        String wholetext = doc.body().wholeText();

        assertEquals("Reply All", text);
        assertEquals("ReplyAll", wholetext);
    }

    @Test
    public void testGetSiblings() {
        Document doc = Parser.parse("<div><p>Hello<p id=1>there<p>this<p>is<p>an<p id=last>element</div>", "");
        Element p = doc.getElementById("1");
        assertEquals("there", p.text());
        assertEquals("Hello", p.previousElementSibling().text());
        assertEquals("this", p.nextElementSibling().text());
        assertEquals("Hello", p.firstElementSibling().text());
        assertEquals("element", p.lastElementSibling().text());
        assertNull(p.lastElementSibling().nextElementSibling());
        assertNull(p.firstElementSibling().previousElementSibling());
    }

    @Test
    public void testGetNextElementSibling() {
        Document doc = Parser.parse("<p>One</p>Two<p>Three</p>", "");
        Element element = doc.getElementsByTag("p").first();
        assertNull(element.previousElementSibling());
        Element next = element.nextElementSibling();
        assertNotNull(next);
        assertEquals("Three", next.text());
        assertNull(next.nextElementSibling());
    }

    @Test
    public void testGetPrevElementSibling() {
        Document doc = Parser.parse("<p>One</p>Two<p>Three</p>", "");
        Element element = Html5Util.selectFirstElement(doc, "//p[contains(., 'Three')]");
        assertNull(element.nextElementSibling());
        Element prev = element.previousElementSibling();
        assertNotNull(prev);
        assertEquals("One", prev.text());
        assertNull(prev.previousElementSibling());
    }

    @Test
    public void testGetSiblingsWithDuplicateContent() {
        Document doc = Parser.parse("<div><p>Hello<p id=1>there<p>this<p>this<p>is<p>an<p id=last>element</div>", "");
        Element p = doc.getElementById("1");
        assertEquals("there", p.text());
        assertEquals("Hello", p.previousElementSibling().text());
        assertEquals("this", p.nextElementSibling().text());
        assertEquals("this", p.nextElementSibling().nextElementSibling().text());
        assertEquals("is", p.nextElementSibling().nextElementSibling().nextElementSibling().text());
        assertEquals("Hello", p.firstElementSibling().text());
        assertEquals("element", p.lastElementSibling().text());
    }

    @Test
    public void testFirstElementSiblingOnOrphan() {
        Element p = new Element("p");
        assertSame(p, p.firstElementSibling());
        assertSame(p, p.lastElementSibling());
    }

    @Test
    public void testFirstAndLastSiblings() {
        Document doc = Parser.parse("<div><p>One<p>Two<p>Three", "");
        Element div = doc.getElementsByTag("div").first();
        Element one = div.child(0);
        Element two = div.child(1);
        Element three = div.child(2);

        assertSame(one, one.firstElementSibling());
        assertSame(one, two.firstElementSibling());
        assertSame(three, three.lastElementSibling());
        assertSame(three, two.lastElementSibling());
        assertNull(one.previousElementSibling());
        assertNull(three.nextElementSibling());
    }

    @Test
    public void testGetParents() {
        Document doc = Parser.parse("<div><p>Hello <span>there</span></div>", "");
        Element span = doc.getElementsByTag("span").first();
        Elements parents = span.parents();

        assertEquals(4, parents.size());
        assertEquals("p", parents.get(0).tagName());
        assertEquals("div", parents.get(1).tagName());
        assertEquals("body", parents.get(2).tagName());
        assertEquals("html", parents.get(3).tagName());

        Element orphan = new Element("p");
        Elements none = orphan.parents();
        assertEquals(0, none.size());
    }

    @Test
    public void testElementSiblingIndex() {
        Document doc = Parser.parse("<div><p>One</p>...<p>Two</p>...<p>Three</p>", "");
        Elements ps = doc.getElementsByTag("p");
        assertEquals(0, ps.get(0).elementSiblingIndex());
        assertEquals(1, ps.get(1).elementSiblingIndex());
        assertEquals(2, ps.get(2).elementSiblingIndex());
    }

    @Test
    public void testElementSiblingIndexSameContent() {
        Document doc = Parser.parse("<div><p>One</p>...<p>One</p>...<p>One</p>", "");
        Elements ps = doc.getElementsByTag("p");
        assertEquals(0, ps.get(0).elementSiblingIndex());
        assertEquals(1, ps.get(1).elementSiblingIndex());
        assertEquals(2, ps.get(2).elementSiblingIndex());
    }

    @Test
    public void testGetElementsWithAttributeDash() {
        Document doc = Parser.parse("<meta http-equiv=content-type value=utf8 id=1> <meta name=foo content=bar id=2> <div http-equiv=content-type value=utf8 id=3>", "");
        org.w3c.dom.NodeList nodeList = Html5Util.selectElements(doc, "//meta[@http-equiv='content-type' or @charset]");
        assertEquals(1, nodeList.getLength());
        assertEquals("1", ((Element)nodeList.item(0)).id());
    }
}
