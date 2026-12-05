package zosui.internal;

import org.jspecify.annotations.Nullable;
import zosui.nodes.Document;
import zosui.nodes.Element;
import zosui.nodes.Node;
import zosui.parser.HtmlTreeBuilder;
import zosui.parser.Parser;

public final class CssMatching {
    private CssMatching() {
    }

    /**
     Token comparison rules. UnicodeInsensitive is only needed for legacy class matching.
     */
    public enum TokenCase {Sensitive, AsciiInsensitive, UnicodeInsensitive}

    private static final ThreadLocal<@Nullable DocumentLookup> CurrentDocument = new ThreadLocal<>();

    /**
     Reuses the cached document only for the same query context.
     */
    private static @Nullable Document document(Node context) {
        DocumentLookup lookup = CurrentDocument.get();
        return lookup != null && lookup.context == context ? lookup.document : context.ownerDocument();
    }

    /**
     Caches the document only; parser and quirks settings are read as needed.
     */
    private static final class DocumentLookup {
        final Node context;
        final @Nullable Document document;

        DocumentLookup(Node context, @Nullable Document document) {
            this.context = context;
            this.document = document;
        }
    }

    /**
     Uses the context document's parser and the node's namespace to choose HTML rules; detached trees use the namespace.
     */
    public static boolean isHtmlElement(Node context, Node node) {
        if (!(node instanceof Element) || !((Element) node).tag().namespace().equals(Parser.NamespaceHtml))
            return false;
        Document doc = document(context);
        return doc == null || doc.parser().getTreeBuilder() instanceof HtmlTreeBuilder;
    }

    /**
     Checks whether the node's document uses quirks mode.
     */
    public static boolean isQuirksMode(Node node) {
        Document doc = document(node);
        return doc != null && doc.quirksMode() == Document.QuirksMode.quirks;
    }

    /**
     Matches a complete token separated by ASCII whitespace.
     */
    public static boolean matchesToken(String tokens, String value, TokenCase tokenCase) {
        int len = tokens.length(), wantLen = value.length();
        if (wantLen == 0 || len < wantLen) return false;
        if (len == wantLen) {
            // the whole-string shortcut must still require a single token
            for (int i = 0; i < wantLen; i++) if (StringUtil.isWhitespace(value.charAt(i))) return false;
            if (tokenCase == TokenCase.Sensitive) return value.equals(tokens);
            if (tokenCase == TokenCase.UnicodeInsensitive) return value.equalsIgnoreCase(tokens);
            return matchesAsciiRegion(tokens, 0, value);
        }

        boolean unicodeInsensitive = tokenCase == TokenCase.UnicodeInsensitive;
        for (int i = 0; i < len; ) {
            while (i < len && StringUtil.isWhitespace(tokens.charAt(i))) i++;
            int start = i;
            if (start == len) return false;
            while (i < len && !StringUtil.isWhitespace(tokens.charAt(i))) i++;
            if (i - start == wantLen) {
                boolean matches = tokenCase == TokenCase.AsciiInsensitive ? matchesAsciiRegion(tokens, start, value) :
                        tokens.regionMatches(unicodeInsensitive, start, value, 0, wantLen);
                if (matches) return true;
            }
        }
        return false;
    }

    /**
     Compares a token region ignoring ASCII case, without folding Unicode letters.
     */
    private static boolean matchesAsciiRegion(String tokens, int start, String value) {
        for (int i = 0; i < value.length(); i++) {
            if (Normalizer.asciiLowerCase(tokens.charAt(start + i)) != Normalizer.asciiLowerCase(value.charAt(i)))
                return false;
        }
        return true;
    }

    /**
     Matches a complete class token using the element's document rules.
     */
    public static boolean hasClass(Element element, String name) {
        return hasClass(element, element, name);
    }

    /**
     Matches class names using the query context's HTML/XML and quirks-mode rules.
     */
    public static boolean hasClass(Node context, Element element, String name) {
        if (element.attributesSize() == 0 || name.isEmpty()) return false;
        String classes = isHtmlElement(context, element) ?
                element.attributes().getIgnoreCase("class") : element.attributes().get("class");
        return matchesToken(classes, name, isQuirksMode(context) ? TokenCase.AsciiInsensitive : TokenCase.Sensitive);
    }
}
