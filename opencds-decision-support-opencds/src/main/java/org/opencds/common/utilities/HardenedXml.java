package org.opencds.common.utilities;

import java.io.InputStream;

import javax.xml.XMLConstants;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.sax.SAXSource;

import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import lombok.experimental.UtilityClass;

/**
 * Creates SAX sources that reject DTDs and never resolve external resources. Each call creates a new parser because SAX
 * parsers are not thread-safe. A provider that cannot apply every setting fails instead of falling back to its defaults.
 */
@UtilityClass
public class HardenedXml
{
    public static SAXSource source(final InputStream input)
    {
        try
        {
            final SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setXIncludeAware(false);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);

            final SAXParser parser = factory.newSAXParser();
            parser.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            parser.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

            return new SAXSource(parser.getXMLReader(), new InputSource(input));
        }
        catch (final ParserConfigurationException | SAXException e)
        {
            throw new IllegalStateException("Unable to configure a secure XML parser", e);
        }
    }
}
