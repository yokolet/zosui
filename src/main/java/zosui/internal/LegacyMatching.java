package zosui.internal;

import zosui.nodes.Element;

public final class LegacyMatching {
    private LegacyMatching() {
    }

    /**
     Matches class names ignoring Unicode case. Also preserves {@code hasClass("a b")} matching {@code class="a b"}.
     */
    public static boolean hasClass(Element element, String name) {
        if (element.attributesSize() == 0 || name.isEmpty()) return false;
        String classes = element.attributes().getIgnoreCase("class");
        int len = classes.length(), wantLen = name.length();
        if (len < wantLen) return false;
        if (len == wantLen) return name.equalsIgnoreCase(classes);
        return CssMatching.matchesToken(classes, name, CssMatching.TokenCase.UnicodeInsensitive);
    }
}
