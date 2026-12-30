/*
 * SPDX-FileCopyrightText: Copyright (c) 2012-2026 Yegor Bugayenko
 * SPDX-License-Identifier: MIT
 */
package com.jcabi.xml;

import com.jcabi.log.Logger;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.net.URI;
import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.xml.XMLConstants;
import javax.xml.namespace.NamespaceContext;
import javax.xml.namespace.QName;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Result;
import javax.xml.transform.Source;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMResult;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.sax.SAXSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import net.sf.saxon.xpath.XPathFactoryImpl;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.ls.LSResourceResolver;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.XMLReader;

/**
 * Implementation of {@link XML}.
 *
 * <p>Objects of this class are immutable and thread-safe.</p>
 *
 * @since 0.1
 * @checkstyle ClassFanOutComplexity (500 lines)
 * @checkstyle AbbreviationAsWordInNameCheck (10 lines)
 */
@SuppressWarnings({
    "PMD.GodClass",
    "PMD.CouplingBetweenObjects",
    "PMD.AvoidSynchronizedStatement"
})
public final class XMLDocument implements XML {

    /**
     * Does the classpath provide Saxon 10 or later, able to report warnings?
     */
    private static final boolean REPORTING = XMLDocument.reporting();

    /**
     * Namespace context to use for {@link #xpath(String)}
     * and {@link #nodes(String)} methods.
     */
    private final transient XPathContext context;

    /**
     * Is it a leaf node (Element, not a Document)?
     */
    private final transient boolean leaf;

    /**
     * Actual XML document node.
     */
    private final transient Node cache;

    /**
     * Public ctor, from a source.
     *
     * <p>The object is created with a default implementation of
     * {@link NamespaceContext}, which already defines a
     * number of namespaces, see {@link XMLDocument#XMLDocument(String)}.</p>
     *
     * <p>An {@link IllegalArgumentException} is thrown if the parameter
     * passed is not in XML format.</p>
     *
     * @param source Source of XML document
     */
    public XMLDocument(final Source source) {
        this(XMLDocument.transform(source));
    }

    /**
     * Public ctor, from XML as a text.
     *
     * <p>The object is created with a default implementation of
     * {@link NamespaceContext}, which already defines a
     * number of namespaces, for convenience, including:</p>
     *
     * <pre> xhtml: http://www.w3.org/1999/xhtml
     * xs: http://www.w3.org/2001/XMLSchema
     * xsi: http://www.w3.org/2001/XMLSchema-instance
     * xsl: http://www.w3.org/1999/XSL/Transform
     * svg: http://www.w3.org/2000/svg</pre>
     *
     * <p>In future versions we will add more namespaces (submit a ticket if
     * you need more of them defined here).</p>
     *
     * @param text XML document body
     */
    public XMLDocument(final String text) {
        this(new DomParser(XMLDocument.configuredDFactory(), text).document());
    }

    /**
     * Public ctor, from XML as a text.
     *
     * <p>The object is created with a default implementation of
     * {@link NamespaceContext}, which already defines a
     * number of namespaces, for convenience, including:</p>
     *
     * <pre> xhtml: http://www.w3.org/1999/xhtml
     * xs: http://www.w3.org/2001/XMLSchema
     * xsi: http://www.w3.org/2001/XMLSchema-instance
     * xsl: http://www.w3.org/1999/XSL/Transform
     * svg: http://www.w3.org/2000/svg</pre>
     *
     * <p>In future versions we will add more namespaces (submit a ticket if
     * you need more of them defined here).</p>
     *
     * @param data The XML body
     */
    public XMLDocument(final byte[] data) {
        this(new DomParser(XMLDocument.configuredDFactory(), data).document());
    }

    /**
     * Public ctor, from XML in a file.
     *
     * <p>The object is created with a default implementation of
     * {@link NamespaceContext}, which already defines a
     * number of namespaces, see {@link XMLDocument#XMLDocument(String)}.</p>
     *
     * <p>An {@link IllegalArgumentException} is thrown if the parameter
     * passed is not in XML format.</p>
     *
     * @param file XML file
     * @throws FileNotFoundException In case of I/O problems
     */
    public XMLDocument(final File file) throws FileNotFoundException {
        this(new DomParser(XMLDocument.configuredDFactory(), file).document());
    }

    /**
     * Public ctor, from XML in a file.
     *
     * <p>The object is created with a default implementation of
     * {@link NamespaceContext}, which already defines a
     * number of namespaces, see {@link XMLDocument#XMLDocument(String)}.</p>
     *
     * <p>An {@link IllegalArgumentException} is thrown if the parameter
     * passed is not in XML format.</p>
     *
     * @param file XML file
     * @throws FileNotFoundException In case of I/O problems
     */
    public XMLDocument(final Path file) throws FileNotFoundException {
        this(new DomParser(XMLDocument.configuredDFactory(), file.toFile()).document());
    }

    /**
     * Public ctor, from input stream.
     *
     * <p>The object is created with a default implementation of
     * {@link NamespaceContext}, which already defines a
     * number of namespaces, see {@link XMLDocument#XMLDocument(String)}.</p>
     *
     * <p>An {@link IllegalArgumentException} is thrown if the parameter
     * passed is not in XML format.</p>
     *
     * <p>The bytes read from the stream are decoded as UTF-8 regardless of
     * any XML prolog encoding declaration; callers that need a different
     * charset must decode the stream themselves and use
     * {@link XMLDocument#XMLDocument(String)}.</p>
     *
     * <p>The provided input stream will be closed automatically after
     * getting data from it.</p>
     *
     * @param stream The input stream, which will be closed automatically
     * @throws IOException In case of I/O problem
     */
    public XMLDocument(final InputStream stream) throws IOException {
        this(new TextResource(stream).toString());
    }

    /**
     * Public ctor, from XML in the URL.
     *
     * <p>The object is created with a default implementation of
     * {@link NamespaceContext}, which already defines a
     * number of namespaces, see {@link XMLDocument#XMLDocument(String)}.</p>
     *
     * <p>An {@link IllegalArgumentException} is thrown if the parameter
     * passed is not in XML format.</p>
     *
     * <p>The resource at the URL is decoded as UTF-8 regardless of any XML
     * prolog encoding declaration or HTTP {@code Content-Type} charset.</p>
     *
     * @param url The URL to load from
     * @throws IOException In case of I/O problems
     */
    public XMLDocument(final URL url) throws IOException {
        this(new TextResource(url).toString());
    }

    /**
     * Public ctor, from XML in the URI.
     *
     * <p>The object is created with a default implementation of
     * {@link NamespaceContext}, which already defines a
     * number of namespaces, see {@link XMLDocument#XMLDocument(String)}.</p>
     *
     * <p>An {@link IllegalArgumentException} is thrown if the parameter
     * passed is not in XML format.</p>
     *
     * <p>The resource at the URI is decoded as UTF-8 regardless of any XML
     * prolog encoding declaration.</p>
     *
     * @param uri The URI to load from
     * @throws IOException In case of I/O problems
     */
    public XMLDocument(final URI uri) throws IOException {
        this(new TextResource(uri).toString());
    }

    /**
     * Public ctor, from a DOM node.
     *
     * <p>The object is created with a default implementation of
     * {@link NamespaceContext}, which already defines a
     * number of namespaces, see {@link XMLDocument#XMLDocument(String)}.</p>
     *
     * @param node DOM source
     * @since 0.2
     */
    public XMLDocument(final Node node) {
        this(node, new XPathContext(), !(node instanceof Document));
    }

    /**
     * Private ctor.
     *
     * @param cache The source
     * @param context Namespace context
     * @param leaf Is it a leaf node?
     */
    private XMLDocument(
        final Node cache,
        final XPathContext context,
        final boolean leaf
    ) {
        this.context = context;
        this.leaf = leaf;
        this.cache = cache;
    }

    /**
     * Factory method, to avoid checked exceptions.
     *
     * @param file The path of the XML
     * @return XML
     * @since 0.35.0
     */
    @SuppressWarnings("PMD.ProhibitPublicStaticMethods")
    public static XML make(final File file) {
        try {
            return new XMLDocument(file);
        } catch (final FileNotFoundException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    /**
     * Factory method, to avoid checked exceptions.
     *
     * @param file The path of the XML
     * @return XML
     * @since 0.35.0
     */
    @SuppressWarnings("PMD.ProhibitPublicStaticMethods")
    public static XML make(final Path file) {
        try {
            return new XMLDocument(file);
        } catch (final FileNotFoundException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    /**
     * Factory method, to avoid checked exceptions.
     *
     * @param uri The URI of the XML
     * @return XML
     * @since 0.35.0
     */
    @SuppressWarnings("PMD.ProhibitPublicStaticMethods")
    public static XML make(final URI uri) {
        try {
            return new XMLDocument(uri);
        } catch (final IOException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    /**
     * Factory method, to avoid checked exceptions.
     *
     * @param url The URL of the XML
     * @return XML
     * @since 0.35.0
     */
    @SuppressWarnings("PMD.ProhibitPublicStaticMethods")
    public static XML make(final URL url) {
        try {
            return new XMLDocument(url);
        } catch (final IOException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    /**
     * Factory method, to avoid checked exceptions.
     *
     * @param stream The input stream with the XML
     * @return XML
     * @since 0.35.0
     */
    @SuppressWarnings("PMD.ProhibitPublicStaticMethods")
    public static XML make(final InputStream stream) {
        try {
            return new XMLDocument(stream);
        } catch (final IOException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    @Override
    public String toString() {
        return XMLDocument.asString(this.cache);
    }

    @Override
    public boolean equals(final Object another) {
        final boolean eql;
        if (another instanceof XML) {
            eql = XMLDocument.asString(XMLDocument.trimmed(this.deepCopy())).equals(
                XMLDocument.asString(XMLDocument.trimmed(((XML) another).deepCopy()))
            );
        } else {
            eql = false;
        }
        return eql;
    }

    @Override
    public int hashCode() {
        return XMLDocument.asString(XMLDocument.trimmed(this.deepCopy())).hashCode();
    }

    /**
     * Retrieve DOM node, represented by this wrapper.
     * This method works exactly the same as {@link #deepCopy()}.
     *
     * @return Deep copy of the inner DOM node
     * @deprecated Use {@link #inner()} or {@link #deepCopy()} instead.
     * @checkstyle NoJavadocForOverriddenMethodsCheck (5 lines)
     */
    @Override
    @Deprecated
    @SuppressWarnings("InlineMeSuggester")
    public Node node() {
        return this.deepCopy();
    }

    @Override
    public Node inner() {
        return this.cache;
    }

    @Override
    public Node deepCopy() {
        final Node casted = this.cache;
        final Node answer;
        if (casted instanceof Document) {
            answer = casted.cloneNode(true);
        } else {
            answer = XMLDocument.createImportedNode(casted);
        }
        return answer;
    }

    @Override
    @SuppressWarnings("PMD.PreserveStackTrace")
    public List<String> xpath(final String query) {
        List<String> items;
        try {
            final NodeList nodes = this.fetch(query, NodeList.class);
            items = new ArrayList<>(nodes.getLength());
            for (int idx = 0; idx < nodes.getLength(); ++idx) {
                final int type = nodes.item(idx).getNodeType();
                if (type != Node.TEXT_NODE
                    && type != Node.ATTRIBUTE_NODE
                    && type != Node.CDATA_SECTION_NODE) {
                    throw new IllegalArgumentException(
                        String.format(
                            "Only text() nodes or attributes are retrievable with xpath() '%s': %d",
                            query, type
                        )
                    );
                }
                items.add(nodes.item(idx).getNodeValue());
            }
        } catch (final XPathExpressionException ex) {
            try {
                items = Collections.singletonList(
                    this.fetch(query, String.class)
                );
            } catch (final XPathExpressionException exp) {
                throw new IllegalArgumentException(
                    String.format(
                        "Invalid XPath query '%s' at %s: %s",
                        query, XPathFactoryImpl.class.getName(),
                        ex.getLocalizedMessage()
                    ),
                    exp
                );
            }
        }
        return new ListWrapper<>(items, this.cache, query);
    }

    @Override
    public XML registerNs(final String prefix, final Object uri) {
        return new XMLDocument(
            this.cache,
            this.context.add(prefix, uri),
            this.leaf
        );
    }

    @Override
    public List<XML> nodes(final String query) {
        final List<XML> items;
        try {
            final NodeList nodes = this.fetch(query, NodeList.class);
            items = new ArrayList<>(nodes.getLength());
            for (int idx = 0; idx < nodes.getLength(); ++idx) {
                items.add(
                    new XMLDocument(
                        nodes.item(idx),
                        this.context, true
                    )
                );
            }
        } catch (final XPathExpressionException ex) {
            throw new IllegalArgumentException(
                String.format(
                    "Invalid XPath query '%s' by %s",
                    query, XPathFactoryImpl.class.getName()
                ), ex
            );
        }
        return new ListWrapper<>(items, this.cache, query);
    }

    @Override
    public XML merge(final NamespaceContext ctx) {
        return new XMLDocument(
            this.cache,
            this.context.merge(ctx),
            this.leaf
        );
    }

    @Override
    public Collection<SAXParseException> validate(final XML xsd) {
        synchronized (XMLDocument.class) {
            final Validator validator;
            try (StringReader reader = new StringReader(xsd.toString())) {
                validator = SchemaFactory
                    .newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI)
                    .newSchema(new StreamSource(reader))
                    .newValidator();
            } catch (final SAXException ex) {
                throw new IllegalStateException(
                    String.format("Failed to create XSD schema from %s", xsd),
                    ex
                );
            }
            return this.validate(validator);
        }
    }

    @Override
    public Collection<SAXParseException> validate(final LSResourceResolver resolver) {
        synchronized (XMLDocument.class) {
            final Validator validator;
            try {
                validator = SchemaFactory
                    .newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI)
                    .newSchema()
                    .newValidator();
                validator.setResourceResolver(resolver);
            } catch (final SAXException ex) {
                throw new IllegalStateException(
                    "Failed to create XSD schema",
                    ex
                );
            }
            return this.validate(validator);
        }
    }

    private Collection<SAXParseException> validate(final Validator validator) {
        final Collection<SAXParseException> errors =
            new CopyOnWriteArrayList<>();
        validator.setErrorHandler(new ValidationHandler(errors));
        try {
            validator.validate(new DOMSource(this.cache));
        } catch (final SAXException | IOException ex) {
            throw new IllegalStateException(ex);
        }
        if (Logger.isDebugEnabled(this)) {
            Logger.debug(
                this, "%s detected %d error(s)",
                validator.getClass().getName(), errors.size()
            );
        }
        return errors;
    }

    private static Node createImportedNode(final Node node) {
        final DocumentBuilderFactory factory = XMLDocument.configuredDFactory();
        final DocumentBuilder builder;
        try {
            builder = factory.newDocumentBuilder();
        } catch (final ParserConfigurationException ex) {
            throw new IllegalArgumentException(
                String.format(
                    "Failed to create document builder by %s",
                    factory.getClass().getName()
                ),
                ex
            );
        }
        final Document document = builder.newDocument();
        final Node imported = document.importNode(node, true);
        if (imported.getNodeType() != Node.ATTRIBUTE_NODE
            && imported.getNodeType() != Node.TEXT_NODE
            && imported.getNodeType() != Node.CDATA_SECTION_NODE) {
            document.appendChild(imported);
        }
        return imported;
    }

    @SuppressWarnings("unchecked")
    private <T> T fetch(final String query, final Class<T> type) throws XPathExpressionException {
        final XPathFactory factory = XPathFactory.newInstance();
        final ConsoleErrorListener errors = new ConsoleErrorListener();
        if (XMLDocument.REPORTING) {
            new SaxonWarnings(errors).attach(factory);
        }
        final XPath xpath = factory.newXPath();
        xpath.setNamespaceContext(this.context);
        final QName qname;
        if (type.equals(String.class)) {
            qname = XPathConstants.STRING;
        } else if (type.equals(NodeList.class)) {
            qname = XPathConstants.NODESET;
        } else {
            throw new IllegalArgumentException(
                String.format(
                    "Unsupported type: %s",
                    type.getName()
                )
            );
        }
        final T found;
        synchronized (this.cache) {
            found = (T) xpath.evaluate(query, this.cache, qname);
        }
        errors.verify(
            String.format(
                "XPath query '%s' produced warnings at %s",
                query, factory.getClass().getName()
            )
        );
        return found;
    }

    private static boolean reporting() {
        boolean found;
        try {
            Class.forName("net.sf.saxon.lib.ErrorReporter");
            found = true;
        } catch (final ClassNotFoundException ex) {
            found = false;
        }
        return found;
    }

    private static String asString(final Node node) {
        final TransformerFactory factory = TransformerFactory.newInstance();
        final Transformer trans;
        try {
            trans = factory.newTransformer();
        } catch (final TransformerConfigurationException ex) {
            throw new IllegalArgumentException(
                String.format(
                    "Failed to create transformer by %s",
                    XPathFactoryImpl.class.getName()
                ),
                ex
            );
        }
        trans.setOutputProperty(OutputKeys.INDENT, "yes");
        trans.setOutputProperty(OutputKeys.VERSION, "1.0");
        if (!(node instanceof Document)) {
            trans.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
        }
        final Source source = new DOMSource(node);
        final StringWriter writer = new StringWriter();
        final Result result = new StreamResult(writer);
        try {
            synchronized (node) {
                trans.transform(source, result);
            }
        } catch (final TransformerException ex) {
            throw new IllegalArgumentException(
                String.format(
                    "Failed to transform %s to %s",
                    source.getClass().getName(),
                    result.getClass().getName()
                ),
                ex
            );
        }
        return writer.toString();
    }

    private static Node trimmed(final Node node) {
        final NodeList kids = node.getChildNodes();
        boolean elements = false;
        for (int idx = 0; idx < kids.getLength(); ++idx) {
            if (kids.item(idx).getNodeType() == Node.ELEMENT_NODE) {
                elements = true;
            }
        }
        for (int idx = kids.getLength() - 1; idx >= 0; --idx) {
            final Node kid = kids.item(idx);
            if (elements && kid.getNodeType() == Node.TEXT_NODE
                && kid.getTextContent().matches("\\s*")) {
                node.removeChild(kid);
            } else {
                XMLDocument.trimmed(kid);
            }
        }
        return node;
    }

    private static Node transform(final Source source) {
        final DOMResult result = new DOMResult();
        final TransformerFactory factory = TransformerFactory.newInstance();
        try {
            final Transformer trans = factory.newTransformer();
            trans.transform(XMLDocument.restricted(source), result);
        } catch (final TransformerException | ParserConfigurationException | SAXException ex) {
            throw new IllegalArgumentException(
                String.format(
                    "Failed to transform %s to %s",
                    source.getClass().getName(),
                    result.getClass().getName()
                ),
                ex
            );
        }
        return result.getNode();
    }

    private static Source restricted(final Source source)
        throws ParserConfigurationException, SAXException {
        final InputSource input = SAXSource.sourceToInputSource(source);
        Source result = source;
        if (input != null) {
            final XMLReader reader;
            if (source instanceof SAXSource && ((SAXSource) source).getXMLReader() != null) {
                reader = ((SAXSource) source).getXMLReader();
            } else {
                final SAXParserFactory factory = SAXParserFactory.newInstance();
                factory.setNamespaceAware(true);
                reader = factory.newSAXParser().getXMLReader();
            }
            for (final String feature : XMLDocument.disabled()) {
                reader.setFeature(feature, false);
            }
            result = new SAXSource(reader, input);
        }
        return result;
    }

    private static List<String> disabled() {
        return Arrays.asList(
            "http://xml.org/sax/features/external-general-entities",
            "http://xml.org/sax/features/external-parameter-entities",
            "http://apache.org/xml/features/nonvalidating/load-external-dtd"
        );
    }

    private static DocumentBuilderFactory configuredDFactory() {
        final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        try {
            for (final String feature : XMLDocument.disabled()) {
                factory.setFeature(feature, false);
            }
        } catch (final ParserConfigurationException ex) {
            throw new IllegalStateException(ex);
        }
        factory.setNamespaceAware(true);
        return factory;
    }
}
