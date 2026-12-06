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

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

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
}
