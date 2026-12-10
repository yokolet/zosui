package zosui.nodes;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import zosui.helper.Html5Util;
import zosui.helper.TextUtil;
import zosui.helper.ValidationException;
import zosui.internal.StringUtil;
import zosui.parser.ParseSettings;
import zosui.parser.Parser;
import zosui.parser.Tag;
import zosui.select.Elements;
import zosui.select.NodeFilter;
import zosui.select.NodeVisitor;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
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
     * Checks classNames() output order for a single raw class attribute value.
     */
    private static void assertClassNames(String classAttr, String... expected) {
        Element div = new Element("div");
        if (classAttr != null)
            div.attr("class", classAttr);
        assertArrayEquals(expected, div.classNames().toArray());
    }

    /**
     * Checks classList() output order for a single raw class attribute value.
     */
    private static void assertClassList(String classAttr, String... expected) {
        Element div = new Element("div");
        if (classAttr != null)
            div.attr("class", classAttr);
        assertArrayEquals(expected, div.classList().toArray());
    }

    private static void validateScriptContents(String src, Element el) {
        assertEquals("", el.text()); // it's not text
        assertEquals("", el.ownText());
        assertEquals("", el.wholeText());
        assertEquals(src, el.html());
        assertEquals(src, el.data());
    }

    private static void validateXmlScriptContents(Element el) {
        assertEquals("var foo = 5 < 2; var bar = 1 && 2;", el.text());
        assertEquals("var foo = 5 < 2; var bar = 1 && 2;", el.ownText());
        assertEquals("var foo = 5 < 2;\nvar bar = 1 && 2;", el.wholeText());
        assertEquals("var foo = 5 &lt; 2;\nvar bar = 1 &amp;&amp; 2;", el.html());
        assertEquals("", el.data());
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
        String html = "<p>Hello<p>There.</p> \n <p>Here <b>is</b> \n s<b>om</b>e text.";
        Document doc = Parser.parse(html, "");
        String text = doc.text();
        assertEquals("Hello There. Here is some text.", text);
    }

    @Test
    public void testKeepsPreText() {
        String html = "<p>Hello \n \n there.</p> <div><pre>  What's \n\n  that?</pre>";
        Document doc = Parser.parse(html, "");
        assertEquals("Hello there.   What's \n\n  that?", doc.text());
    }

    @Test
    public void testKeepsPreTextInCode() {
        String html = "<pre><code>code\n\ncode</code></pre>";
        Document doc = Parser.parse(html, "");
        assertEquals("code\n\ncode", doc.text());
        assertEquals("<pre><code>code\n\ncode</code></pre>", doc.body().html());
    }

    @Test
    public void testKeepsPreTextAtDepth() {
        String html = "<pre><code><span><b>code\n\ncode</b></span></code></pre>";
        Document doc = Parser.parse(html, "");
        assertEquals("code\n\ncode", doc.text());
        assertEquals("<pre><code><span><b>code\n\ncode</b></span></code></pre>", doc.body().html());
    }

    @Test
    public void testNotWrapBlocksInPre() {
        String html = "<pre><span><foo><div>TEST\n TEST</div></foo></span></pre>";
        Document doc = Parser.parse(html, "");
        assertEquals("TEST\n TEST", doc.wholeText());
        assertEquals(html, doc.body().html());
    }

    @Test
    public void testBrHasSpace() {
        String html = "<p>Hello<br>there</p>";
        Document doc = Parser.parse(html, "");
        assertEquals("Hello there", doc.text());
        assertEquals("Hello there", doc.getElementsByTag("p").first().ownText());

        html = "<p>Hello <br> there</p>";
        doc = Parser.parse(html, "");
        assertEquals("Hello there", doc.text());
    }

    @Test
    public void testBrHasSpaceCaseSensitive() {
        String html = "<p>Hello<br>there<BR>now</p>";
        Parser parser = Parser.htmlParser().settings(ParseSettings.preserveCase);
        Document doc = parser.parse(html, "");
        assertEquals("Hello there now", doc.text());
        assertEquals("Hello there now", doc.getElementsByTag("p").first().ownText());

        html = "<p>Hello <br> there <BR> now</p>";
        doc = Parser.parse(html, "");
        assertEquals("Hello there now", doc.text());
    }

    @Test
    public void testTextHasSpacesAfterBlock() {
        String html = "<div>One</div><div>Two</div><span>Three</span><p>Fou<i>r</i></p>";
        Document doc = Parser.parse(html, "");
        String text = doc.text();
        String wholeText = doc.wholeText();

        assertEquals("One Two Three Four", text);
        assertEquals("OneTwoThreeFour", wholeText);

        html = "<span>One</span><span>Two</span>";
        doc = Parser.parse(html, "");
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
        assertEquals("1", ((Element) nodeList.item(0)).id());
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
    public void testHasClassUsesHtmlWhitespace() {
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
        String html = "<div id=1>Hello <p>there <b>now</b></p></div>";
        Document doc = Parser.parse(html, "");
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
        assertEquals("Hello there & now >", div.text());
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
        assertEquals("<p>Hello\n <div id=\"id1\">\n  <i>there</i>\n </div>\n quite now.</p>", (doc.body().html()));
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
    public void testParentlessToString() {
        Document doc = Parser.parse("<img src='foo'>", "");
        Element img = doc.getElementsByTag("img").first();
        assertEquals("<img src=\"foo\">", img.toString());

        img.remove(); // lost its parent
        assertEquals("<img src=\"foo\">", img.toString());
    }

    @Test
    public void testOrphanDivToString() {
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

    @Test
    public void testClassNamesHandlesRoughWhitespaceAndDuplicates() {
        // Verifies classNames() uses HTML ASCII whitespace while handling rough class attributes.
        assertClassNames(null);
        assertClassNames("");
        assertClassNames(" \t\n\r\f ");
        assertClassNames("alpha", "alpha");
        assertClassNames("  alpha  ", "alpha");
        assertClassNames("alpha beta gamma", "alpha", "beta", "gamma");
        assertClassNames("alpha  beta    gamma", "alpha", "beta", "gamma");
        assertClassNames("alpha\tbeta\n\rgamma", "alpha", "beta", "gamma");
        assertClassNames("alpha\r\nbeta\r\n\r\ngamma", "alpha", "beta", "gamma");
        assertClassNames("alpha\fbeta\f\f gamma", "alpha", "beta", "gamma");
        assertClassNames("alpha\u000Bbeta gamma", "alpha\u000Bbeta", "gamma");
        assertClassNames("alpha beta alpha gamma beta", "alpha", "beta", "gamma");
        assertClassNames("alpha\u00A0beta gamma", "alpha\u00A0beta", "gamma");
    }

    @Test
    public void testClassListReturnsRawTokens() {
        // Verifies classList() uses HTML ASCII whitespace while preserving duplicate tokens.
        assertClassList(null);
        assertClassList("");
        assertClassList(" \t\n\r\f ");
        assertClassList("alpha", "alpha");
        assertClassList("  alpha  ", "alpha");
        assertClassList("alpha beta gamma", "alpha", "beta", "gamma");
        assertClassList("alpha  beta    gamma", "alpha", "beta", "gamma");
        assertClassList("alpha\tbeta\n\rgamma", "alpha", "beta", "gamma");
        assertClassList("alpha\r\nbeta\r\n\r\ngamma", "alpha", "beta", "gamma");
        assertClassList("alpha\fbeta\f\f gamma", "alpha", "beta", "gamma");
        assertClassList("alpha\u000Bbeta gamma", "alpha\u000Bbeta", "gamma");
        assertClassList("alpha beta alpha gamma beta", "alpha", "beta", "alpha", "gamma", "beta");
        assertClassList("alpha\u00A0beta gamma", "alpha\u00A0beta", "gamma");
    }

    @Test
    public void testClassListIsImmutable() {
        // Checks classList() returns immutable snapshots for empty, single, and multi-token results.
        Element empty = new Element("div");
        Element single = new Element("div").attr("class", "alpha");
        Element multiple = new Element("div").attr("class", "alpha beta");

        assertThrows(UnsupportedOperationException.class, () -> empty.classList().add("gamma"));
        assertThrows(UnsupportedOperationException.class, () -> single.classList().add("gamma"));
        assertThrows(UnsupportedOperationException.class, () -> multiple.classList().add("gamma"));
    }

    @Test
    public void testHashAndEqualsAndValue() {
        String html = "<div id=1><p class=one>One</p><p class=one>One</p><p class=one>Two</p><p class=two>One</p></div>" +
                "<div id=2><p class=one>One</p><p class=one>One</p><p class=one>Two</p><p class=two>One</p></div>";
        Document doc = Parser.parse(html, "");
        Elements els = doc.getElementsByTag("p");

        assertEquals(8, els.size());
        Element e0 = els.get(0);
        Element e1 = els.get(1);
        Element e2 = els.get(2);
        Element e3 = els.get(3);
        Element e4 = els.get(4);
        Element e5 = els.get(5);
        Element e6 = els.get(6);
        Element e7 = els.get(7);

        assertTrue(e0.hasSameValue(e1));
        assertTrue(e0.hasSameValue(e4));
        assertTrue(e0.hasSameValue(e5));
        assertNotEquals(e0, e2);
        assertFalse(e0.hasSameValue(e2));
        assertFalse(e0.hasSameValue(e3));
        assertFalse(e0.hasSameValue(e6));
        assertFalse(e0.hasSameValue(e7));

        assertEquals(e0.hashCode(), e0.hashCode());
        assertNotEquals(e0.hashCode(), (e2.hashCode()));
        assertNotEquals(e0.hashCode(), (e3).hashCode());
        assertNotEquals(e0.hashCode(), (e6).hashCode());
        assertNotEquals(e0.hashCode(), (e7).hashCode());
    }

    @Test
    public void testRelativeUrls() {
        String html = "<body><a href='./one.html'>One</a> <a href='two.html'>two</a> <a href='../three.html'>Three</a> <a href='//example2.com/four/'>Four</a> <a href='https://example2.com/five/'>Five</a> <a>Six</a> <a href=''>Seven</a>";
        Document doc = Parser.parse(html, "http://example.com/bar/");
        Elements els = doc.getElementsByTag("a");

        assertEquals("http://example.com/bar/one.html", els.get(0).absUrl("href"));
        assertEquals("http://example.com/bar/two.html", els.get(1).absUrl("href"));
        assertEquals("http://example.com/three.html", els.get(2).absUrl("href"));
        assertEquals("http://example2.com/four/", els.get(3).absUrl("href"));
        assertEquals("https://example2.com/five/", els.get(4).absUrl("href"));
        assertEquals("", els.get(5).absUrl("href"));
        assertEquals("http://example.com/bar/", els.get(6).absUrl("href"));
    }

    @Test
    public void testRelativeIdnUrls() {
        String idn = "https://www.测试.测试/";
        String idnFoo = idn + "foo.html?bar";

        Document doc = Parser.parse("<a href=''>One</a><a href='/bar.html?qux'>Two</a>", idnFoo);
        Elements els = doc.getElementsByTag("a");
        Element one = els.get(0);
        Element two = els.get(1);
        String hrefOne = one.absUrl("href");
        String hrefTwo = two.absUrl("href");
        assertEquals(idnFoo, hrefOne);
        assertEquals("https://www.测试.测试/bar.html?qux", hrefTwo);
    }

    @Test
    public void testAppendMustCorrectlyMoveChildrenInsideOneParentElement() {
        Document doc = new Document("");
        Element body = doc.appendElement("body");
        body.appendElement("div1");
        body.appendElement("div2");
        final Element div3 = body.appendElement("div3");
        div3.text("Check");
        final Element div4 = body.appendElement("div4");

        ArrayList<Element> toMove = new ArrayList<>();
        toMove.add(div3);
        toMove.add(div4);

        body.insertChildren(0, toMove);

        String result = doc.toString().replaceAll("\\s+", "");
        assertEquals("<body><div3>Check</div3><div4></div4><div1></div1><div2></div2></body>", result);
    }

    @Test
    public void testChainedRemoveAttributes() {
        String html = "<a one two three four>Text</a>";
        Document doc = Parser.parse(html, "");
        Element a = doc.getElementsByTag("a").first();
        a
                .removeAttr("zero")
                .removeAttr("one")
                .removeAttr("two")
                .removeAttr("three")
                .removeAttr("four")
                .removeAttr("five");
        assertEquals("<a>Text</a>", a.outerHtml());
    }

    @Test
    public void testLoopedRemoveAttributes() {
        String html = "<a one two three four>Text</a><p foo>Two</p>";
        Document doc = Parser.parse(html, "");
        for (Element el : doc.getAllElements()) {
            el.clearAttributes();
        }

        assertEquals("<a>Text</a>\n<p>Two</p>", doc.body().html());
    }

    @Test
    public void testChildrenElements() {
        String html = "<div><p><a>One</a></p><p><a>Two</a></p>Three</div><span>Four</span><foo></foo><img>";
        Document doc = Parser.parse(html, "");
        Element div = doc.getElementsByTag("div").first();
        Element p = doc.getElementsByTag("p").first();
        Element span = doc.getElementsByTag("span").first();
        Element foo = doc.getElementsByTag("foo").first();
        Element img = doc.getElementsByTag("img").first();

        Elements docChildren = div.children();
        assertEquals(2, docChildren.size());
        assertEquals("<p><a>One</a></p>", docChildren.get(0).outerHtml());
        assertEquals("<p><a>Two</a></p>", docChildren.get(1).outerHtml());
        assertEquals(3, div.childNodes().size());
        assertEquals("Three", div.childNodes().get(2).outerHtml());

        assertEquals(1, p.children().size());
        assertEquals("One", p.children().text());

        assertEquals(0, span.children().size());
        assertEquals(1, span.childNodes().size());
        assertEquals("Four", span.childNodes().get(0).outerHtml());

        assertEquals(0, foo.children().size());
        assertEquals(0, foo.childNodes().size());
        assertEquals(0, img.children().size());
        assertEquals(0, img.childNodes().size());
    }

    @Test
    public void testShadowElementsAreUpdated() {
        String html = "<div><p><a>One</a></p><p><a>Two</a></p>Three</div><span>Four</span><foo></foo><img>";
        Document doc = Parser.parse(html, "");
        Element div = doc.getElementsByTag("div").first();
        Elements els = div.children();
        List<Node> nodes = div.childNodes();

        assertEquals(2, els.size()); // the two Ps
        assertEquals(3, nodes.size()); // the "Three" textnode

        Element p3 = new Element("p").text("P3");
        Element p4 = new Element("p").text("P4");
        div.insertChildren(1, p3);
        div.insertChildren(3, p4);
        Elements els2 = div.children();

        // first els should not have changed
        assertEquals(2, els.size());
        assertEquals(4, els2.size());

        assertEquals("<p><a>One</a></p>\n" +
                "<p>P3</p>\n" +
                "<p><a>Two</a></p>\n" +
                "<p>P4</p>\nThree", div.html());
        assertEquals("P3", els2.get(1).text());
        assertEquals("P4", els2.get(3).text());

        p3.after("<span>Another</span");

        Elements els3 = div.children();
        assertEquals(5, els3.size());
        assertEquals("span", els3.get(2).tagName());
        assertEquals("Another", els3.get(2).text());

        assertEquals("<p><a>One</a></p>\n" +
                "<p>P3</p>\n" +
                "<span>Another</span>\n" +
                "<p><a>Two</a></p>\n" +
                "<p>P4</p>\n" +
                "Three", div.html());
    }

    @Test
    public void testShadowChildrenOnClone() {
        String html = "<ul>" +
                "<li><h2>initial1</h2></li>" +
                "</ul>";
        Document origDoc = Parser.parseBodyFragment(html, "");
        origDoc.body().children().first();
        Document cloneDoc = origDoc.clone();

        Element ulEl = cloneDoc.body().getElementsByTag("ul").first();

        for (int i = 0; i < ulEl.children().size(); i++)
            ulEl.child(i).children();

        int growthSize = 3;
        Element liEl = ulEl.firstElementChild();
        assertNotNull(liEl);
        while (ulEl.children().size() < growthSize)
            ulEl.appendChild(liEl.clone());

        Elements listItems = ulEl.children();
        for (int i = 0; i < listItems.size(); i++) {
            Element item = listItems.get(i);
            Element h2 = item.child(0);
            h2.text("other text " + i);
        }

        assertFalse(ulEl.text().contains("initial"));
        assertEquals("other text 0 other text 1 other text 2", ulEl.text());
    }

    @Test
    public void testClassNamesAndAttributeNameIsCaseInsensitive() {
        String html = "<p Class='SomeText AnotherText'>One</p>";
        Document doc = Parser.parse(html, "");
        Element p = doc.getElementsByTag("p").first();
        assertEquals("SomeText AnotherText", p.className());
        assertTrue(p.classNames().contains("SomeText"));
        assertTrue(p.classNames().contains("AnotherText"));
        assertTrue(p.hasClass("SomeText"));
        assertTrue(p.hasClass("sometext"));
        assertTrue(p.hasClass("AnotherText"));
        assertTrue(p.hasClass("anothertext"));

        // doc.select(".SomeText").first();
        Element p1 = Html5Util.selectFirstElement(doc, "//*[contains(@class, 'SomeText')]");
        // doc.select(".sometext").first();
        Element p2 = Html5Util.selectFirstElement(doc,
                "//*[translate(@class, 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz') = 'sometext']");
        // doc.select("[class=SomeText AnotherText]").first();
        Element p3 = Html5Util.selectFirstElement(doc, "//*[@class = 'SomeText AnotherText']");

        assertEquals("One", p1.text());
        assertEquals(p1, p2);
        assertEquals(p1, p3);
    }

    @Test
    public void testAppendTo() {
        String parentHtml = "<div class='a'></div>";
        String childHtml = "<div class='b'></div><p>Two</p>";

        Document parentDoc = Parser.parse(parentHtml, "");
        Element parent = parentDoc.body();
        Document childDoc = Parser.parse(childHtml, "");

        Element div = childDoc.getElementsByTag("div").first();
        Element p = childDoc.getElementsByTag("p").first();
        Element appendTo1 = div.appendTo(parent);
        assertEquals(div, appendTo1);

        Element appendTo2 = p.appendTo(div);
        assertEquals(p, appendTo2);

        assertEquals("<div class=\"a\"></div>\n<div class=\"b\">\n <p>Two</p>\n</div>", parentDoc.body().html());
        assertEquals("", childDoc.body().html()); // got moved out
    }

    @Test
    public void testNormalizesNbspInText() {
        String escaped = "You can't always get what you&nbsp;want.";
        String withNbsp = "You can't always get what you want."; // there is an nbsp char in there
        Document doc = Parser.parse("<p>" + escaped, "");
        Element p = doc.getElementsByTag("p").first();
        assertEquals("You can't always get what you want.", p.text()); // text is normalized

        assertEquals("<p>" + escaped + "</p>", p.outerHtml()); // html / whole text keeps &nbsp;
        assertEquals(withNbsp, p.textNodes().get(0).getWholeText());
        assertEquals(160, withNbsp.charAt(29));
    }

    @Test
    public void testNormalizesInvisiblesInText() {
        String escaped = "This&shy;is&#x200b;one&shy;long&shy;word";
        String decoded = "This\u00ADis\u200Bone\u00ADlong\u00ADword"; // browser would not display those soft hyphens / other chars, so we don't want them in the text

        Document doc = Parser.parse("<p>" + escaped, "");
        Element p = doc.getElementsByTag("p").first();
        doc.outputSettings().charset("ascii"); // so that the outer html is easier to see with escaped invisibles
        assertEquals("Thisisonelongword", p.text()); // text is normalized
        assertEquals("<p>" + escaped + "</p>", p.outerHtml()); // html / whole text keeps &shy etc;
        assertEquals(decoded, p.textNodes().get(0).getWholeText());
    }

    @Test
    public void testNextElementSiblingAfterClone() {
        String html = "<!DOCTYPE html><html lang=\"en\"><head></head><body><div>Initial element</div></body></html>";
        String expectedText = "New element";
        String cloneExpect = "New element in clone";

        Document original = Parser.parse(html, "");
        Document clone = original.clone();

        Element originalElement = original.body().child(0);
        originalElement.after("<div>" + expectedText + "</div>");
        Element originalNextElementSibling = originalElement.nextElementSibling();
        Element originalNextSibling = (Element) originalElement.nextSibling();
        assertEquals(expectedText, originalNextElementSibling.text());
        assertEquals(expectedText, originalNextSibling.text());

        Element cloneElement = clone.body().child(0);
        cloneElement.after("<div>" + cloneExpect + "</div>");
        Element cloneNextElementSibling = cloneElement.nextElementSibling();
        Element cloneNextSibling = (Element) cloneElement.nextSibling();
        assertEquals(cloneExpect, cloneNextElementSibling.text());
        assertEquals(cloneExpect, cloneNextSibling.text());
    }

    @Test
    public void testRemovingEmptyClassAttributeWhenLastClassRemoved() {
        Document doc = Parser.parse("<img class=\"one two\" />", "");
        Element img = doc.getElementsByTag("img").first();
        img.removeClass("one");
        img.removeClass("two");
        assertFalse(doc.body().html().contains("class=\"\""));
    }

    @Test
    public void testBooleanAttributeOutput() {
        Document doc = Parser.parse("<img src=foo noshade='' nohref async=async autofocus=false>", "");
        Element img = doc.getElementsByTag("img").first();

        assertEquals("<img src=\"foo\" noshade nohref async autofocus=\"false\">", img.outerHtml());
    }

    @Test
    public void textHasSpaceAfterBlockTags() {
        Document doc = Parser.parse("<div>One</div>Two", "");
        assertEquals("One Two", doc.text());
    }

    @Test
    public void textHasSpaceBetweenDivAndCenterTags() {
        Document doc = Parser.parse("<div>One</div><div>Two</div><center>Three</center><center>Four</center>", "");
        assertEquals("One Two Three Four", doc.text());
    }

    @Test
    public void testNextElementSiblings() {
        Document doc = Parser.parse("<ul id='ul'>" +
                "<li id='a'>a</li>" +
                "<li id='b'>b</li>" +
                "<li id='c'>c</li>" +
                "</ul> Not An Element but a node" +
                "<div id='div'>" +
                "<li id='d'>d</li>" +
                "</div>", "");

        Element element = doc.getElementById("a");
        Elements elementSiblings = element.nextElementSiblings();
        assertNotNull(elementSiblings);
        assertEquals(2, elementSiblings.size());
        assertEquals("b", elementSiblings.get(0).id());
        assertEquals("c", elementSiblings.get(1).id());

        Element element1 = doc.getElementById("b");
        List<Element> elementSiblings1 = element1.nextElementSiblings();
        assertNotNull(elementSiblings1);
        assertEquals(1, elementSiblings1.size());
        assertEquals("c", elementSiblings1.get(0).id());

        Element element2 = doc.getElementById("c");
        List<Element> elementSiblings2 = element2.nextElementSiblings();
        assertEquals(0, elementSiblings2.size());

        Element ul = doc.getElementById("ul");
        List<Element> elementSiblings3 = ul.nextElementSiblings();
        assertNotNull(elementSiblings3);
        assertEquals(1, elementSiblings3.size());
        assertEquals("div", elementSiblings3.get(0).id());

        Element div = doc.getElementById("div");
        List<Element> elementSiblings4 = div.nextElementSiblings();
        assertEquals(0, elementSiblings4.size());
    }

    @Test
    public void testPreviousElementSiblings() {
        Document doc = Parser.parse("<ul id='ul'>" +
                "<li id='a'>a</li>" +
                "<li id='b'>b</li>" +
                "<li id='c'>c</li>" +
                "</ul>" +
                "<div id='div'>" +
                "<li id='d'>d</li>" +
                "</div>", "");

        Element element = doc.getElementById("b");
        Elements elementSiblings = element.previousElementSiblings();
        assertNotNull(elementSiblings);
        assertEquals(1, elementSiblings.size());
        assertEquals("a", elementSiblings.get(0).id());

        Element element1 = doc.getElementById("a");
        List<Element> elementSiblings1 = element1.previousElementSiblings();
        assertEquals(0, elementSiblings1.size());

        Element element2 = doc.getElementById("c");
        List<Element> elementSiblings2 = element2.previousElementSiblings();
        assertNotNull(elementSiblings2);
        assertEquals(2, elementSiblings2.size());
        assertEquals("b", elementSiblings2.get(0).id());
        assertEquals("a", elementSiblings2.get(1).id());

        Element ul = doc.getElementById("ul");
        List<Element> elementSiblings3 = ul.previousElementSiblings();
        assertEquals(0, elementSiblings3.size());
    }

    @Test
    public void testClearAttributes() {
        Element el = new Element("a").attr("href", "http://example.com").text("Hello");
        assertEquals("<a href=\"http://example.com\">Hello</a>", el.outerHtml());
        Element el2 = el.clearAttributes(); // really just force testing the return type is Element
        assertSame(el, el2);
        assertEquals("<a>Hello</a>", el2.outerHtml());
    }

    @Test
    public void testRemoveAttr() {
        Element el = new Element("a")
                .attr("href", "http://example.com")
                .attr("id", "1")
                .text("Hello");
        assertEquals("<a href=\"http://example.com\" id=\"1\">Hello</a>", el.outerHtml());
        Element el2 = el.removeAttr("href"); // really just force testing the return type is Element
        assertSame(el, el2);
        assertEquals("<a id=\"1\">Hello</a>", el2.outerHtml());
    }

    @Test
    public void testRoot() {
        Element el = new Element("a");
        el.append("<span>Hello</span>");
        assertEquals("<a><span>Hello</span></a>", el.outerHtml());
        Element span = el.getElementsByTag("span").first();
        assertNotNull(span);
        Element el2 = span.root();
        assertSame(el, el2);

        Document doc = Parser.parse("<div><p>One<p>Two<p>Three", "");
        Element div = doc.getElementsByTag("div").first();
        assertSame(doc, div.root());
        assertSame(doc, div.ownerDocument());
    }

    @Test
    public void testTraverse() {
        Document doc = Parser.parse("<div><p>One<p>Two<p>Three", "");
        Element div = doc.getElementsByTag("div").first();
        assertNotNull(div);
        final AtomicInteger counter = new AtomicInteger(0);

        Element div2 = div.traverse(new NodeVisitor() {

            @Override
            public void head(Node node, int depth) {
                counter.incrementAndGet();
            }

            @Override
            public void tail(Node node, int depth) {

            }
        });

        assertEquals(7, counter.get());
        assertEquals(div2, div);
    }

    @Test
    public void testFilterCallReturnsElement() {
        // doesn't actually test the filter so much as the return type for Element. See node.nodeFilter for an actual test
        Document doc = Parser.parse("<div><p>One<p>Two<p>Three", "");
        Element div = doc.getElementsByTag("div").first();
        assertNotNull(div);
        Element div2 = div.filter(new NodeFilter() {
            @Override
            public FilterResult head(Node node, int depth) {
                return FilterResult.CONTINUE;
            }

            @Override
            public FilterResult tail(Node node, int depth) {
                return FilterResult.CONTINUE;
            }
        });

        assertSame(div, div2);
    }

    @Test
    void testForEach() {
        Document doc = Parser.parse("<div><p>Hello</p></div><div>There</div><div id=1>Gone<p></div>", "");
        doc.forEach(el -> {
            if (el.id().equals("1"))
                el.remove();
            else if (el.text().equals("There")) {
                el.text("There Now");
                el.append("<p>Another</p>");
            }
        });
        assertEquals("<div><p>Hello</p></div><div>There Now<p>Another</p></div>", TextUtil.stripNewlines(doc.body().html()));
    }

    @Test
    public void testDoesntDeleteZWJWhenNormalizingText() {
        String text = "\uD83D\uDC69\u200D\uD83D\uDCBB\uD83E\uDD26\uD83C\uDFFB\u200D\u2642\uFE0F";

        Document doc = Parser.parse("<p>" + text + "</p><div>One&zwj;Two</div>", "");
        Element p = doc.getElementsByTag("p").first();
        Element d = doc.getElementsByTag("div").first();

        assertEquals(12, p.text().length());
        assertEquals(text, p.text());
        assertEquals(7, d.text().length());
        assertEquals("One\u200DTwo", d.text());
        Element found = Html5Util.selectFirstElement(doc, "//div[contains(text(), 'One\u200DTwo')]");
        assertTrue(found.hasSameValue(d));
    }

    @Test
    public void testReparentSeparateNodes() {
        String html = "<div><p>One<p>Two";
        Document doc = Parser.parse(html, "");
        Element new1 = new Element("p").text("Three");
        Element new2 = new Element("p").text("Four");

        doc.body().insertChildren(-1, new1, new2);
        assertEquals("<div><p>One</p><p>Two</p></div><p>Three</p><p>Four</p>", TextUtil.stripNewlines(doc.body().html()));

        // note that these get moved from the above - as not copied
        doc.body().insertChildren(0, new1, new2);
        assertEquals("<p>Three</p><p>Four</p><div><p>One</p><p>Two</p></div>", TextUtil.stripNewlines(doc.body().html()));

        doc.body().insertChildren(0, new2.clone(), new1.clone());
        assertEquals("<p>Four</p><p>Three</p><p>Three</p><p>Four</p><div><p>One</p><p>Two</p></div>", TextUtil.stripNewlines(doc.body().html()));

        // shifted to end
        doc.body().appendChild(new1);
        assertEquals("<p>Four</p><p>Three</p><p>Four</p><div><p>One</p><p>Two</p></div><p>Three</p>", TextUtil.stripNewlines(doc.body().html()));
    }

    @Test
    public void testNotActuallyAReparent() {
        // prep
        String html = "<div>";
        Document doc = Parser.parse(html, "");
        Element div = doc.getElementsByTag("div").first();
        Element new1 = new Element("p").text("One");
        Element new2 = new Element("p").text("Two");
        div.addChildren(new1, new2);

        assertEquals("<div><p>One</p><p>Two</p></div>", TextUtil.stripNewlines(div.outerHtml()));

        // and the issue setup:
        Element new3 = new Element("p").text("Three");
        Element wrap = new Element("nav");
        wrap.addChildren(0, new1, new3);

        assertEquals("<nav><p>One</p><p>Three</p></nav>", TextUtil.stripNewlines(wrap.outerHtml()));
        div.addChildren(wrap);
        // now should be that One moved into wrap, leaving Two in div.

        assertEquals("<div><p>Two</p><nav><p>One</p><p>Three</p></nav></div>", TextUtil.stripNewlines(div.outerHtml()));
    }

    @Test
    public void testChildSizeWithMixedContent() {
        Document doc = Parser.parse("<table><tbody>\n<tr>\n<td>15:00</td>\n<td>sport</td>\n</tr>\n</tbody></table>", "");
        Element row = Html5Util.selectFirstElement(doc, "//table/tbody/tr");
        assertEquals(2, row.childrenSize());
        assertEquals(5, row.childNodeSize());
    }

    @Test
    public void testIsBlock() {
        String html = "<div><p><span>Hello</span>";
        Document doc = Parser.parse(html, "");
        assertTrue(doc.getElementsByTag("div").first().isBlock());
        assertTrue(doc.getElementsByTag("p").first().isBlock());
        assertFalse(doc.getElementsByTag("span").first().isBlock());
    }

    @Test
    public void testScriptTextHtmlSetAsData() {
        String src = "var foo = 5 < 2;\nvar bar = 1 && 2;";
        String html = "<script>" + src + "</script>";
        Document doc = Parser.parse(html, "");
        Element el = doc.getElementsByTag("script").first();
        assertNotNull(el);

        validateScriptContents(src, el);

        src = "var foo = 4 < 2;\nvar bar > 1 && 2;";
        el.html(src);
        validateScriptContents(src, el);

        // special case for .text (in HTML; in XML will just be regular text)
        el.text(src);
        validateScriptContents(src, el);

        // XML, no special treatment, get escaped correctly
        Document xml = Parser.xmlParser().parseInput(html, "");
        Element xEl = xml.getElementsByTag("script").first();
        assertNotNull(xEl);
        src = "var foo = 5 < 2;\nvar bar = 1 && 2;";
        String escaped = "var foo = 5 &lt; 2;\nvar bar = 1 &amp;&amp; 2;";
        validateXmlScriptContents(xEl);
        xEl.text(src);
        validateXmlScriptContents(xEl);
        xEl.html(src);
        validateXmlScriptContents(xEl);

        assertEquals("<script>var foo = 4 < 2;\nvar bar > 1 && 2;</script>", el.outerHtml());
        assertEquals("<script>" + escaped + "</script>", xEl.outerHtml()); // escaped in xml as no special treatment
    }

    @Test
    public void testShallowCloneToString() {
        Document doc = Parser.parse("<p><i>Hello</i></p>", "");
        Element p = doc.getElementsByTag("p").first();
        Element i = doc.getElementsByTag("i").first();
        String pH = p.shallowClone().toString();
        String iH = i.shallowClone().toString();

        assertEquals("<p></p>", pH); // shallow, so no I
        assertEquals("<i></i>", iH);

        assertEquals(p.outerHtml(), p.toString());
        assertEquals(i.outerHtml(), i.toString());
    }

    @Test
    public void testStyleHtmlRoundTrips() {
        String styleContents = "foo < bar > qux {color:white;}";
        String html = "<head><style>" + styleContents + "</style></head>";
        Document doc = Parser.parse(html, "");

        Element head = doc.head();
        Element style = head.getElementsByTag("style").first();
        assertNotNull(style);
        assertEquals(styleContents, style.html());
        style.html(styleContents);
        assertEquals(styleContents, style.html());
        assertEquals("", style.text());
        style.text(styleContents); // pushes the HTML, not the Text
        assertEquals("", style.text());
        assertEquals(styleContents, style.html());
    }

    @Test
    public void testMoveChildren() {
        Document doc = Parser.parse("<div><p>One<p>Two<p>Three</div><div></div>", "");
        Elements divs = doc.getElementsByTag("div");
        Element a = divs.get(0);
        Element b = divs.get(1);

        b.insertChildren(-1, a.childNodes());

        assertEquals("<div></div>\n<div>\n <p>One</p>\n <p>Two</p>\n <p>Three</p>\n</div>",
                doc.body().html());
    }

    @Test
    public void testMoveChildrenToOuter() {
        Document doc = Parser.parse("<div><p>One<p>Two<p>Three</div><div></div>", "");
        Elements divs = doc.getElementsByTag("div");
        Element a = divs.get(0);
        Element b = doc.body();

        b.insertChildren(-1, a.childNodes());

        assertEquals("<div></div>\n<div></div>\n<p>One</p>\n<p>Two</p>\n<p>Three</p>",
                doc.body().html());
    }

    @Test
    public void testAppendChildren() {
        Document doc = Parser.parse("<div><p>One<p>Two<p>Three</div><div><p>Four</div>", "");
        Elements divs = doc.getElementsByTag("div");
        Element a = divs.get(0);
        Element b = divs.get(1);

        b.appendChildren(a.childNodes());

        assertEquals("<div></div>\n<div>\n <p>Four</p>\n <p>One</p>\n <p>Two</p>\n <p>Three</p>\n</div>",
                doc.body().html());
    }

    @Test
    public void testPrependChildren() {
        Document doc = Parser.parse("<div><p>One<p>Two<p>Three</div><div><p>Four</div>", "");
        Elements divs = doc.getElementsByTag("div");
        Element a = divs.get(0);
        Element b = divs.get(1);

        b.prependChildren(a.childNodes());

        assertEquals("<div></div>\n<div>\n <p>One</p>\n <p>Two</p>\n <p>Three</p>\n <p>Four</p>\n</div>",
                doc.body().html());

    }

    @Test
    public void testLoopMoveChildren() {
        Document doc = Parser.parse("<div><p>One<p>Two<p>Three</div><div><p>Four</div>", "");
        Elements divs = doc.getElementsByTag("div");
        Element a = divs.get(0);
        Element b = divs.get(1);

        Element outer = b.parent();
        assertNotNull(outer);
        for (Node node : a.childNodes()) {
            outer.appendChild(node);
        }

        assertEquals("<div></div>\n<div>\n <p>Four</p>\n</div>\n<p>One</p>\n<p>Two</p>\n<p>Three</p>",
                doc.body().html());
    }

    @Test
    public void testAccessorsDoNotVivifyAttribute() throws NoSuchFieldException, IllegalArgumentException {
        // internally, we don't want to create empty Attribute objects unless actually used for something
        Document doc = Parser.parse("<div><p><a href=foo>One</a>", "");
        Element div = doc.getElementsByTag("div").first();
        Element p = doc.getElementsByTag("p").first();
        Element a = doc.getElementsByTag("a").first();

        // should not create attributes
        assertEquals("", div.attr("href"));
        p.removeAttr("href");

        org.w3c.dom.NodeList hrefs = Html5Util.selectElements(doc, "//*[@href]"); // doc.select("[href]");
        assertEquals(1, hrefs.getLength());

        assertFalse(div.hasAttributes());
        assertFalse(p.hasAttributes());
        assertTrue(a.hasAttributes());
    }

    @Test
    public void testChildNodesAccessorDoesNotVivify() {
        Document doc = Parser.parse("<p></p>", "");
        Element p = doc.getElementsByTag("p").first();
        assertFalse(p.hasChildNodes());

        assertEquals(0, p.childNodeSize());
        assertEquals(0, p.childrenSize());

        List<Node> childNodes = p.childNodes();
        assertEquals(0, childNodes.size());

        Elements children = p.children();
        assertEquals(0, children.size());

        assertFalse(p.hasChildNodes());
    }

    @Test
    public void testEmptyDoesNotModifyAnEmptyNodeList() {
        Element p = new Element("p");
        p.empty();
        assertEquals(0, p.childNodes.modCount());
    }

    @Test
    public void testEmptyDoesNotModifyAnAllocatedEmptyNodeList() {
        Element p = new Element("p");
        p.appendElement("span");
        p.empty();
        p.empty();
        assertEquals(2, p.childNodes.modCount());
    }

    @Test
    public void testEmptyChildrenElementsIsModifiable() {
        // using unmodifiable empty in childElementList as short circuit, but people may be modifying Elements.
        Element p = new Element("p");
        Elements els = p.children();
        assertEquals(0, els.size());
        els.add(new Element("a"));
        assertEquals(1, els.size());
    }

    @Test
    public void testAttributeSizeDoesNotAutoVivify() {
        Document doc = Parser.parse("<p></p>", "");
        Element p = doc.getElementsByTag("p").first();
        assertNotNull(p);
        assertFalse(p.hasAttributes());
        assertEquals(0, p.attributesSize());
        assertFalse(p.hasAttributes());

        p.attr("foo", "bar");
        assertEquals(1, p.attributesSize());
        assertTrue(p.hasAttributes());

        p.removeAttr("foo");
        assertEquals(0, p.attributesSize());
    }

    @Test
    public void testClonedElementsHaveOwnerDocsAndIndependentSettings() {
        Document doc = Parser.parse("<div>Text</div><div>Two</div>", "");
        doc.outputSettings().prettyPrint(false);
        Element div = doc.getElementsByTag("div").first();
        assertNotNull(div);
        Node text = div.childNode(0);
        assertNotNull(text);

        Element divClone = div.clone();
        Document docClone = divClone.ownerDocument();
        assertNotNull(docClone);
        assertFalse(docClone.outputSettings().prettyPrint());
        assertNotSame(doc, docClone);
        assertSame(docClone, divClone.childNode(0).ownerDocument());
        // the cloned text has same owner doc as the cloned div

        doc.outputSettings().prettyPrint(true);
        assertTrue(doc.outputSettings().prettyPrint());
        assertFalse(docClone.outputSettings().prettyPrint());
        assertEquals(1, docClone.children().size()); // check did not get the second div as the owner's children
        assertEquals(divClone, docClone.child(0)); // note not the head or the body -- not normalized
    }

    @ParameterizedTest
    @MethodSource("testOutputSettings")
    public void testPrettySerializationRoundTrips(Document.OutputSettings settings) {
        Document doc = Parser.parse("<div>\nFoo\n<p>\nBar\nqux</p></div>\n<script>\n alert('Hello!');\n</script>", "");
        doc.outputSettings(settings);
        String html = doc.html();
        Document doc2 = Parser.parse(html, "");
        doc2.outputSettings(settings);
        String html2 = doc2.html();

        assertEquals(html, html2);
    }

    private static Stream<Document.OutputSettings> testOutputSettings() {
        return Stream.of(
                new Document.OutputSettings().prettyPrint(true).indentAmount(4),
                new Document.OutputSettings().prettyPrint(true).indentAmount(1),
                new Document.OutputSettings().prettyPrint(true).indentAmount(4).outline(true),
                new Document.OutputSettings().prettyPrint(false)
        );
    }

    @Test
    public void testPrettyPrintScriptsDoesNotGrowOnRepeat() {
        Document doc = Parser.parse("<div>\nFoo\n<p>\nBar\nqux</p></div>\n<script>\n alert('Hello!');\n</script>", "");
        Document.OutputSettings settings = doc.outputSettings();
        settings
                .prettyPrint(true)
                .outline(true)
                .indentAmount(4)
        ;

        String html = doc.html();
        Document doc2 = Parser.parse(html, "");
        doc2.outputSettings(settings);
        String html2 = doc2.html();
        assertEquals(html, html2);
    }

    @Test
    public void testElementBrText() {
        String html = "<p>Hello<br>World</p>";
        Document doc = Parser.parse(html, "");
        doc.outputSettings().prettyPrint(false); // otherwise html serializes as Hello<br>\n World.
        Element p = doc.getElementsByTag("p").first();
        assertNotNull(p);
        assertEquals(html, p.outerHtml());
        assertEquals("Hello World", p.text());
        assertEquals("Hello\nWorld", p.wholeText());
    }

    @Test
    public void testWrapTextAfterBr() {
        String html = "<p>Hello<br>there<br>now.</p>";
        Document doc = Parser.parse(html, "");
        assertEquals("<p>Hello\n <br>\n there\n <br>\n now.</p>", doc.body().html());
    }

    @Test
    public void testPrettyPrintBrInBlock() {
        String html = "<div><br> </div>";
        Document doc = Parser.parse(html, "");
        assertEquals("<div>\n <br>\n</div>", doc.body().html()); // not div\n br\n \n/div
    }

    @Test
    public void testPrettyPrintBrWhenNotFirstChild() {
        String html = "<div><p><br>Foo</p><br></div>";
        Document doc = Parser.parse(html, "");
        assertEquals("<div>\n <p>\n  <br>\n  Foo\n </p>\n <br>\n</div>", doc.body().html());
        // br gets wrapped
    }

    @Test
    public void testPreformatFlowsToChildTextNodes() {
        String html = "<div><pre>One\n<span>\nTwo</span>\n <span>  \nThree</span>\n <span>Four <span>Five</span>\n  Six\n</pre>";
        Document doc = Parser.parse(html, "");
        doc.outputSettings().indentAmount(2).prettyPrint(true);

        Element div = doc.getElementsByTag("div").first();
        assertNotNull(div);
        String actual = div.outerHtml();
        String expect = "<div>\n" +
                "  <pre>One\n" +
                "<span>\n" +
                "Two</span>\n" +
                " <span>  \n" +
                "Three</span>\n" +
                " <span>Four <span>Five</span>\n" +
                "  Six\n" +
                "</span></pre>\n" +
                "</div>";
        assertEquals(expect, actual);

        String expectText = "One\n" +
                "\n" +
                "Two\n" +
                "   \n" +
                "Three\n" +
                " Four Five\n" +
                "  Six\n";
        assertEquals(expectText, div.wholeText());

        String expectOwn = "One\n" +
                "\n" +
                " \n" +
                " ";
        assertEquals(expectOwn, div.child(0).wholeOwnText());
    }

    @Test
    public void testInlineInBlockShouldIndent() {
        // was inconsistent between <div>\n<span> and <div><span> - former would print inline, latter would wrap(!)
        String html = "<div>One <span>Hello</span><span>!</span></div><div>\n<span>There</span></div><div> <span>Now</span></div>";
        Document doc = Parser.parse(html, "");
        assertEquals(
                "<div>\n" +
                        " One <span>Hello</span><span>!</span>\n" +
                        "</div>\n" +
                        "<div>\n" +
                        " <span>There</span>\n" +
                        "</div>\n" +
                        "<div>\n" +
                        " <span>Now</span>\n" +
                        "</div>",
                doc.body().html());
    }

    @Test
    public void testSpanRunsMaintainSpace() {
        Document doc = Parser.parse("<p><span>One</span>\n<span>Two</span>\n<span>Three</span></p>", "");
        String text = "One Two Three";
        Element body = doc.body();
        assertEquals(text, body.text());

        Element p = doc.getElementsByTag("p").first();
        String html = p.html();
        p.html(html);
        assertEquals(text, body.text());

        assertEquals("<p><span>One</span> <span>Two</span> <span>Three</span></p>", body.html());
    }

    @Test
    public void testDoctypeIsPrettyPrinted() {
        // resolves underlying issue raised in https://github.com/jhy/jsoup/pull/1664
        Document doc1 = Parser.parse("<!--\nlicense\n-->\n \n<!doctype html>\n<html>", "");
        Document doc2 = Parser.parse("\n  <!doctype html><html>", "");
        Document doc3 = Parser.parse("<!doctype html>\n<html>", "");
        Document doc4 = Parser.parse("\n<!doctype html>\n<html>", "");
        Document doc5 = Parser.parse("\n<!--\n comment \n -->  <!doctype html>\n<html>", "");
        Document doc6 = Parser.parse("<!--\n comment \n -->  <!doctype html>\n<html>", "");

        assertEquals("<!--\nlicense\n-->\n<!doctype html>\n<html>\n <head></head>\n <body></body>\n</html>", doc1.html());
        doc1.outputSettings().prettyPrint(false);
        assertEquals("<!--\nlicense\n--><!doctype html>\n<html><head></head><body></body></html>", doc1.html());
        // note that the whitespace between the comment and the doctype is not retained, in Initial state

        assertEquals("<!doctype html>\n<html>\n <head></head>\n <body></body>\n</html>", doc2.html());
        assertEquals("<!doctype html>\n<html>\n <head></head>\n <body></body>\n</html>", doc3.html());
        assertEquals("<!doctype html>\n<html>\n <head></head>\n <body></body>\n</html>", doc4.html());
        assertEquals("<!--\n comment \n -->\n<!doctype html>\n<html>\n <head></head>\n <body></body>\n</html>", doc5.html());
        assertEquals("<!--\n comment \n -->\n<!doctype html>\n<html>\n <head></head>\n <body></body>\n</html>", doc6.html());
    }

    @Test
    public void testTextNodeInBlockIndent() {
        String html ="<div>\nmsg \n </div>\n<div>\nmsg \n </div><div><div>msg</div></div><div>msg<p>msg</p></div>";
        Document doc = Parser.parse(html, "");
        assertEquals(
                "<div>msg</div>\n<div>msg</div>\n<div>\n <div>msg</div>\n</div>\n<div>\n msg\n <p>msg</p>\n</div>",
                doc.body().html()
        );
    }

    @Test
    public void testStripTrailing() {
        String html = "<p> This <span>is </span>fine. </p>";
        Document doc = Parser.parse(html, "");
        assertEquals("<p>This <span>is </span>fine.</p>", doc.body().html());
    }

    @Test
    public void testElementIndentAndSpaceTrims() {
        String html = "<body><div> <p> One Two </p> <a>  Hello </a><p>\nSome text \n</p>\n </div>";
        Document doc = Parser.parse(html, "");
        assertEquals("<div>\n" +
                " <p>One Two</p>\n" +
                " <a> Hello </a>\n" +
                " <p>Some text</p>\n" +
                "</div>", doc.body().html());
    }

    @Test
    public void testDivAInlineable() {
        String html = "<body><div> <a>Text</a>";
        Document doc = Parser.parse(html, "");
        assertEquals("<div>\n" +
                " <a>Text</a>\n" +
                "</div>", doc.body().html());
    }

    @Test
    public void testNoDanglingSpaceAfterCustomElement() {
        String html = "<bar><p/>\n</bar>";
        Document doc = Parser.parse(html, "");
        assertEquals("<bar>\n <p></p>\n</bar>", doc.body().html());

        html = "<foo>\n  <bar /></foo>";
        doc = Parser.parse(html, "");
        assertEquals("<foo>\n <bar></bar>\n</foo>", doc.body().html());
    }

    @Test
    public void testSpanInBLockTrims() {
        String html = "<p>Lorem ipsum</p>\n<span>Thanks</span>";
        Document doc = Parser.parse(html, "");
        String outHtml = doc.body().html();
        assertEquals("<p>Lorem ipsum</p>\n<span>Thanks</span>", outHtml);
    }

    @Test
    public void testReplaceWithSelf() {
        Document doc = Parser.parse("<p>One<p>Two", "");
        Elements ps = doc.getElementsByTag("p");
        Element first = ps.first();

        assertNotNull(first);
        first.replaceWith(first);
        assertEquals(ps.get(1), first.nextSibling());
        assertEquals("<p>One</p>\n<p>Two</p>", first.parent().html());
    }

    @Test
    public void testInsertChildrenValidation() {
        Document doc = Parser.parse(reference, "");
        Element div = doc.getElementsByTag("div").first();
        Throwable ex = assertThrows(ValidationException.class, () -> div.insertChildren(20, new Element("div")));
        assertEquals("Insert position out of bounds.", ex.getMessage());
    }

    @Test
    public void testOrphanSiblings() {
        Element el = new Element("div");
        assertEquals(0, el.siblingElements().size());
        assertEquals(0, el.nextElementSiblings().size());
        assertEquals(0, el.previousElementSiblings().size());
        assertNull(el.nextElementSibling());
        assertNull(el.previousElementSibling());
    }

    @Test
    public void testDataInCdataNode() {
        Element el = new Element("div");
        CDataNode cdata = new CDataNode("Some CData");
        el.appendChild(cdata);
        assertEquals("Some CData", el.data());
    }

    @Test
    public void testOuterHtmlAppendable() {
        // tests not string builder flow
        Document doc = Parser.parse("<div>One</div>", "");
        StringBuffer buffer = new StringBuffer();
        doc.body().outerHtml(buffer);
        assertEquals("<body>\n <div>One</div>\n</body>", buffer.toString());
        StringBuilder builder = new StringBuilder();
        doc.body().outerHtml(builder);
        assertEquals("<body>\n <div>One</div>\n</body>", builder.toString());
    }

    @Test
    public void testRubyInline() {
        String html = "<ruby>T<rp>(</rp><rtc>!</rtc><rt>)</rt></ruby>";
        Document doc = Parser.parse(html, "");
        assertEquals(html, doc.body().html());
    }

    @Test
    public void testNestedFormatAsInlinePrintsAsBlock() {
        String html = "        <table>\n" +
                "            <tr>\n" +
                "                <td>\n" +
                "                    <p style=\"display:inline;\">A</p>\n" +
                "                    <p style=\"display:inline;\">B</p>\n" +
                "                </td>\n" +
                "            </tr>\n" +
                "        </table>";
        Document doc = Parser.parse(html, "");
        String out = doc.body().html();
        assertEquals("<table>\n" +
                " <tbody>\n" +
                "  <tr>\n" +
                "   <td>\n" +
                "    <p style=\"display:inline;\">A</p>\n" +
                "    <p style=\"display:inline;\">B</p>\n" +
                "   </td>\n" +
                "  </tr>\n" +
                " </tbody>\n" +
                "</table>", out);
    }

    @Test
    public void testDetachesEmptyChildren() {
        String html = "<div><p>One<p>Two</p>Three</div>";
        Document doc = Parser.parse(html, "");
        Element div = doc.getElementsByTag("div").first();
        assertEquals(3, div.childNodeSize());

        List<Node> childNodes = div.childNodes();

        div.empty();
        assertEquals(0, div.childNodeSize());
        assertEquals(3, childNodes.size()); // copied before removing
        for (Node childNode : childNodes) {
            assertNull(childNode.parentNode);
        }

        Element p = (Element) childNodes.get(0);
        assertEquals(p, p.childNode(0).parentNode()); // TextNode "One" still has parent p, as detachment is only on div element
    }

    @Test
    public void testEmptyAndAddPreviousChild() {
        String html = "<div><p>One<p>Two<p>Three</div>";
        Document doc = Parser.parse(html, "");
        Element div = doc.getElementsByTag("div").first();
        Element p = div.getElementsByTag("p").first();
        div
                .empty()
                .appendChild(p);

        assertEquals("<p>One</p>", div.html());
    }

    @Test
    public void testEmptyAndAddPreviousDescendant() {
        String html = "<header><div><p>One<p>Two<p>Three</div></header>";
        Document doc = Parser.parse(html, "");
        Element header = doc.getElementsByTag("header").first();
        Element p = header.getElementsByTag("p").first();
        header
                .empty()
                .appendChild(p);

        assertEquals("<p>One</p>", header.html());
    }

    @Test
    public void testXmlSyntaxSetsEscapeMode() {
        String html = "Foo&nbsp;&Succeeds;";
        Document doc = Parser.parse(html, "");
        doc.outputSettings().charset("ascii"); // so we can see the zws
        assertEquals("Foo&nbsp;&#x227b;", doc.body().html());

        doc.outputSettings().syntax(Document.OutputSettings.Syntax.xml);
        String out = doc.body().html();
        assertEquals("Foo&#xa0;&#x227b;", out);

        // can set back if desired
        doc.outputSettings().escapeMode(Entities.EscapeMode.extended);
        assertEquals("Foo&nbsp;&succ;", doc.body().html()); // succ is alias for Succeeds, and first hit in entities
    }

    @Test
    public void testAttribute() {
        String html = "<p CLASS='yes'>One</p>";
        Document doc = Parser.parse(html, "");
        Element p = doc.getElementsByTag("p").first();
        Attribute attr = p.attribute("class"); // HTML parse lower-cases names
        assertNotNull(attr);
        assertEquals("class", attr.getKey());
        assertEquals("yes", attr.getValue());
        assertFalse(attr.sourceRange().nameRange().start().isTracked()); // tracking disabled

        assertNull(p.attribute("CLASS")); // no such key

        attr.setKey("CLASS"); // set preserves input case
        attr.setValue("YES");

        assertEquals("<p CLASS=\"YES\">One</p>", p.outerHtml());
        assertEquals("CLASS=\"YES\"", attr.html());
    }

    @Test
    public void testHtmlToXmlNormalizes() {
        String in = "<p\u226F\u0322>One</p\u226F\u0322>";
        Document doc = Parser.parse(in, "");
        doc.outputSettings().prettyPrint(false);
        String html = doc.body().html();
        doc.outputSettings().syntax(Document.OutputSettings.Syntax.xml);
        String xml = doc.body().html();
        assertEquals("<p≯̢>One</p≯̢>", html);
        assertEquals("<p_>One</p_>", xml);
    }

    @Test
    public void testAsList() {
        Document doc = Parser.parse("<p id=1>One</p><p>Two</p><p>Three</p>", "");
        Elements els = doc.getElementsByTag("p");
        ArrayList<Element> list = els.asList();
        assertEquals(els.size(), list.size());

        // does not modify backing DOM
        list.remove(0);
        assertEquals(3, els.size());
        assertEquals(2, list.size());

        Element el = Html5Util.selectFirstElement(doc, "//*[@id='1']");  // doc.expectFirst("#1");
        assertSame(doc, el.ownerDocument());
    }

    @Test
    public void testDeselect() {
        Document doc = Parser.parse("<div><p>One</p><p>Two</p><p>Three</p></div>", "");
        Elements els = doc.getElementsByTag("p");
        Element parent = doc.getElementsByTag("div").first();

        Element removedByIndex = els.deselect(1);
        assertEquals("Two", removedByIndex.text());
        assertEquals(2, els.size());
        assertEquals(3, parent.childrenSize());

        Element toRemove = Html5Util.selectFirstElement(doc, "//p[contains(text(), 'Three')]");
        boolean removedByObject = els.deselect(toRemove);
        assertTrue(removedByObject);
        assertEquals(1, els.size());
        assertEquals(3, parent.childrenSize());
    }

    @Test
    public void testSetTextOnSvgScriptSetsDataNode() {
        // calling .text() on svg script will create a datanode, as defined in TagSet
        String html = "<svg><script></script></svg>";
        Document doc = Parser.parse(html, "");
        Element script = doc.getElementsByTag("script").first();
        script.text("a < b");
        assertEquals("<script>a < b</script>", script.outerHtml()); // not encoded
        assertEquals("a < b", script.data());
    }

    @Test
    public void testChildByIndex() {
        // uncached, cached paths
        Document doc = Parser.parse("<div>One <p>Two</p> Three <p>Four</p> Five <p>Six</p>", "");
        Element el = doc.getElementsByTag("div").first();

        // uncached
        Element p0 = el.child(0);
        Element p1 = el.child(1);
        Element p2 = el.child(2);
        assertNull(el.cachedChildren());

        assertEquals("Two", p0.text());
        assertEquals("Four", p1.text());
        assertEquals("Six", p2.text());

        // cached
        Elements children = el.children();
        assertNotNull(el.cachedChildren());
        assertSame(p0, el.child(0));
        assertSame(p1, el.child(1));
        assertSame(p2, el.child(2));
    }

    @Test
    public void testChildThrowsIndexOutOfBoundsWhenCachedChildrenIsNull() {
        Element el = Parser.parse("<div><p>One</p></div>", "").getElementsByTag("div").first();
        assertNull(el.cachedChildren());
        Exception exception = assertThrows(IndexOutOfBoundsException.class, () -> {
            el.child(5);
        });
        assertTrue(exception.getMessage().contains("No child at index: 5"));
    }

    @Test
    public void testChildrenSizeUncachedAndCached() {
        Element el = Parser.parse("<div>One <p>Two</p> Three <p>Four</p> Five <p>Six</p>", "").getElementsByTag("div").first();

        // uncached
        assertNull(el.cachedChildren());
        assertEquals(3, el.childrenSize());
        // gets cached. As we have to iter elements anyway, might as well make and cache the list, so later child(i) is fast.
        // supports for(i=0;i<el.childrenSize()){child=el.child(i)} case. (But better just to for el.children() ).
        assertNotNull(el.cachedChildren());

        el = Parser.parse("<div>One <p>Two</p> Three <p>Four</p> Five <p>Six</p> <b></b>", "").getElementsByTag("div").first();
        assertNull(el.cachedChildren());
        el.children();
        assertNotNull(el.cachedChildren());
        assertEquals(4, el.childrenSize());

        Element empty = el.getElementsByTag("b").first();
        assertEquals(0, empty.childrenSize());
        assertNull(empty.cachedChildren()); // 0 node fast path, does not create list
    }

    @Test
    public void testReplaceInvalidates() {
        String html = "<div>test</div>";
        Document doc = Parser.parseBodyFragment(html, "");
        Element div = doc.getElementsByTag("div").first();

        // Cached
        Elements divChildren = div.children(); // 0 child elements, 1 node
        int origCount = divChildren.size();

        // Modify child
        TextNode text = (TextNode) div.childNode(0);
        Element p = doc.createElement("p");
        text.replaceWith(p);
        p.appendChild(text);

        int reported = div.childrenSize(); // invalidated ^^
        long actualSize = div.childNodes().stream().filter(node -> node instanceof Element).count();

        assertEquals(0, origCount);
        assertEquals(1, actualSize);
        assertEquals(1, reported); // was 0 via cache
    }

    @Test
    public void testHtmlVoidPrintOmitsDomChildren() {
        Document doc = new Document("");
        doc.outputSettings().prettyPrint(false);
        Element span = new Element("span");
        Element br = new Element("br");
        br.appendElement("a").text("hidden");
        span.appendChild(br);
        span.appendElement("b").text("shown");
        doc.appendChild(span);

        assertEquals(1, br.childNodeSize());
        assertEquals("", br.html());
        assertEquals("<br>", br.outerHtml());
        assertEquals("<br><b>shown</b>", span.html());
        assertEquals("<span><br><b>shown</b></span>", span.outerHtml());

        doc.outputSettings().syntax(Document.OutputSettings.Syntax.xml);
        assertEquals("<a>hidden</a>", br.html());
        assertEquals("<br><a>hidden</a></br>", br.outerHtml());
        assertEquals("<span><br><a>hidden</a></br><b>shown</b></span>", span.outerHtml());
    }

    @Test
    public void testForeignElementWithVoidNameRetainsChildren() {
        Document doc = new Document("");
        doc.outputSettings().prettyPrint(false);
        Element foreignBr = new Element("br", Parser.NamespaceSvg);
        foreignBr.appendElement("a").text("kept");
        doc.appendChild(foreignBr);

        assertEquals("<a>kept</a>", foreignBr.html());
        assertEquals("<br><a>kept</a></br>", foreignBr.outerHtml());
    }
}
