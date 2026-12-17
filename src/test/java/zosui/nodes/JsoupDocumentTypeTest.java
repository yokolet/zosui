package zosui.nodes;

import org.junit.jupiter.api.Test;
import zosui.parser.Parser;

import static org.junit.jupiter.api.Assertions.*;

public class JsoupDocumentTypeTest {
    private String htmlOutput(String in) {
        DocumentType type = (DocumentType) Parser.parse(in, "").childNode(0);
        return type.outerHtml();
    }

    @Test
    public void testConstructorValidationOkWithBlankName() {
        DocumentType documentType = new DocumentType("","", "");
        assertNotNull(documentType);
    }

    @Test
    public void testConstructorValidationThrowsExceptionOnNulls() {
        assertThrows(IllegalArgumentException.class, () -> new DocumentType("html", null, null));
    }

    @Test
    public void testConstructorValidationOkWithBlankPublicAndSystemIds() {
        DocumentType documentType = new DocumentType("html","", "");
        assertNotNull(documentType);
    }

    @Test
    public void testOuterHtmlGeneration() {
        DocumentType html5 = new DocumentType("html", "", "");
        assertEquals("<!doctype html>", html5.outerHtml());

        DocumentType publicDocType = new DocumentType("html", "-//IETF//DTD HTML//", "");
        assertEquals("<!DOCTYPE html PUBLIC \"-//IETF//DTD HTML//\">", publicDocType.outerHtml());

        DocumentType systemDocType = new DocumentType("html", "", "http://www.ibm.com/data/dtd/v11/ibmxhtml1-transitional.dtd");
        assertEquals("<!DOCTYPE html SYSTEM \"http://www.ibm.com/data/dtd/v11/ibmxhtml1-transitional.dtd\">", systemDocType.outerHtml());

        DocumentType combo = new DocumentType("notHtml", "--public", "--system");
        assertEquals("<!DOCTYPE notHtml PUBLIC \"--public\" \"--system\">", combo.outerHtml());
        assertEquals("notHtml", combo.name());
        assertEquals("--public", combo.publicId());
        assertEquals("--system", combo.systemId());
    }

    @Test public void testRoundTrip() {
        String base = "<!DOCTYPE html>";
        assertEquals("<!doctype html>", htmlOutput(base));

        String publicDoc = "<!DOCTYPE html PUBLIC \"-//W3C//DTD XHTML 1.0 Transitional//EN\" \"http://www.w3.org/TR/xhtml1/DTD/xhtml1-transitional.dtd\">";
        assertEquals(publicDoc, htmlOutput(publicDoc));

        String systemDoc = "<!DOCTYPE html SYSTEM \"exampledtdfile.dtd\">";
        assertEquals(systemDoc, htmlOutput(systemDoc));

        String legacyDoc = "<!DOCTYPE html SYSTEM \"about:legacy-compat\">";
        assertEquals(legacyDoc, htmlOutput(legacyDoc));

        // round trips internal subset in xml; dropped in html
        String internalSubset = "<!DOCTYPE svg SYSTEM \"example.dtd\" [<!ENTITY ns_extend \"http://ns.adobe.com/Extensibility/1.0/\">]>";
        assertEquals("<!DOCTYPE svg SYSTEM \"example.dtd\">", htmlOutput(internalSubset));

        String emptySubset = "<!DOCTYPE root []>";
        assertEquals("<!doctype root>", htmlOutput(emptySubset));
    }

    @Test
    public void testAttributes() {
        Document doc = Parser.parse("<!DOCTYPE html>", "");
        DocumentType doctype = doc.documentType();
        assertEquals("#doctype", doctype.nodeName());
        assertEquals("html", doctype.name());
        assertEquals("html", doctype.attr("name"));
        assertEquals("", doctype.publicId());
        assertEquals("", doctype.systemId());

        doc = Parser.parse("<!DOCTYPE notHtml PUBLIC \"--public\" \"--system\">", "");
        doctype = doc.documentType();

        assertEquals("#doctype", doctype.nodeName());
        assertEquals("nothtml", doctype.name());
        assertEquals("nothtml", doctype.attr("name"));
        assertEquals("--public", doctype.publicId());
        assertEquals("--system", doctype.systemId());
    }
}
