package zosui.nodes;

import org.junit.jupiter.api.Test;
import zosui.helper.TextUtil;
import zosui.helper.ValidationException;
import zosui.parser.Parser;
import zosui.parser.Tag;
import zosui.select.Elements;

import static org.junit.jupiter.api.Assertions.*;

public class NodeTest {
    @Test
    public void testHandlesBaseUri() {
        Tag tag = Tag.valueOf("a");
        Attributes attribs = new Attributes();
        attribs.put("relHref", "/foo");
        attribs.put("absHref", "http://bar/qux");

        Element noBase = new Element(tag, "", attribs);
        assertEquals("", noBase.absUrl("relHref")); // with no base, should NOT fallback to href attrib, whatever it is
        assertEquals("http://bar/qux", noBase.absUrl("absHref")); // no base but valid attrib, return attrib

        Element withBase = new Element(tag, "http://foo/", attribs);
        assertEquals("http://foo/foo", withBase.absUrl("relHref")); // construct abs from base + rel
        assertEquals("http://bar/qux", withBase.absUrl("absHref")); // href is abs, so returns that
        assertEquals("", withBase.absUrl("noval"));

        Element dodgyBase = new Element(tag, "wtf://no-such-protocol/", attribs);
        assertEquals("http://bar/qux", dodgyBase.absUrl("absHref")); // base fails, but href good, so get that
        assertEquals("", dodgyBase.absUrl("relHref")); // base fails, only rel href, so return nothing
    }

    @Test
    public void testSetBaseUriIsRecursive() {
        Document doc = Parser.parse("<div><p></p></div>", "");
        String baseUri = "https://jsoup.org";
        doc.setBaseUri(baseUri);

        assertEquals(baseUri, doc.baseUri());
        assertEquals(baseUri, doc.getElementsByTag("div").first().baseUri());
        assertEquals(baseUri, doc.getElementsByTag("p").first().baseUri());
    }

    @Test
    public void testHandlesAbsPrefix() {
        Document doc = Parser.parse("<a href=/foo>Hello</a>", "https://jsoup.org/");
        Element a = doc.getElementsByTag("a").first();
        assertEquals("/foo", a.attr("href"));
        assertEquals("https://jsoup.org/foo", a.attr("abs:href"));
        assertTrue(a.hasAttr("abs:href"));
    }

    @Test
    public void testHandlesAbsOnImage() {
        Document doc = Parser.parse("<p><img src=\"/rez/osi_logo.png\" /></p>", "https://jsoup.org/");
        Element img = doc.getElementsByTag("img").first();
        assertEquals("https://jsoup.org/rez/osi_logo.png", img.attr("abs:src"));
        assertEquals(img.absUrl("src"), img.attr("abs:src"));
    }

    @Test
    public void testHandlesAbsPrefixOnHasAttr() {
        // 1: no abs url; 2: has abs url
        Document doc = Parser.parse("<a id=1 href='/foo'>One</a> <a id=2 href='https://jsoup.org/'>Two</a>", "");
        Element one = doc.getElementById("1");
        Element two = doc.getElementById("2");

        assertFalse(one.hasAttr("abs:href"));
        assertTrue(one.hasAttr("href"));
        assertEquals("", one.absUrl("href"));

        assertTrue(two.hasAttr("abs:href"));
        assertTrue(two.hasAttr("href"));
        assertEquals("https://jsoup.org/", two.absUrl("href"));
    }

    @Test
    public void testLiteralAbsPrefix() {
        // if there is a literal attribute "abs:xxx", don't try and make absolute.
        Document doc = Parser.parse("<a abs:href='odd'>One</a>", "");
        Element el = doc.getElementsByTag("a").first();
        assertTrue(el.hasAttr("abs:href"));
        assertEquals("odd", el.attr("abs:href"));
    }

    @Test public void testHandleAbsOnFileUris() {
        Document doc = Parser.parse("<a href='password'>One/a><a href='/var/log/messages'>Two</a>", "file:/etc/");
        Element one = doc.getElementsByTag("a").first();
        assertEquals("file:/etc/password", one.absUrl("href"));
        Element two = doc.getElementsByTag("a").get(1);
        assertEquals("file:/var/log/messages", two.absUrl("href"));
    }

    @Test
    public void testHandleAbsOnLocalhostFileUris() {
        Document doc = Parser.parse("<a href='password'>One/a><a href='/var/log/messages'>Two</a>", "file://localhost/etc/");
        Element one = doc.getElementsByTag("a").first();
        assertEquals("file://localhost/etc/password", one.absUrl("href"));
    }

    @Test
    public void testHandlesAbsOnProtocolessAbsoluteUris() {
        Document doc1 = Parser.parse("<a href='//example.net/foo'>One</a>", "http://example.com/");
        Document doc2 = Parser.parse("<a href='//example.net/foo'>One</a>", "https://example.com/");

        Element one = doc1.getElementsByTag("a").first();
        Element two = doc2.getElementsByTag("a").first();

        assertEquals("http://example.net/foo", one.absUrl("href"));
        assertEquals("https://example.net/foo", two.absUrl("href"));

        Document doc3 = Parser.parse("<img src=//www.google.com/images/errors/logo_sm.gif alt=Google>", "https://google.com");
        assertEquals("https://www.google.com/images/errors/logo_sm.gif", doc3.getElementsByTag("img").attr("abs:src"));
    }

    /*
Test for an issue with Java's abs URL handler.
 */
    @Test
    public void testAbsHandlesRelativeQuery() {
        Document doc = Parser.parse("<a href='?foo'>One</a> <a href='bar.html?foo'>Two</a>", "https://jsoup.org/path/file?bar");

        Element a1 = doc.getElementsByTag("a").first();
        assertEquals("https://jsoup.org/path/file?foo", a1.absUrl("href"));

        Element a2 = doc.getElementsByTag("a").get(1);
        assertEquals("https://jsoup.org/path/bar.html?foo", a2.absUrl("href"));
    }

    @Test
    public void testAbsHandlesDotFromIndex() {
        Document doc = Parser.parse("<a href='./one/two.html'>One</a>", "http://example.com");
        Element a1 = doc.getElementsByTag("a").first();
        assertEquals("http://example.com/one/two.html", a1.absUrl("href"));
    }

    @Test
    public void testHandlesAbsOnUnknownProtocols() {
        // URL would throw on unknown protocol tel: as no stream handler is registered

        String[] urls = {"mailto:example@example.com", "tel:867-5309"}; // mail has a handler, tel doesn't
        for (String url : urls) {
            Attributes attr = new Attributes().put("href", url);
            Element noBase = new Element(Tag.valueOf("a"), null, attr);
            assertEquals(url, noBase.absUrl("href"));

            Element withBase = new Element(Tag.valueOf("a"), "http://example.com/", attr);
            assertEquals(url, withBase.absUrl("href"));
        }
    }

    @Test
    public void testRemove() {
        Document doc = Parser.parse("<p>One <span>two</span> three</p>", "");
        Element p = doc.getElementsByTag("p").first();
        p.childNode(0).remove();

        assertEquals("two three", p.text());
        assertEquals("<span>two</span> three", TextUtil.stripNewlines(p.html()));
    }

    @Test
    public void testRemoveOnOrphanIsNoop() {
        Element node = new Element("div");
        assertNull(node.parentNode());
        node.remove();
        assertNull(node.parentNode());
    }

    @Test public void testReplace() {
        Document doc = Parser.parse("<p>One <span>two</span> three</p>", "");
        Element p = doc.getElementsByTag("p").first();
        Element insert = doc.createElement("em").text("foo");
        p.childNode(1).replaceWith(insert);

        assertEquals("One <em>foo</em> three", p.html());
    }

    @Test
    public void testReplaceTwice() {
        Document doc = Parser.parse("<p><span>Child One</span><span>Child Two</span><span>Child Three</span><span>Child Four</span></p>", "");
        Elements children = doc.getElementsByTag("p").first().children();
        // first swap 0 and 1
        children.set(0,  children.set(1, children.get(0)));
        // then swap 1 and 2
        children.set(2, children.set(1, children.get(2)));

        assertEquals("Child TwoChild ThreeChild OneChild Four",
                TextUtil.stripNewlines(children.html()));
    }

    @Test
    public void testRejectsSelfParenting() {
        Element element = new Element("div");

        ValidationException exception = assertThrows(ValidationException.class, () -> element.appendChild(element));
        assertEquals("Cannot add a node here because it would create a cycle.", exception.getMessage());
        assertNull(element.parent());
        assertEquals(0, element.childNodeSize());
    }
}
