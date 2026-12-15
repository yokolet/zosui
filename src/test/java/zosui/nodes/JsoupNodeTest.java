package zosui.nodes;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import zosui.helper.TextUtil;
import zosui.helper.ValidationException;
import zosui.parser.Parser;
import zosui.parser.Tag;
import zosui.select.Elements;
import zosui.select.NodeVisitor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static zosui.parser.Parser.*;

public class JsoupNodeTest {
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

    @Test
    public void testRejectsAncestorAsChild() {
        Element root = new Element("root");
        Element child = root.appendElement("child");
        Element descendant = child.appendElement("descendant");
        String originalHtml = root.outerHtml();

        assertThrows(ValidationException.class, () -> descendant.appendChild(root));
        assertEquals(originalHtml, root.outerHtml());
        assertNull(root.parent());
        assertSame(root, child.parent());
        assertSame(child, descendant.parent());
    }

    @Test
    public void testRejetsAncestorAsReplacement() {
        Element root = new Element("root");
        Element child = root.appendElement("child");
        child.appendElement("descendant");
        String originalHtml = root.outerHtml();

        assertThrows(ValidationException.class, () -> child.replaceWith(root));
        assertEquals(originalHtml, root.outerHtml());
        assertNull(root.parent());
        assertSame(root, child.parent());
    }

    @Test
    public void testRejectsCyclicBatchAtomically() {
        Element source = new Element("source");
        Element movable = source.appendElement("movable");
        Element ancestor = new Element("ancestor");
        Element target = ancestor.appendElement("target");
        String sourceHtml = source.outerHtml();
        String ancestorHtml = ancestor.outerHtml();

        assertThrows(ValidationException.class, () -> target.insertChildren(0, movable, ancestor));
        assertEquals(sourceHtml, source.outerHtml());
        assertEquals(ancestorHtml, ancestor.outerHtml());
        assertSame(source, movable.parent());
        assertNull(ancestor.parent());
        assertSame(ancestor, target.parent());
    }

    @Test
    public void testRejectsCyclicWholeSourceMove() {
        Element source = new Element("source");
        Element ancestor = source.appendElement("ancestor");
        Element target = ancestor.appendElement("target");
        String sourceHtml = source.outerHtml();

        assertThrows(ValidationException.class, () -> target.insertChildren(0, source.childNodes()));
        assertEquals(sourceHtml, source.outerHtml());
        assertNull(source.parent());
        assertSame(source, ancestor.parent());
        assertSame(ancestor, target.parent());
    }

    @Test
    public void testAllowsPopulatedSubtreeMove() {
        Element source = new Element("source");
        Element subtree = source.appendElement("subtree");
        subtree.appendElement("child").text("One");
        Element target = new Element("target");

        target.appendChild(subtree);
        assertEquals(0, source.childNodeSize());
        assertSame(target, subtree.parent());
        assertSame(subtree, target.childNode(0));
        assertEquals("One", target.text());
    }

    @Test
    public void testOwnerDocument() {
        Document doc = Parser.parse("<p>Hello", "");
        Element p = doc.getElementsByTag("p").first();
        assertSame(p.ownerDocument(), doc);
        assertSame(doc.ownerDocument(), doc);
        assertNull(doc.parent());
    }

    @Test
    public void testRoot() {
        Document doc = Parser.parse("<p>Hello", "");
        Element p = doc.getElementsByTag("p").first();
        Node root = p.root();
        assertSame(doc, root);
        assertNull(root.parent());
        assertSame(doc.root(), doc);
        assertSame(doc.root(), doc.ownerDocument());

        Element standAlone = new Element(Tag.valueOf("p"), "");
        assertNull(standAlone.parent());
        assertSame(standAlone.root(), standAlone);
        assertNull(standAlone.ownerDocument());
    }

    @Test
    public void testBefore() {
        Document doc = Parser.parse("<p>One <b>two</b> three</p>", "");
        Element newNode = new Element(Tag.valueOf("em"), "");
        newNode.appendText("four");

        doc.getElementsByTag("b").first().before(newNode);
        assertEquals("<p>One <em>four</em><b>two</b> three</p>", doc.body().html());

        doc.getElementsByTag("b").first().before("<i>five</i>");
        assertEquals("<p>One <em>four</em><i>five</i><b>two</b> three</p>", doc.body().html());
    }

    @Test
    public void testBeforeShuffle() {
        Document doc = Parser.parse("<div><p>One<p>Two<p>Three</div>", "");
        Element div = doc.getElementsByTag("div").get(0);
        Elements ps = doc.getElementsByTag("p");
        Element p1 = ps.get(0);
        Element p2 = ps.get(1);
        Element p3 = ps.get(2);

        p2.before(p1);
        p3.before(p2);
        // ^ should be no-ops, they are already before
        assertEquals("One Two Three", div.text());

        p2.before(p1);
        p1.before(p3);
        assertEquals("Three One Two", div.text());
    }

    @Test
    public void testBeforeSelfIsNoOp() {
        Document doc = Parser.parse("<ul><li id=a>A</li><li id=b>B</li><li id=c>C</li></ul>", "");
        Element ul = doc.getElementsByTag("ul").first();
        Element b = doc.getElementById("b");

        assertSame(b, b.before(b));
        assertSame(ul, b.parent());
        assertEquals(3, ul.childrenSize());
        assertSame(b, ul.child(1));
        assertEquals("A B C", ul.text());
    }

    @Disabled("Exactly the same test on vanilla jsoup fails when a breakpoint is set to pause a process.")
    @Test
    public void testLastChildIndexDoesNotReindexOtherSiblings() {
        Element parent = new Element("div");
        Element first = parent.appendElement("a");
        Element middle = parent.appendElement("b");
        Element last = parent.appendElement("i");
        first.remove();
        assertFalse(parent.hasValidChildren());
        assertEquals(2, last.siblingIndex);

        assertEquals(1, last.siblingIndex());

        assertEquals(1, last.siblingIndex);
        assertFalse(parent.hasValidChildren());
        assertSame(middle, last.previousSibling());
        assertNull(last.nextSibling());
        assertFalse(parent.hasValidChildren());

        assertEquals(0, middle.siblingIndex());
        assertTrue(parent.hasValidChildren());
        assertSame(last, middle.nextSibling());
    }

    @Disabled("Exactly the same test on vanilla jsoup fails when a breakpoint is set to pause a process.")
    @Test
    public void testOnlyChildIndexDoesNotReindexParent() {
        Element parent = new Element("div");
        Element first = parent.appendElement("a");
        Element last = parent.appendElement("b");
        first.remove();

        assertEquals(0, last.siblingIndex());
        assertEquals(0, last.siblingIndex);
        assertNull(last.previousSibling());
        assertNull(last.nextSibling());
        assertFalse(parent.hasValidChildren());
    }

    @Test
    public void testDetachedNodeRetainsSiblingIndex() {
        Element parent = new Element("div");
        parent.appendElement("a");
        Element last = parent.appendElement("b");
        last.remove();

        assertEquals(1, last.siblingIndex());
        assertNull(last.parent());
        assertNull(last.previousSibling());
        assertNull(last.nextSibling());
        assertEquals(0, new Element("p").siblingIndex());
    }

    @Disabled("Exactly the same test on vanilla jsoup fails when a breakpoint is set to pause a process.")
    @Test
    public void testMovingSiblingBeforeLastChildPreservesNavigation() {
        Element parent = new Element("div");
        Element first = parent.appendElement("a");
        Element middle = parent.appendElement("b");
        Element last = parent.appendElement("i");

        last.before(first);

        assertFalse(parent.hasValidChildren());
        assertSame(middle, parent.childNode(0));
        assertSame(first, parent.childNode(1));
        assertSame(last, parent.childNode(2));
        assertSame(first, last.previousSibling());
        assertNull(last.nextSibling());
        assertSame(last, first.nextSibling());
        assertTrue(parent.hasValidChildren());
    }

    @Test
    public void testAfter() {
        Document doc = Parser.parse("<p>One <b>two</b> three</p>", "");
        Element newNode = new Element(Tag.valueOf("em"), "");
        newNode.appendText("four");

        doc.getElementsByTag("b").first().after(newNode);
        assertEquals("<p>One <b>two</b><em>four</em> three</p>", doc.body().html());

        doc.getElementsByTag("b").first().after("<i>five</i>");
        assertEquals("<p>One <b>two</b><i>five</i><em>four</em> three</p>", doc.body().html());
    }

    @Test
    public void testAfterShuffle() {
        Document doc = Parser.parse("<div><p>One<p>Two<p>Three</div>", "");
        Element div = doc.getElementsByTag("div").get(0);
        Elements ps = doc.getElementsByTag("p");
        Element p1 = ps.get(0);
        Element p2 = ps.get(1);
        Element p3 = ps.get(2);

        p1.after(p2);
        p2.after(p3);
        // ^ should be no-ops, they are already before
        assertEquals("One Two Three", div.text());

        p3.after(p1);
        p1.after(p2);
        assertEquals("Three One Two", div.text());
    }

    @Test
    public void testAfterSelfIsNoOp() {
        Document doc = Parser.parse("<ul><li id=a>A</li><li id=b>B</li><li id=c>C</li></ul>", "");
        Element ul = doc.getElementsByTag("ul").first();
        Element b = doc.getElementById("b");

        assertSame(b, b.after(b));
        assertSame(ul, b.parent());
        assertEquals(3, ul.childrenSize());
        assertSame(b, ul.child(1));
        assertEquals("A B C", ul.text());
    }

    @Test
    public void testUnwrap() {
        Document doc = Parser.parse("<div>One <span>Two <b>Three</b></span> Four</div>", "");
        Element span = doc.getElementsByTag("span").first();
        Node twoText = span.childNode(0);
        Node node = span.unwrap();

        assertEquals("<div>One Two <b>Three</b> Four</div>", TextUtil.stripNewlines(doc.body().html()));
        assertInstanceOf(TextNode.class, node);
        assertEquals("Two ", ((TextNode) node).text());
        assertEquals(node, twoText);
        assertEquals(node.parent(), doc.getElementsByTag("div").first());
    }

    @Test
    public void testUnwrapNoChildren() {
        Document doc = Parser.parse("<div>One <span></span> Two</div>", "");
        Element span = doc.getElementsByTag("span").first();
        Node node = span.unwrap();
        assertEquals("<div>One Two</div>", TextUtil.stripNewlines(doc.body().html()));
        assertNull(node);
    }

    @Test
    public void testTraverse() {
        Document doc = Parser.parse("<div><p>Hello</p></div><div>There</div>", "");
        final StringBuilder accum = new StringBuilder();
        doc.getElementsByTag("div").first().traverse(new NodeVisitor() {
            @Override
            public void head(Node node, int depth) {
                accum.append("<").append(node.nodeName()).append(">");
            }

            @Override
            public void tail(Node node, int depth) {
                accum.append("</").append(node.nodeName()).append(">");
            }
        });
        assertEquals("<div><p><#text></#text></p></div>", accum.toString());
    }

    @Test
    public void testForEachNode() {
        Document doc = Parser.parse("<div><p>Hello</p></div><div>There</div><div id=1>Gone<p></div>", "");
        doc.forEachNode(node -> {
            if (node instanceof TextNode) {
                TextNode textNode = (TextNode) node;
                if (textNode.text().equals("There")) {
                    textNode.text("There Now");
                    textNode.after("<p>Another");
                }
            } else if (node.attr("id").equals("1"))
                node.remove();
        });
        assertEquals("<div><p>Hello</p></div><div>There Now<p>Another</p></div>", TextUtil.stripNewlines(doc.body().html()));
    }

    @Test
    public void testOrphanNodeReturnsNullForSiblingElement() {
        Node node = new Element(Tag.valueOf("p"), "");
        Element el = new Element(Tag.valueOf("p"), "");

        assertEquals(0, node.siblingIndex());
        assertEquals(0, node.siblingNodes().size());

        assertNull(node.previousSibling());
        assertNull(node.nextSibling());

        assertEquals(0, el.siblingElements().size());
        assertNull(el.previousElementSibling());
        assertNull(el.nextElementSibling());
    }

    @Test
    public void testNodeIsNotASiblingOfItself() {
        Document doc = Parser.parse("<div><p>One<p>Two<p>Three</div>", "");
        Element p2 = doc.getElementsByTag("p").get(1);

        assertEquals("Two", p2.text());
        List<Node> nodes = p2.siblingNodes();
        assertEquals(2, nodes.size());
        assertEquals("<p>One</p>", nodes.get(0).outerHtml());
        assertEquals("<p>Three</p>", nodes.get(1).outerHtml());
    }

    @Test
    public void testChildNodesCopy() {
        Document doc = Parser.parse("<div id=1>Text 1 <p>One</p> Text 2 <p>Two<p>Three</div><div id=2>", "");
        Element div1 = doc.getElementById("1");
        Element div2 = doc.getElementById("2");
        List<Node> divChildren = div1.childNodesCopy();
        assertEquals(5, divChildren.size());
        TextNode tn1 = (TextNode) div1.childNode(0);
        TextNode tn2 = (TextNode) divChildren.get(0);
        tn2.text("Text 1 updated");
        assertEquals("Text 1 ", tn1.text());
        div2.insertChildren(-1, divChildren);
        String expected = "<div id=\"1\">Text 1<p>One</p>Text 2<p>Two</p><p>Three</p></div><div id=\"2\">Text 1 updated<p>One</p>Text 2<p>Two</p><p>Three</p></div>";
        assertEquals(expected, TextUtil.stripNewlines(doc.body().html()));
    }

    @Test
    public void testSupportsClone() {
        Document doc = Parser.parse("<div class=foo>Text</div>", "");
        Element el = doc.getElementsByTag("div").first();
        assertTrue(el.hasClass("foo"));

        Element elClone = doc.clone().getElementsByTag("div").first();
        assertTrue(elClone.hasClass("foo"));
        assertEquals("Text", elClone.text());

        el.removeClass("foo");
        el.text("None");
        assertFalse(el.hasClass("foo"));
        assertTrue(elClone.hasClass("foo"));
        assertEquals("None", el.text());
        assertEquals("Text", elClone.text());
    }

    @Test
    public void testChangingAttributeValueShouldReplaceExistingAttributeCaseInsensitive() {
        Document document = Parser.parse("<INPUT id=\"foo\" NAME=\"foo\" VALUE=\"\">", "");
        Element inputElement = document.getElementById("foo");

        inputElement.attr("value","bar");

        assertEquals(singletonAttributes(), getAttributesCaseInsensitive(inputElement));
    }

    private Attributes getAttributesCaseInsensitive(Element element) {
        Attributes matches = new Attributes();
        for (Attribute attribute : element.attributes()) {
            if (attribute.getKey().equalsIgnoreCase("value")) {
                matches.put(attribute);
            }
        }
        return matches;
    }

    private Attributes singletonAttributes() {
        Attributes attributes = new Attributes();
        attributes.put("value", "bar");
        return attributes;
    }

    @Test
    public void testClonedNodesHaveOwnerDocsAndIndependentSettings() {
        Document doc = Parser.parse("<div>Text</div><div>Two</div>", "");
        doc.outputSettings().prettyPrint(false);
        Element div = doc.getElementsByTag("div").first();
        assertNotNull(div);
        TextNode text = (TextNode) div.childNode(0);
        assertNotNull(text);

        TextNode textClone = text.clone();
        Document docClone = textClone.ownerDocument();
        assertNotNull(docClone);
        assertFalse(docClone.outputSettings().prettyPrint());
        assertNotSame(doc, docClone);

        doc.outputSettings().prettyPrint(true);
        assertTrue(doc.outputSettings().prettyPrint());
        assertFalse(docClone.outputSettings().prettyPrint());
        assertEquals(1, docClone.childNodes().size()); // check did not get the second div as the owner's children
        assertEquals(textClone, docClone.childNode(0)); // note not the head or the body -- not normalized
    }

    @Test
    public void testFirstAndLastChild() {
        String html = "<div>One <span>Two</span> <a href></a> Three</div>";
        Document doc = Parser.parse(html, "");
        Element div = doc.getElementsByTag("div").first();
        Element a = doc.getElementsByTag("a").first();
        assertNotNull(div);
        assertNotNull(a);

        // nodes
        TextNode first = (TextNode) div.firstChild();
        assertEquals("One ", first.text());

        TextNode last = (TextNode) div.lastChild();
        assertEquals(" Three", last.text());

        assertNull(a.firstChild());
        assertNull(a.lastChild());

        // elements
        Element firstEl = div.firstElementChild();
        assertEquals("span", firstEl.tagName());

        Element lastEl = div.lastElementChild();
        assertEquals("a", lastEl.tagName());

        assertNull(a.firstElementChild());
        assertNull(a.lastElementChild());

        assertNull(firstEl.firstElementChild());
        assertNull(firstEl.lastElementChild());
    }

    @Test
    public void testLastSibling() {
        Document doc = Parser.parse("<div><span>One</span> Two <span>Three</span>", "");
        Elements spans = doc.getElementsByTag("span");
        TextNode text = (TextNode) spans.first().nextSibling();
        assertSame(spans.get(0), text.firstSibling());
        assertSame(spans.get(1), text.lastSibling());
    }

    @Test
    public void testNodeName() {
        Element div = new Element("DIV");
        assertEquals("DIV", div.tagName());
        assertEquals("DIV", div.nodeName());
        assertEquals("div", div.normalName());
        assertTrue(div.nameIs("div"));

        TextNode text = new TextNode("Some Text");
        assertEquals("#text", text.nodeName());
        assertEquals("#text", text.normalName());
    }

    @Test
    public void testElementIs() {
        String html = "<div><p>One</p>";
        Document doc = Parser.parse(html, "");

        Element p = doc.getElementsByTag("p").first();
        TextNode text = (TextNode) p.childNode(0);

        assertTrue(text.parentElementIs("p", NamespaceHtml));
        assertFalse(text.parentElementIs("div", NamespaceHtml));
        assertFalse(text.parentElementIs("p", NamespaceXml));

        assertTrue(p.parentElementIs("div", NamespaceHtml));
        assertTrue(p.elementIs("p", NamespaceHtml));
        assertTrue(p.nameIs("p"));
        assertFalse(p.nameIs("P"));
    }

    @Test
    public void testSvgElementIs() {
        String html = "<div><svg><path>1,2,3</path></svg></div>";
        Document doc = Parser.parse(html, "");

        Element svg = doc.getElementsByTag("svg").first();
        assertTrue(svg.nameIs("svg"));
        assertFalse(svg.elementIs("svg", NamespaceHtml));
        assertTrue(svg.elementIs("svg", NamespaceSvg));

        TextNode data = (TextNode) svg.childNode(0).childNode(0);
        assertTrue(data.parentElementIs("path", NamespaceSvg));
        assertTrue(data.parentNameIs("path"));
    }
}
