package zosui.nodes;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import zosui.helper.Html5Util;
import zosui.helper.TextUtil;
import zosui.internal.StringUtil;
import zosui.parser.ParseSettings;
import zosui.parser.Parser;
import zosui.parser.Tag;
import zosui.select.Elements;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static zosui.parser.Parser.NamespaceHtml;

public class JsoupElementTest {
    private final String reference = "<div id=div1><p>Hello</p><p>Another <b>element</b></p><div id=div2><img src=foo.png></div></div>";

    public static void assertRoundTripsBodyHtmlAndText(String html, String expectedBodyHtml, String expectedText) {
        Document parsed = Parser.parse(html, "");
        String printed = parsed.body().html();
        assertEquals(expectedBodyHtml, printed);

        Document reparsed = Parser.parse(printed, "");
        assertEquals(expectedText, reparsed.text());
    }

    private static void assertTextAndWholeText(String html, String expectedText, String expectedWholeText) {
        Document doc = Parser.parse(html, "");
        assertEquals(expectedText, doc.body().text());
        assertEquals(expectedWholeText, doc.body().wholeText());
    }

    private static void assertStoredSiblingIndexes(Element parent) {
        for (int i = 0; i < parent.childNodeSize(); i++) {
            Node child = parent.childNode(i);
            assertEquals(i, child.siblingIndex);
            assertSame(parent, child.parent());
        }
    }

    /**
     Checks classNames() output order for a single raw class attribute value.
     */
    private static void assertClassNames(String classAttr, String... expected) {
        Element div = new Element("div");
        if (classAttr != null)
            div.attr("class", classAttr);
        assertArrayEquals(expected, div.classNames().toArray());
    }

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

    @Test
    public void testGetElementsWithAttributeValue() {
        Document doc = Parser.parse("<div style='bold'><p><p><b style></b></p></div>", "");
        org.w3c.dom.NodeList nodeList = Html5Util.selectElements(doc, "//*[@style='bold']");
        assertEquals(1, nodeList.getLength());
        assertEquals("div", ((Element) nodeList.item(0)).tagName());

        nodeList = Html5Util.selectElements(doc, "//*[@style='none']");
        assertEquals(0, nodeList.getLength());
    }

    @Test
    public void testClassDomMethods() {
        Document doc = Parser.parse("<div><span class=' mellow yellow '>Hello <b>Yellow</b></span></div>", "");
        org.w3c.dom.NodeList nodeList = Html5Util.selectElements(doc, "//*[@class]");
        Element span = (Element) nodeList.item(0);
        assertEquals("mellow yellow", span.className());
        assertTrue(span.hasClass("mellow"));
        assertTrue(span.hasClass("yellow"));
        Set<String> classes = span.classNames();
        assertEquals(2, classes.size());
        assertTrue(classes.contains("mellow"));
        assertTrue(classes.contains("yellow"));

        assertEquals("", doc.className());
        classes = doc.classNames();
        assertEquals(0, classes.size());
        assertFalse(doc.hasClass("mellow"));
    }

    @Test
    public void testHasClassDomMethods() {
        Tag tag = Tag.valueOf("a");
        Attributes attribs = new Attributes();
        Element el = new Element(tag, "", attribs);

        attribs.put("class", "toto");
        boolean hasClass = el.hasClass("toto");
        assertTrue(hasClass);

        attribs.put("class", " toto");
        hasClass = el.hasClass("toto");
        assertTrue(hasClass);

        attribs.put("class", "toto ");
        hasClass = el.hasClass("toto");
        assertTrue(hasClass);

        attribs.put("class", "\ttoto ");
        hasClass = el.hasClass("toto");
        assertTrue(hasClass);

        attribs.put("class", "  toto ");
        hasClass = el.hasClass("toto");
        assertTrue(hasClass);

        attribs.put("class", "ab");
        hasClass = el.hasClass("toto");
        assertFalse(hasClass);

        attribs.put("class", "     ");
        hasClass = el.hasClass("toto");
        assertFalse(hasClass);

        attribs.put("class", "tototo");
        hasClass = el.hasClass("toto");
        assertFalse(hasClass);

        attribs.put("class", "raulpismuth  ");
        hasClass = el.hasClass("raulpismuth");
        assertTrue(hasClass);

        attribs.put("class", " abcd  raulpismuth efgh ");
        hasClass = el.hasClass("raulpismuth");
        assertTrue(hasClass);

        attribs.put("class", " abcd efgh raulpismuth");
        hasClass = el.hasClass("raulpismuth");
        assertTrue(hasClass);

        attribs.put("class", " abcd efgh raulpismuth ");
        hasClass = el.hasClass("raulpismuth");
        assertTrue(hasClass);
    }

    @Test
    public void hasClassUsesHtmlWhitespace() {
        // Verifies hasClass() uses the same HTML ASCII whitespace splitter as classNames().
        Element el = new Element("div");

        el.attr("class", "alpha\tbeta\n\rgamma\fdelta");
        assertTrue(el.hasClass("BETA"));
        assertTrue(el.hasClass("gamma"));
        assertTrue(el.hasClass("delta"));

        el.attr("class", "alpha\u000Bbeta gamma");
        assertTrue(el.hasClass("alpha\u000Bbeta"));
        assertFalse(el.hasClass("beta"));
        assertTrue(el.hasClass("gamma"));

        el.attr("class", "alpha\u00A0beta gamma");
        assertTrue(el.hasClass("alpha\u00A0beta"));
        assertFalse(el.hasClass("beta"));
        assertTrue(el.hasClass("gamma"));
    }

    @Test
    public void testClassUpdates() {
        Document doc = Parser.parse("<div class='mellow yellow'></div>", "");
        Element div = (Element) doc.getElementsByTag("div").get(0);

        div.addClass("green");
        assertEquals("mellow yellow green", div.className());
        div.removeClass("red"); // noop
        div.removeClass("yellow");
        assertEquals("mellow green", div.className());
        div.toggleClass("green").toggleClass("red");
        assertEquals("mellow red", div.className());
    }

    @Test
    public void testOuterHtml() {
        Document doc = Parser.parse("<div title='Tags &amp;c.'><img src=foo.png><p><!-- comment -->Hello<p>there", "");
        assertEquals("<html><head></head><body><div title=\"Tags &amp;c.\"><img src=\"foo.png\"><p><!-- comment -->Hello</p><p>there</p></div></body></html>",
                TextUtil.stripNewlines(doc.outerHtml()));
    }

    @Test
    public void testInnerHtml() {
        Document doc = Parser.parse("<div>\n <p>Hello</p> </div>", "");
        assertEquals("<p>Hello</p>", doc.getElementsByTag("div").get(0).html());
    }

    @Test
    public void testHtmlAppendableWritesInnerAndOuterHtml() {
        Element span = new Element("span");
        span.appendElement("b").text("One");

        StringBuilder inner = new StringBuilder("Before ");
        assertSame(inner, span.html(inner));
        assertEquals("Before <b>One</b>", inner.toString());

        StringBuilder outer = new StringBuilder("Before ");
        assertSame(outer, span.outerHtml(outer));
        assertEquals("Before <span><b>One</b></span>", outer.toString());
    }

    @Test
    public void testFormatNoTrailingSpace() {
        String html = "<html>\n <head></head>\n <body>\n  a\n  <div>\n  </div>\n </body>\n</html>";
        Document doc = Parser.parse(html, "");
        assertEquals("<html>\n <head></head>\n <body>\n  a\n  <div></div>\n </body>\n</html>", doc.html());
    }

    @Test
    public void testFormatOutline() {
        Document doc = Parser.parse("<title>Format test</title><div><p>Hello <span>jsoup <span>users</span></span></p><p>Good.</p></div>", "");
        doc.outputSettings().outline(true);
        assertEquals("<html>\n <head>\n  <title>Format test</title>\n </head>\n <body>\n  <div>\n   <p>\n    Hello\n    <span>\n     jsoup\n     <span>users</span>\n    </span>\n   </p>\n   <p>Good.</p>\n  </div>\n </body>\n</html>", doc.html());
    }

    @Test
    public void testSetIndent() {
        Document doc = Parser.parse("<div><p>Hello\nthere</p></div>", "");
        doc.outputSettings().indentAmount(0);
        assertEquals("<html>\n<head></head>\n<body>\n<div>\n<p>Hello there</p>\n</div>\n</body>\n</html>", doc.html());
    }

    @Test
    public void testIndentLevel() {
        StringBuilder divs = new StringBuilder();
        for (int i = 0; i < 40; i++) {
            divs.append("<div>");
        }
        divs.append("Foo");
        Document doc = Parser.parse(divs.toString(), "");
        Document.OutputSettings settings = doc.outputSettings();

        int defaultMax = 30;
        assertEquals(defaultMax, settings.maxPaddingWidth());
        String html = doc.html();
        assertTrue(html.contains("\n" + StringUtil.padding(defaultMax, -1) + "<div>Foo</div>\n"));

        settings.maxPaddingWidth(32);
        assertEquals(32, settings.maxPaddingWidth());
        html = doc.html();
        assertTrue(html.contains("\n" + StringUtil.padding(32, -1) + "<div>Foo</div>\n"));

        settings.maxPaddingWidth(-1);
        assertEquals(-1, settings.maxPaddingWidth());
        html = doc.html();
        assertTrue(html.contains("\n" + StringUtil.padding(41, -1) + "<div>Foo</div>\n"));
    }

    @Test
    public void testNotPretty() {
        Document doc = Parser.parse("<div>   \n<p>Hello\n there\n</p></div>", "");
        doc.outputSettings().prettyPrint(false);
        assertEquals("<html><head></head><body><div>   \n<p>Hello\n there\n</p></div></body></html>", doc.html());

        Element div = doc.getElementsByTag("div").get(0);
        assertEquals("   \n<p>Hello\n there\n</p>", div.html());
    }

    @Test
    public void testNotPrettyWithEnDashBody() {
        String html = "<div><span>1:15</span>&ndash;<span>2:15</span>&nbsp;p.m.</div>";
        Document document = Parser.parse(html, "");
        document.outputSettings().prettyPrint(false);

        assertEquals("<div><span>1:15</span>–<span>2:15</span>&nbsp;p.m.</div>", document.body().html());
    }

    @Test
    public void testPrettyWithEnDashBody() {
        String html = "<div><span>1:15</span>&ndash;<span>2:15</span>&nbsp;p.m.</div>";
        Document document = Parser.parse(html, "");

        assertEquals("<div>\n <span>1:15</span>–<span>2:15</span>&nbsp;p.m.\n</div>", document.body().html());
    }

    @Test
    public void testPrettyAndOutlineWithEnDashBody() {
        String html = "<div><span>1:15</span>&ndash;<span>2:15</span>&nbsp;p.m.</div>";
        Document document = Parser.parse(html, "");
        document.outputSettings().outline(true);

        assertEquals("<div>\n <span>1:15</span>\n –\n <span>2:15</span>\n &nbsp;p.m.\n</div>", document.body().html());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ins", "del"})
    public void testPrettyPrintsInlineEditsWithoutAddingWhitespace(String tagName) {
        String inlineHtml = String.format("before<%1$s>/</%1$s>after", tagName);
        assertRoundTripsBodyHtmlAndText(inlineHtml, inlineHtml, "before/after");

        String paragraphHtml = String.format("<p>%s</p>", inlineHtml);
        assertRoundTripsBodyHtmlAndText(paragraphHtml, paragraphHtml, "before/after");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ins", "del"})
    public void testPrettyPrintsBlockChildrenWithinEdits(String tagName) {
        String html = String.format("<div><%1$s><p>One</p><p>Two</p></%1$s></div>", tagName);
        String expectedHtml = String.format("<div>\n <%1$s>\n  <p>One</p>\n  <p>Two</p>\n </%1$s>\n</div>", tagName);
        assertRoundTripsBodyHtmlAndText(html, expectedHtml, "One Two");
    }

    @ParameterizedTest
    @ValueSource(strings = {"dialog", "search"})
    public void testPrettyPrintsBlockTagsWithinText(String tagName) {
        String html = String.format("<div>before<%1$s>text</%1$s>after</div>", tagName);
        String expectedHtml = String.format("<div>\n before\n <%1$s>text</%1$s>\n after\n</div>", tagName);
        assertRoundTripsBodyHtmlAndText(html, expectedHtml, "before text after");
    }

    @Test
    public void testPrettyPrintsBlockChildrenWithinAnchors() {
        String html = "<div><a href=\"/docs\"><div><p>Link text</p></div><div>More text</div></a></div>";
        String expectedHtml = "<div>\n <a href=\"/docs\">\n  <div>\n   <p>Link text</p>\n  </div>\n  <div>More text</div>\n </a>\n</div>";
        assertRoundTripsBodyHtmlAndText(html, expectedHtml, "Link text More text");
    }

    @ParameterizedTest
    @MethodSource("inlineParagraphCases")
    public void testPrettyPrintsInlineTagsInParagraphs(String html, String expectedText) {
        assertRoundTripsBodyHtmlAndText(html, html, expectedText);
    }

    private static Stream<Arguments> inlineParagraphCases() {
        return Stream.of(
                Arguments.of("<p>Read <a href=\"/docs\">the docs</a> now.</p>", "Read the docs now."),
                Arguments.of("<p>Current price: <s>$12.00</s> $9.99</p>", "Current price: $12.00 $9.99"),
                Arguments.of("<p>Press <button>Go</button> now.</p>", "Press Go now."),
                Arguments.of("<p>Listen <audio controls>fallback audio</audio> now.</p>", "Listen fallback audio now."),
                Arguments.of("<p>Watch <video controls>fallback video</video> now.</p>", "Watch fallback video now."),
                Arguments.of("<p>Draw <canvas>fallback canvas</canvas> now.</p>", "Draw fallback canvas now."),
                Arguments.of("<p>See <picture><img src=\"/img.png\"></picture> now.</p>", "See now."),
                Arguments.of("<p>Hello <slot>friend</slot>.</p>", "Hello friend.")
        );
    }

    @ParameterizedTest
    @MethodSource("textBoundaryCases")
    public void testTextSeparatesReadableBoundaryTags(String html, String expectedText, String expectedWholeText) {
        assertTextAndWholeText(html, expectedText, expectedWholeText);
    }

    private static Stream<Arguments> textBoundaryCases() {
        return Stream.of(
                Arguments.of("<p>Before<button>Go</button>after</p>", "Before Go after", "BeforeGoafter"),
                Arguments.of("<p>Cat<img src=cat>Dog<img src=dog></p>", "Cat Dog", "CatDog"),
                Arguments.of("<p>Cat<picture><img src=cat></picture>Dog</p>", "Cat Dog", "CatDog"),
                Arguments.of("<p>Listen<audio controls>fallback audio</audio>now</p>", "Listen fallback audio now", "Listenfallback audionow"),
                Arguments.of("<p>Watch<video controls>fallback video</video>now</p>", "Watch fallback video now", "Watchfallback videonow"),
                Arguments.of("<p>Draw<canvas>fallback canvas</canvas>now</p>", "Draw fallback canvas now", "Drawfallback canvasnow"),
                Arguments.of("<p>Chart<object>fallback object</object>now</p>", "Chart fallback object now", "Chartfallback objectnow"),
                Arguments.of("<p>Progress<progress value=\"30\" max=\"100\">30%</progress>now</p>", "Progress 30% now", "Progress30%now"),
                Arguments.of("<p>Meter<meter value=\"0.7\">70%</meter>now</p>", "Meter 70% now", "Meter70%now"),
                Arguments.of("<p>Choose<select><option>One</option><option>Two</option></select>now</p>", "Choose One Two now", "ChooseOneTwonow"),
                Arguments.of("<p>Edit<textarea>Hello</textarea>now</p>", "Edit Hello now", "EditHellonow"),
                Arguments.of("<p>Calc<output>42</output>now</p>", "Calc 42 now", "Calc42now")
        );
    }

    @Test
    public void testBoundaryTagsDoNotSynthesizeAttributeText() {
        assertTextAndWholeText("<p>Field<input value=\"Hello\">now</p>", "Field now", "Fieldnow");
        assertTextAndWholeText("<p>Image<img alt=\"Logo\">now</p>", "Image now", "Imagenow");
        assertTextAndWholeText("<p>Clip<iframe src=\"/clip\"></iframe>now</p>", "Clip now", "Clipnow");
    }

    @ParameterizedTest
    @MethodSource("inlineBlockWrapperCases")
    public void testTextSeparatesInlineWrapperWithBlockChildren(String html, String expectedText) {
        Document doc = Parser.parse(html, "");
        assertEquals(expectedText, doc.body().text());

        Document reparsed = Parser.parse(doc.body().html(), "");
        assertEquals(expectedText, reparsed.text());
    }

    private static Stream<Arguments> inlineBlockWrapperCases() {
        return Stream.of(
                Arguments.of("<div>Before<ins><p>One</p></ins>After</div>", "Before One After"),
                Arguments.of("<div>Before<del><p>One</p></del>After</div>", "Before One After"),
                Arguments.of("<div>Before<a href=\"/docs\"><div>One</div></a>After</div>", "Before One After")
        );
    }

    @Test
    public void testBasicFormats() {
        String html = "<span>0</span>.<div><span>1</span>-<span>2</span><p> <span>3</span>-<span>4</span><div> 5 </div>";
        Document doc = Parser.parse(html, "");
        assertEquals(
                "<span>0</span>.\n" +
                        "<div>\n" +
                        " <span>1</span>-<span>2</span>\n" +
                        " <p><span>3</span>-<span>4</span></p>\n" +
                        " <div>5</div>\n" +
                        "</div>", doc.body().html());
    }

    @Test
    public void testEmptyElementFormatHtml() {
        // don't put newlines into empty blocks
        Document doc = Parser.parse("<section><div></div></section>", "");
        assertEquals("<section>\n <div></div>\n</section>", doc.getElementsByTag("section").first().outerHtml());
    }

    @Test
    public void testNoIndentOnScriptAndStyle() {
        // don't newline+indent closing </script> and </style> tags
        Document doc = Parser.parse("<script>one\ntwo</script>\n<style>three\nfour</style>", "");
        assertEquals("<script>one\ntwo</script>\n<style>three\nfour</style>", doc.head().html());
    }

    @Test
    public void testContainerOutput() {
        Document doc = Parser.parse("<title>Hello there</title> <div><p>Hello</p><p>there</p></div> <div>Another</div>", "");
        assertEquals("<title>Hello there</title>", doc.getElementsByTag("title").first().outerHtml());
        assertEquals("<div>\n <p>Hello</p>\n <p>there</p>\n</div>", doc.getElementsByTag("div").first().outerHtml());
        assertEquals("<div>\n <p>Hello</p>\n <p>there</p>\n</div>\n<div>Another</div>", doc.getElementsByTag("body").first().html());
    }

    @Test
    public void testSetText() {
        String h = "<div id=1>Hello <p>there <b>now</b></p></div>";
        Document doc = Parser.parse(h, "");
        assertEquals("Hello there now", doc.text()); // need to sort out node whitespace
        assertEquals("there now", doc.getElementsByTag("p").get(0).text());

        Element div = doc.getElementById("1").text("Gone");
        assertEquals("Gone", div.text());
        assertEquals(0, doc.getElementsByTag("p").size());
    }

    @Test
    public void testAddNewElement() {
        Document doc = Parser.parse("<div id=1><p>Hello</p></div>", "");
        Element div = doc.getElementById("1");
        div.appendElement("p").text("there");
        div.appendElement("P").attr("CLASS", "second").text("now");
        // manually specifying tag and attributes should maintain case based on parser settings
        assertEquals("<html><head></head><body><div id=\"1\"><p>Hello</p><p>there</p><p class=\"second\">now</p></div></body></html>",
                TextUtil.stripNewlines(doc.html()));

        // check sibling index (with short circuit on reindexChildren):
        Elements ps = doc.getElementsByTag("p");
        for (int i = 0; i < ps.size(); i++) {
            assertEquals(i, ps.get(i).siblingIndex);
        }
    }

    @Test
    public void testAddBooleanAttribute() {
        Element div = new Element(Tag.valueOf("div"), "");

        div.attr("true", true);

        div.attr("false", "value");
        div.attr("false", false);

        assertTrue(div.hasAttr("true"));
        assertEquals("", div.attr("true"));

        List<Attribute> attributes = div.attributes().asList();
        assertEquals(1, attributes.size(), "There should be one attribute");
        assertFalse(div.hasAttr("false"));

        assertEquals("<div true></div>", div.outerHtml());
    }

    @Test
    public void testAppendRowToTable() {
        Document doc = Parser.parse("<table><tr><td>1</td></tr></table>", "");
        Element table = doc.getElementsByTag("tbody").first();
        table.append("<tr><td>2</td></tr>");

        assertEquals("<table><tbody><tr><td>1</td></tr><tr><td>2</td></tr></tbody></table>", TextUtil.stripNewlines(doc.body().html()));
    }

    @Test
    public void testPrependRowToTable() {
        Document doc = Parser.parse("<table><tr><td>1</td></tr></table>", "");
        Element table = doc.getElementsByTag("tbody").first();
        table.prepend("<tr><td>2</td></tr>");

        assertEquals("<table><tbody><tr><td>2</td></tr><tr><td>1</td></tr></tbody></table>", TextUtil.stripNewlines(doc.body().html()));

        // check sibling index (reindexChildren):
        Elements ps = doc.getElementsByTag("tr");
        for (int i = 0; i < ps.size(); i++) {
            assertEquals(i, ps.get(i).siblingIndex);
        }
    }

    @Test
    public void testPrependElement() {
        Document doc = Parser.parse("<div id=1><p>Hello</p></div>", "");
        Element div = doc.getElementById("1");
        div.prependElement("p").text("Before");
        assertEquals("Before", div.child(0).text());
        assertEquals("Hello", div.child(1).text());
    }

    @Test
    public void testAddNewText() {
        Document doc = Parser.parse("<div id=1><p>Hello</p></div>", "");
        Element div = doc.getElementById("1");
        div.appendText(" there & now >");
        assertEquals ("Hello there & now >", div.text());
        assertEquals("<p>Hello</p>there &amp; now &gt;", TextUtil.stripNewlines(div.html()));
    }

    @Test
    public void testEscapesSupplementaryTextForNonUtf() {
        Document doc = Document.createShell("");
        doc.outputSettings().charset(StandardCharsets.ISO_8859_1).prettyPrint(false);
        doc.body().appendElement("p").text(new String(Character.toChars(0x100A3)));

        assertEquals("<p>&#x100a3;</p>", doc.body().html());
    }

    @Test
    public void testPrependText() {
        Document doc = Parser.parse("<div id=1><p>Hello</p></div>", "");
        Element div = doc.getElementById("1");
        div.prependText("there & now > ");
        assertEquals("there & now > Hello", div.text());
        assertEquals("there &amp; now &gt;\n<p>Hello</p>", div.html());
    }

    @Test
    public void testThrowsOnAddNullText() {
        assertThrows(IllegalArgumentException.class, () -> {
            Document doc = Parser.parse("<div id=1><p>Hello</p></div>", "");
            Element div = doc.getElementById("1");
            div.appendText(null);
        });
    }

    @Test
    public void testThrowsOnPrependNullText() {
        assertThrows(IllegalArgumentException.class, () -> {
            Document doc = Parser.parse("<div id=1><p>Hello</p></div>", "");
            Element div = doc.getElementById("1");
            div.prependText(null);
        });
    }

    @Test
    public void testAddNewHtml() {
        Document doc = Parser.parse("<div id=1><p>Hello</p></div>", "");
        Element div = doc.getElementById("1");
        div.append("<p>there</p><p>now</p>");
        assertEquals("<p>Hello</p><p>there</p><p>now</p>", TextUtil.stripNewlines(div.html()));

        // check sibling index (no reindexChildren):
        Elements ps = doc.getElementsByTag("p");
        for (int i = 0; i < ps.size(); i++) {
            assertEquals(i, ps.get(i).siblingIndex);
        }
    }

    @Test
    public void testPrependNewHtml() {
        Document doc = Parser.parse("<div id=1><p>Hello</p></div>", "");
        Element div = doc.getElementById("1");
        div.prepend("<p>there</p><p>now</p>");
        assertEquals("<p>there</p><p>now</p><p>Hello</p>", TextUtil.stripNewlines(div.html()));

        // check sibling index (reindexChildren):
        Elements ps = doc.getElementsByTag("p");
        for (int i = 0; i < ps.size(); i++) {
            assertEquals(i, ps.get(i).siblingIndex);
        }
    }

    @Test
    public void testPrependNodes() {
        Document doc = Parser.parse("<div id=1><p>Hello</p></div>", "");
        Element p = doc.getElementsByTag("p").first();
        p.prepend("Text <!-- comment --> ");
        assertEquals("Text <!-- comment --> Hello", TextUtil.stripNewlines(p.html()));
    }

    @Test
    public void testAppendNodes() {
        Document doc = Parser.parse("<div id=1><p>Hello</p></div>", "");
        Element p = doc.getElementsByTag("p").first();
        p.append(" Text <!-- comment -->");
        assertEquals("Hello Text <!-- comment -->", TextUtil.stripNewlines(p.html()));
    }

    @Test
    public void testSetHtml() {
        Document doc = Parser.parse("<div id=1><p>Hello</p></div>", "");
        Element div = doc.getElementById("1");
        div.html("<p>there</p><p>now</p>");
        assertEquals("<p>there</p><p>now</p>", TextUtil.stripNewlines(div.html()));
    }

    @Test
    public void testSetHtmlTitle() {
        Document doc = Parser.parse("<html><head id=2><title id=1></title></head></html>", "");

        Element title = doc.getElementById("1");
        title.html("good");
        assertEquals("good", title.html());
        title.html("<i>bad</i>");
        assertEquals("&lt;i&gt;bad&lt;/i&gt;", title.html());

        Element head = doc.getElementById("2");
        head.html("<title><i>bad</i></title>");
        assertEquals("<title>&lt;i&gt;bad&lt;/i&gt;</title>", head.html());
    }

    @Test
    public void testWrap() {
        Document doc = Parser.parse("<div><p>Hello</p><p>There</p></div>", "");
        Element p = doc.getElementsByTag("p").first();
        p.wrap("<div class='head'></div>");
        assertEquals("<div><div class=\"head\"><p>Hello</p></div><p>There</p></div>", TextUtil.stripNewlines(doc.body().html()));

        Element ret = p.wrap("<div><div class=foo></div><p>What?</p></div>");
        assertEquals("<div><div class=\"head\"><div><div class=\"foo\"><p>Hello</p></div><p>What?</p></div></div><p>There</p></div>",
                TextUtil.stripNewlines(doc.body().html()));

        assertEquals(ret, p);
    }

    @Test
    public void testWrapNoop() {
        Document doc = Parser.parse("<div><p>Hello</p></div>", "");
        Node p = doc.getElementsByTag("p").first();
        Node wrapped = p.wrap("Some junk");
        assertSame(p, wrapped);
        assertEquals("<div><p>Hello</p></div>", TextUtil.stripNewlines(doc.body().html()));
        // should be a NOOP
    }

    @Test
    public void testWrapOnOrphan() {
        Element orphan = new Element("span").text("Hello!");
        assertFalse(orphan.hasParent());
        Element wrapped = orphan.wrap("<div></div> There!");
        assertSame(orphan, wrapped);
        assertTrue(orphan.hasParent()); // should now be in the DIV
        assertNotNull(orphan.parent());
        assertEquals("div", orphan.parent().tagName());
        assertEquals("<div>\n <span>Hello!</span>\n</div>", orphan.parent().outerHtml());
    }

    @Test
    public void testWrapArtificialStructure() {
        // div normally couldn't get into a p, but explicitly want to wrap
        Document doc = Parser.parse("<p>Hello <i>there</i> now.", "");
        Element i = doc.getElementsByTag("i").first();
        i.wrap("<div id=id1></div> quite");
        assertEquals("div", i.parent().tagName());
        assertEquals("<p>Hello\n <div id=\"id1\">\n  <i>there</i>\n </div>\n quite now.</p>",(doc.body().html()));
        // gives us a TextNode seq of "quite" and " now"; make sure not to collapse to "quitenow" when pretty print.
    }

    @Test
    public void testBefore() {
        Document doc = Parser.parse("<div><p>Hello</p><p>There</p></div>", "");
        Element p1 = doc.getElementsByTag("p").first();
        p1.before("<div>one</div><div>two</div>");
        assertEquals("<div><div>one</div><div>two</div><p>Hello</p><p>There</p></div>", TextUtil.stripNewlines(doc.body().html()));

        doc.getElementsByTag("p").last().before("<p>Three</p><!-- four -->");
        assertEquals("<div><div>one</div><div>two</div><p>Hello</p><p>Three</p><!-- four --><p>There</p></div>", TextUtil.stripNewlines(doc.body().html()));
    }

    @Test
    public void testAfter() {
        Document doc = Parser.parse("<div><p>Hello</p><p>There</p></div>", "");
        Element p1 = doc.getElementsByTag("p").first();
        p1.after("<div>one</div><div>two</div>");
        assertEquals("<div><p>Hello</p><div>one</div><div>two</div><p>There</p></div>", TextUtil.stripNewlines(doc.body().html()));

        doc.getElementsByTag("p").last().after("<p>Three</p><!-- four -->");
        assertEquals("<div><p>Hello</p><div>one</div><div>two</div><p>There</p><p>Three</p><!-- four --></div>", TextUtil.stripNewlines(doc.body().html()));
    }

    @Test
    public void testWrapWithRemainder() {
        Document doc = Parser.parse("<div><p>Hello</p></div>", "");
        Element p = doc.getElementsByTag("p").first();
        p.wrap("<div class='head'></div><p>There!</p>");
        assertEquals("<div><div class=\"head\"><p>Hello</p></div><p>There!</p></div>", TextUtil.stripNewlines(doc.body().html()));
    }

    @Test
    public void testWrapWithSimpleRemainder() {
        Document doc = Parser.parse("<p>Hello", "");
        Element p = doc.getElementsByTag("p").first();
        Element body = p.parent();
        assertNotNull(body);
        assertEquals("body", body.tagName());

        p.wrap("<div></div> There");
        Element div = p.parent();
        assertNotNull(div);
        assertEquals("div", div.tagName());
        assertSame(div, p.parent());
        assertSame(body, div.parent());

        assertEquals("<div><p>Hello</p></div>There", TextUtil.stripNewlines(doc.body().html()));
    }

    @Test
    public void testHasText() {
        Document doc = Parser.parse("<div><p>Hello</p><p></p></div>", "");
        Element div = doc.getElementsByTag("div").first();
        Elements ps = doc.getElementsByTag("p");

        assertTrue(div.hasText());
        assertTrue(ps.first().hasText());
        assertFalse(ps.last().hasText());
    }

    @Test
    public void parentlessToString() {
        Document doc = Parser.parse("<img src='foo'>", "");
        Element img = doc.getElementsByTag("img").first();
        assertEquals("<img src=\"foo\">", img.toString());

        img.remove(); // lost its parent
        assertEquals("<img src=\"foo\">", img.toString());
    }

    @Test
    public void orphanDivToString() {
        Element orphan = new Element("div").id("foo").text("Hello");
        assertEquals("<div id=\"foo\">Hello</div>", orphan.toString());
    }

    @Test
    public void testClone() {
        Document doc = Parser.parse("<div><p>One<p><span>Two</div>", "");

        Element p = doc.getElementsByTag("p").get(1);
        Element clone = p.clone();

        assertNotNull(clone.parentNode); // should be a cloned document just containing this clone
        assertEquals(1, clone.parentNode.childNodeSize());
        assertSame(clone.ownerDocument(), clone.parentNode);

        assertEquals(0, clone.siblingIndex);
        assertEquals(1, p.siblingIndex);
        assertNotNull(p.parent());

        clone.append("<span>Three");
        assertEquals("<p><span>Two</span><span>Three</span></p>", TextUtil.stripNewlines(clone.outerHtml()));
        assertEquals("<div><p>One</p><p><span>Two</span></p></div>", TextUtil.stripNewlines(doc.body().html())); // not modified

        doc.body().appendChild(clone); // adopt
        assertNotNull(clone.parent());
        assertEquals("<div><p>One</p><p><span>Two</span></p></div><p><span>Two</span><span>Three</span></p>", TextUtil.stripNewlines(doc.body().html()));
    }

    @Test
    public void testClonesClassnames() {
        Document doc = Parser.parse("<div class='one two'></div>", "");
        Element div = doc.getElementsByTag("div").first();
        Set<String> classes = div.classNames();
        assertEquals(2, classes.size());
        assertTrue(classes.contains("one"));
        assertTrue(classes.contains("two"));

        Element copy = div.clone();
        Set<String> copyClasses = copy.classNames();
        assertEquals(2, copyClasses.size());
        assertTrue(copyClasses.contains("one"));
        assertTrue(copyClasses.contains("two"));
        copyClasses.add("three");
        copyClasses.remove("one");

        assertTrue(classes.contains("one"));
        assertFalse(classes.contains("three"));
        assertFalse(copyClasses.contains("one"));
        assertTrue(copyClasses.contains("three"));

        assertEquals("", div.html());
        assertEquals("", copy.html());
    }

    @Test
    public void testShallowClone() {
        String base = "http://example.com/";
        Document doc = Parser.parse("<div id=1 class=one><p id=2 class=two>One", base);
        Element d = doc.getElementsByTag("div").first();
        Element p = doc.getElementsByTag("p").first();
        TextNode t = p.textNodes().get(0);

        Element d2 = d.shallowClone();
        Element p2 = p.shallowClone();
        TextNode t2 = (TextNode) t.shallowClone();

        assertEquals(1, d.childNodeSize());
        assertEquals(0, d2.childNodeSize());

        assertEquals(1, p.childNodeSize());
        assertEquals(0, p2.childNodeSize());

        assertEquals("", p2.text());
        assertEquals("One", t2.text());

        assertEquals("two", p2.className());
        p2.removeClass("two");
        assertEquals("two", p.className());

        d2.append("<p id=3>Three");
        assertEquals(1, d2.childNodeSize());
        assertEquals("Three", d2.text());
        assertEquals("One", d.text());
        assertEquals(base, d2.baseUri());
    }

    @Test
    public void testCloneRetainsParser() {
        Document htmlDoc = Parser.htmlParser().parse("<div><script></script></div>", "");
        Document xmlDoc = Parser.xmlParser().parse("<div><script></script></div>", "");

        Element hEl = htmlDoc.getElementsByTag("script").first();
        Element hEl2 = hEl.clone();
        assertNotSame(hEl, hEl2);
        assertNotSame(hEl.ownerDocument(), hEl2.ownerDocument());
        assertSame(hEl.ownerDocument().parser(), hEl2.ownerDocument().parser());

        Document doc2 = htmlDoc.clone();
        assertNotSame(htmlDoc, doc2);
        assertSame(htmlDoc.parser(), doc2.parser());

        hEl2.append("<foo></foo>"); // we are inside a script, should be parsed as data
        assertEquals("<foo></foo>", hEl2.data());

        Element xEl = xmlDoc.getElementsByTag("script").first();
        Element xEl2 = xEl.clone();
        xEl2.append("<foo></foo>"); // in XML, script doesn't mean anything, and so will be parsed as xml
        assertEquals("<script><foo></foo></script>", xEl2.outerHtml());
    }

    @Test
    public void testTagNameSet() {
        Document doc = Parser.parse("<div><i>Hello</i>", "");
        doc.getElementsByTag("i").first().tagName("em");
        assertEquals(0, doc.getElementsByTag("i").size());
        assertEquals(1, doc.getElementsByTag("em").size());
        assertEquals("<em>Hello</em>", doc.getElementsByTag("div").first().html());
    }

    @Test
    public void testSetTag() {
        Document doc = Parser.parse("<div><em>Hello</em></div>", "");
        Element el = doc.getElementsByTag("em").first();
        el.tag(new Tag("I", NamespaceHtml));
        assertEquals("<I>Hello</I>", el.outerHtml()); // case-sensitive path
    }

    @Test
    public void testHtmlContainsOuter() {
        Document doc = Parser.parse("<title>Check</title> <div>Hello there</div>", "");
        doc.outputSettings().indentAmount(0);
        assertTrue(doc.html().contains(doc.getElementsByTag("title").outerHtml()));
        assertTrue(doc.html().contains(doc.getElementsByTag("div").outerHtml()));
    }

    @Test
    public void testGetTextNodes() {
        Document doc = Parser.parse("<p>One <span>Two</span> Three <br> Four</p>", "");
        List<TextNode> textNodes = doc.getElementsByTag("p").first().textNodes();

        assertEquals(3, textNodes.size());
        assertEquals("One ", textNodes.get(0).text());
        assertEquals(" Three ", textNodes.get(1).text());
        assertEquals(" Four", textNodes.get(2).text());

        assertEquals(0, doc.getElementsByTag("br").first().textNodes().size());
    }

    @Test
    public void testManipulateTextNodes() {
        Document doc = Parser.parse("<p>One <span>Two</span> Three <br> Four</p>", "");
        Element p = doc.getElementsByTag("p").first();
        List<TextNode> textNodes = p.textNodes();

        textNodes.get(1).text(" three-more ");
        textNodes.get(2).splitText(3).text("-ur");

        assertEquals("One Two three-more Fo-ur", p.text());
        assertEquals("One three-more Fo-ur", p.ownText());
        assertEquals(4, p.textNodes().size()); // grew because of split
    }

    @Test
    public void testElementIsNotASiblingOfItself() {
        Document doc = Parser.parse("<div><p>One<p>Two<p>Three</div>", "");
        Element p2 = doc.getElementsByTag("p").get(1);

        assertEquals("Two", p2.text());
        Elements els = p2.siblingElements();
        assertEquals(2, els.size());
        assertEquals("<p>One</p>", els.get(0).outerHtml());
        assertEquals("<p>Three</p>", els.get(1).outerHtml());
    }

    @Test
    public void testChildThrowsIndexOutOfBoundsOnMissing() {
        Document doc = Parser.parse("<div><p>One</p><p>Two</p></div>", "");
        Element div = doc.getElementsByTag("div").first();

        assertEquals(2, div.children().size());
        assertEquals("One", div.child(0).text());

        try {
            div.child(3);
            fail("Should throw index out of bounds");
        } catch (IndexOutOfBoundsException e) {
        }
    }

    @Test
    public void testMoveByAppend() {
        // test for https://github.com/jhy/jsoup/issues/239
        // can empty an element and append its children to another element
        Document doc = Parser.parse("<div id=1>Text <p>One</p> Text <p>Two</p></div><div id=2></div>", "");
        Element div1 = doc.getElementsByTag("div").get(0);
        Element div2 = doc.getElementsByTag("div").get(1);

        assertEquals(4, div1.childNodeSize());
        List<Node> children = div1.childNodes();
        assertEquals(4, children.size());

        div2.insertChildren(0, children);

        assertEquals(4, children.size()); // children is NOT backed by div1.childNodes but a wrapper, so should still be 4 (but re-parented)
        assertEquals(0, div1.childNodeSize());
        assertEquals(4, div2.childNodeSize());
        assertEquals("<div id=\"1\"></div>\n<div id=\"2\">\n Text\n <p>One</p>\n Text\n <p>Two</p>\n</div>", doc.body().html());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 3})
    public void testIndexedInsertionPreservesValidSiblingIndexes(int index) {
        Element parent = new Element("div");
        parent.appendElement("p");
        parent.appendElement("p");
        parent.appendElement("p");
        assertTrue(parent.hasValidChildren());
        Node text = new TextNode("text");
        Element span = new Element("span");

        parent.insertChildren(index, text, span);

        assertTrue(parent.hasValidChildren());
        assertSame(text, parent.childNode(index));
        assertSame(span, parent.childNode(index + 1));
        assertStoredSiblingIndexes(parent);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void testRepeatedInsertionBeforeTablePreservesValidSiblingIndexes(boolean followingSibling) {
        Element parent = new Element("div");
        Element prefix = parent.appendElement("p");
        Element table = parent.appendElement("table");
        Element tail = followingSibling ? parent.appendElement("p") : null;

        for (int i = 0; i < 32; i++) {
            Element input = new Element("input");
            table.before(input);

            // check stored indexes before navigation could repair them
            assertTrue(parent.hasValidChildren());
            assertSame(prefix, parent.childNode(0));
            assertEquals(i + 1, input.siblingIndex);
            assertEquals(i + 2, table.siblingIndex);
            assertSame(input, table.previousSibling());
            assertSame(tail, table.nextSibling());
            assertStoredSiblingIndexes(parent);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void testBulkChildTransferPreservesDestinationIndexValidity(boolean invalidDestination) {
        Element source = new Element("div").appendText("text");
        source.appendElement("span");
        List<Node> children = source.childNodes();
        Element destination = new Element("div");
        Element first = destination.appendElement("p");
        destination.appendElement("p");
        destination.appendElement("p");
        if (invalidDestination) first.remove();

        destination.insertChildren(1, children);

        assertEquals(0, source.childNodeSize());
        assertEquals(!invalidDestination, destination.hasValidChildren());
        assertSame(children.get(0), destination.childNode(1));
        assertSame(children.get(1), destination.childNode(2));
        if (invalidDestination) {
            assertEquals(0, destination.childNode(0).siblingIndex());
            assertTrue(destination.hasValidChildren());
        }
        assertStoredSiblingIndexes(destination);
    }

    @Test
    public void testIndexedInsertionLeavesExistingInvalidIndexesForRepair() {
        Element parent = new Element("div");
        Element first = parent.appendElement("p");
        Element second = parent.appendElement("p");
        Element last = parent.appendElement("p");
        first.remove();
        Element input = new Element("input");

        parent.insertChildren(1, input);

        assertFalse(parent.hasValidChildren());
        assertSame(second, parent.childNode(0));
        assertSame(input, parent.childNode(1));
        assertSame(last, parent.childNode(2));
        assertEquals(0, second.siblingIndex());
        assertTrue(parent.hasValidChildren());
        assertStoredSiblingIndexes(parent);
    }

    @Test
    public void testIndexedSiblingMoveLeavesIndexesForRepair() {
        Element parent = new Element("div");
        Element first = parent.appendElement("p");
        Element second = parent.appendElement("p");
        Element third = parent.appendElement("p");
        Element last = parent.appendElement("p");

        parent.insertChildren(1, third);

        // detaching the incoming sibling invalidates indexes before insertion
        assertFalse(parent.hasValidChildren());
        assertSame(first, parent.childNode(0));
        assertSame(third, parent.childNode(1));
        assertSame(second, parent.childNode(2));
        assertSame(last, parent.childNode(3));
        assertEquals(1, third.siblingIndex());
        assertTrue(parent.hasValidChildren());
        assertStoredSiblingIndexes(parent);
    }

    @Test
    public void testInsertChildrenArgumentValidation() {
        Document doc = Parser.parse("<div id=1>Text <p>One</p> Text <p>Two</p></div><div id=2></div>", "");
        Element div1 = doc.getElementsByTag("div").get(0);
        Element div2 = doc.getElementsByTag("div").get(1);
        List<Node> children = div1.childNodes();

        try {
            div2.insertChildren(6, children);
            fail();
        } catch (IllegalArgumentException e) {
        }

        try {
            div2.insertChildren(-5, children);
            fail();
        } catch (IllegalArgumentException e) {
        }

        try {
            div2.insertChildren(0, (Collection<? extends Node>) null);
            fail();
        } catch (IllegalArgumentException e) {
        }
    }

    @Test
    public void testInsertChildrenAtPosition() {
        Document doc = Parser.parse("<div id=1>Text1 <p>One</p> Text2 <p>Two</p></div><div id=2>Text3 <p>Three</p></div>", "");
        Element div1 = doc.getElementsByTag("div").get(0);
        Elements p1s = div1.getElementsByTag("p");
        Element div2 = doc.getElementsByTag("div").get(1);

        assertEquals(2, div2.childNodeSize());
        div2.insertChildren(-1, p1s);
        assertEquals(2, div1.childNodeSize()); // moved two out
        assertEquals(4, div2.childNodeSize());
        assertEquals(3, p1s.get(1).siblingIndex()); // should be last

        List<Node> els = new ArrayList<>();
        Element el1 = new Element(Tag.valueOf("span"), "").text("Span1");
        Element el2 = new Element(Tag.valueOf("span"), "").text("Span2");
        TextNode tn1 = new TextNode("Text4");
        els.add(el1);
        els.add(el2);
        els.add(tn1);

        assertNull(el1.parent());
        div2.insertChildren(-2, els);
        assertEquals(div2, el1.parent());
        assertEquals(7, div2.childNodeSize());
        assertEquals(3, el1.siblingIndex());
        assertEquals(4, el2.siblingIndex());
        assertEquals(5, tn1.siblingIndex());
    }

    @Test
    public void testInsertChildrenAsCopy() {
        Document doc = Parser.parse("<div id=1>Text <p>One</p> Text <p>Two</p></div><div id=2></div>", "");
        Element div1 = doc.getElementsByTag("div").get(0);
        Element div2 = doc.getElementsByTag("div").get(1);
        Elements ps = doc.getElementsByTag("p").clone();
        ps.first().text("One cloned");
        div2.insertChildren(-1, ps);

        assertEquals(4, div1.childNodeSize()); // not moved -- cloned
        assertEquals(2, div2.childNodeSize());
        assertEquals(
                "<div id=\"1\">\n Text\n <p>One</p>\n Text\n <p>Two</p>\n</div>\n<div id=\"2\">\n <p>One cloned</p>\n <p>Two</p>\n</div>",
                doc.body().html()
        );
    }

    @Test
    public void testClassNames() {
        Document doc = Parser.parse("<div class=\"c1 c2\">C</div>", "");
        Element div = doc.getElementsByTag("div").get(0);

        assertEquals("c1 c2", div.className());

        final Set<String> set1 = div.classNames();
        final Object[] arr1 = set1.toArray();
        assertEquals(2, arr1.length);
        assertEquals("c1", arr1[0]);
        assertEquals("c2", arr1[1]);

        // Changes to the set should not be reflected in the Elements getters
        set1.add("c3");
        assertEquals(2, div.classNames().size());
        assertEquals("c1 c2", div.className());

        // Update the class names to a fresh set
        final Set<String> newSet = new LinkedHashSet<>(3);
        newSet.addAll(set1);
        newSet.add("c3");

        div.classNames(newSet);

        assertEquals("c1 c2 c3", div.className());

        final Set<String> set2 = div.classNames();
        final Object[] arr2 = set2.toArray();
        assertEquals(3, arr2.length);
        assertEquals("c1", arr2[0]);
        assertEquals("c2", arr2[1]);
        assertEquals("c3", arr2[2]);
    }
}
