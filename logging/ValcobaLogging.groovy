/*
 * Valcoba CPI Logging  -  Version 3.0.0  (Scripts 2.x, Groovy 4)
 * Valcoba AG, Stefan Zimara  -  https://valcoba.com
 * https://github.com/valcoba/valcoba-cpi-logging  -  Apache License 2.0
 *
 * Adds payload, headers, properties and errors as attachments to the message in monitoring.
 * Store it once in a script collection and use it in all integration flows.
 *
 * Properties, all optional except the first one:
 *   log.EnableLogging   not set, FALSE = off | ERROR | INFO | DEBUG | TRUE = everything
 *   log.until           last day for everything below ERROR, e.g. 2027-01-31
 *   log.maskFields      fields to hide in payload, headers and properties, e.g. iban,salary
 *   log.keys            business keys for the search in monitoring, see function logKeys
 *   log.step            name of the entry, see function logStep
 *   log.maxChars        maximum payload length, default 1000000
 *   log.maxEntries      maximum number of entries per message, default 200
 *   log.timeZone        default Europe/Zurich
 *   log.useFlowSeverity, log.severity   only with TRUE: level of the integration flow or own level
 *
 * Passwords, tokens and cookies in headers and properties are always hidden.
 * The PAYLOAD is only masked if you set log.maskFields. It may contain personal data.
 */
import com.sap.it.script.v2.api.Message
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import groovy.transform.Field
import groovy.xml.XmlUtil
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource

@Field static final Map LEVELS = [ALL: 0, TRACE: 0, TRUE: 0, DEBUG: 1, INFO: 5, ERROR: 6, NONE: 99, FALSE: 99]
@Field static final String SECRET = /(?i).*(authorization|cookie|passw|pwd|secret|token|api[-_]?key|credential|private[-_]?key|vcap).*/
// Larger payloads are not read for masking and business keys, to protect the memory of the tenant.
@Field static final int MAX_PARSE = 10000000
// Internal values of Cloud Integration that only make the list longer.
@Field static final String INTERNAL = /SAP_MessageProcessingLog|SAP_MessageProcessingLogConfiguration|SAP_MonitoringStateProperties|SAP_InspectModelStepId.*|SAP_(XDSR_)?SAPPASSPORT|StatusProvider_.*|functionName|scriptBundleId|scriptFile|scriptFileType/

// ---------------------------------------------------------------- Script functions
def Message processData(Message message)                  { return write(message, "Default", "ALL", [payload: true, headers: true, properties: true]) }
def Message payload_source(Message message)               { return write(message, "Source", "ALL", [payload: true, headers: true, properties: true]) }
def Message logHeaderandProperties(Message message)       { return write(message, "Header_and_Properties", "ALL", [headers: true, properties: true]) }
def Message logCamelEnvironment(Message message)          { return write(message, "Environment", "DEBUG", [headers: true, properties: true]) }
def Message payload_logger(Message message)               { return write(message, "Payload", "DEBUG", [payload: true]) }
def Message payload_only(Message message)                 { return write(message, "Payload", "DEBUG", [payload: true]) }
def Message payload_logger_before_mapping(Message message){ return write(message, "Before_Mapping", "DEBUG", [payload: true]) }
def Message payload_logger_after_mapping(Message message) { return write(message, "After_Mapping", "DEBUG", [payload: true]) }
def Message payload_redirect(Message message)             { return write(message, "Redirect_Message", "INFO", [payload: true, headers: true, properties: true]) }
def Message payload_response(Message message)             { return write(message, "Response", "INFO", [payload: true, headers: true, properties: true]) }
def Message payload_sent(Message message)                 { return write(message, "Sent_Message", "INFO", [payload: true]) }
def Message log_Info(Message message)                     { return write(message, "Info", "INFO", [payload: true]) }
def Message logException(Message message)                 { return write(message, "Exception", "ERROR", [exception: true]) }
def Message logExceptionMessage(Message message)          { return write(message, "Exception", "ERROR", [exception: true, payload: true]) }
def Message exception_payload_log(Message message)        { return logExceptionMessage(message) }

/** Payload under your own name: set the property log.step in the content modifier before. Level INFO. */
def Message logStep(Message message) {
    String name = (message.getProperties().get("log.step") ?: "Step").toString().replaceAll(/[^A-Za-z0-9_.-]/, "_").take(60)
    return write(message, name, "INFO", [payload: true])
}

/**
 * Makes business keys searchable in monitoring, for example the order number. Works at every log level.
 * Property log.keys:  OrderNo=/Order/Header/Id; Customer=header.CustomerId; Type=property.docType
 */
def Message logKeys(Message message) {
    try {
        def messageLog = messageLogFactory.getMessageLog(message)
        if (messageLog == null) { return message }
        def root = null
        (message.getProperties().get("log.keys") ?: "").toString().split(";").each { entry ->
            int pos = entry.indexOf("=")
            if (pos < 1) { return }
            String name = entry.substring(0, pos).trim()
            String source = entry.substring(pos + 1).trim()
            List found
            if (source.startsWith("header."))        { found = [message.getHeaders().get(source.substring(7))] }
            else if (source.startsWith("property.")) { found = [message.getProperties().get(source.substring(9))] }
            else {
                if (root == null) { root = parse(readBody(message, MAX_PARSE)) }
                found = find(root, source.split("/").findAll { it } as List)
            }
            boolean hidden = name ==~ SECRET || masked(message).contains(name.toLowerCase()) || masked(message).contains(source.tokenize("/.").last().toLowerCase())
            found.findAll { it != null && it.toString().trim() }.collect { it.toString().trim() }.unique().take(10).each {
                messageLog.addCustomHeaderProperty(name, hidden ? "***" : it.take(200))
            }
        }
    } catch (Exception e) {
        message.setProperty("log.error", e.toString())
    }
    return message
}

/** Sets the property localTime, e.g. 20270112-083000. */
def Message set_local_time(Message message) {
    message.setProperty("localTime", now(message).format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")))
    return message
}

/** Puts the fault details of a SOAP error into the body. */
def Message fetch_response_error_message_soap(Message message) {
    def ex = message.getProperties().get("CamelExceptionCaught")
    if (ex?.getClass()?.getName() == "org.apache.cxf.binding.soap.SoapFault") {
        message.setBody(XmlUtil.serialize(ex.getOrCreateDetail()))
    }
    return message
}

/** Uses the first attachment as body. */
def Message select_attachment(Message message) {
    def attachments = message.getAttachments()
    if (!attachments) { throw new IllegalStateException("The message has no attachment") }
    message.setBody(attachments.values().iterator().next().getContent())
    return message
}

// ---------------------------------------------------------------- Core
/** Logging must never break an interface, so everything is caught here. */
Message write(Message message, String name, String level, Map parts) {
    try {
        if (LEVELS[level] < threshold(message)) { return message }
        def p = message.getProperties()
        int number = toInt(message.getHeaders().get("log.Number"), 1)
        if (number > toInt(p.get("log.maxEntries"), 200)) { return message }
        def messageLog = messageLogFactory.getMessageLog(message)
        if (messageLog == null) { return message }

        Set hidden = masked(message)
        def text = new StringBuilder()
        if (parts.exception)  { text << exceptionText(message, hidden) }
        if (parts.headers)    { text << mapText("Header", "header.", message.getHeaders(), hidden) }
        if (parts.properties) { text << mapText("Properties", "property.", p, hidden) }

        String type = "text/plain"
        if (parts.payload) {
            int max = toInt(p.get("log.maxChars"), 1000000)
            String body = shorten(mask(readBody(message, hidden ? MAX_PARSE : max), hidden), max)
            if (text.length() > 0) { text << "Payload\n--------------------------\n" + (body ? "" : "[empty]") } else { type = contentType(body) }
            text << body
        }

        message.setHeader("log.Number", number + 1)
        messageLog.addAttachmentAsString(String.format("%04d.%s_%s", number, name, now(message).format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"))), text.toString(), type)
    } catch (Exception e) {
        message.setProperty("log.error", e.toString())
    }
    return message
}

/** From which level on do we write? 99 means: not at all. */
int threshold(Message message) {
    def p = message.getProperties()
    String mode = upper(p.get("log.EnableLogging") ?: p.get("EnableLogging"))
    if (!LEVELS.containsKey(mode)) { return 99 }
    int level = LEVELS[mode]
    if (mode == "TRUE") {
        String own = upper(p.get("log.useFlowSeverity")) == "TRUE" ? upper(p.get("SAP_MPL_LogLevel_Overall")) : upper(p.get("log.severity"))
        level = LEVELS.containsKey(own) ? LEVELS[own] : 0
    }
    return expired(message) ? Math.max(level, LEVELS.ERROR) : level
}

/** After the day in log.until only errors are written. A date that cannot be read counts as over. */
boolean expired(Message message) {
    String until = message.getProperties().get("log.until")?.toString()?.trim()
    if (!until) { return false }
    try {
        return now(message).toLocalDate().isAfter(LocalDate.parse(until))
    } catch (Exception e) {
        message.setProperty("log.error", "log.until is not a date like 2027-01-31: " + until)
        return true
    }
}

String mapText(String title, String prefix, Map values, Set hidden) {
    def out = new StringBuilder(title + "\n--------------------------\n")
    values.collectEntries { k, v -> [k.toString(), v] }.findAll { !(it.key ==~ INTERNAL) }.sort { it.key.toLowerCase() }.each { key, v ->
        String value = (key ==~ SECRET || hidden.contains(key.toLowerCase())) ? "***" : hideSecrets(String.valueOf(v))
        if (hidden && looksStructured(value)) { value = mask(value, hidden) }
        out << prefix << key << ": " << (value.length() > 2000 ? value.substring(0, 2000) + " [truncated]" : value) << "\n"
    }
    return out.append("\n").toString()
}

/** Error with all causes. For HTTP errors also the status and the answer of the other system. */
String exceptionText(Message message, Set hidden) {
    def out = new StringBuilder("Exception\n--------------------------\n")
    def ex = message.getProperties().get("CamelExceptionCaught")
    if (!(ex instanceof Throwable)) { return out.append("No exception object available\n\n").toString() }
    def http = new StringBuilder()
    Throwable t = ex
    for (int i = 0; t != null && i < 20; i++) {
        out << (i == 0 ? "" : "Caused by: ") << t.getClass().getName() << ": " << hideSecrets(String.valueOf(t.getMessage())) << "\n"
        if (http.length() == 0) { http << httpText(t, hidden) }
        t = (t.getCause() == t) ? null : t.getCause()
    }
    out << "\n" << http << "Stack trace\n--------------------------\n"
    ex.getStackTrace().take(30).each { out << "  at " << it.toString() << "\n" }
    return out.append("\n").toString()
}

String httpText(Throwable t, Set hidden) {
    if (!t.respondsTo("getStatusCode") || !t.respondsTo("getResponseBody")) { return "" }
    def out = new StringBuilder("HTTP response\n--------------------------\nStatus: " + t.getStatusCode())
    if (t.respondsTo("getStatusText") && t.getStatusText()) { out << " " << t.getStatusText() }
    String body = t.getResponseBody()?.toString() ?: ""
    if (hidden && body && !looksStructured(body)) { body = "[not logged: log.maskFields only works with XML and JSON]" }
    return out.append("\n" + shorten(hideSecrets(mask(body, hidden)), 20000) + "\n\n").toString()
}

// ---------------------------------------------------------------- Masking
Set masked(Message message) {
    return (message.getProperties().get("log.maskFields") ?: "").toString().split(/[,;\s]+/).findAll { it }.collect { it.toLowerCase() } as Set
}

/** Hides the listed fields. If that is not possible, the payload is left out: better no entry than an open one. */
String mask(String body, Set hidden) {
    if (!hidden || !body.trim()) { return body }
    if (!looksStructured(body)) { return "[not logged: log.maskFields only works with XML and JSON]" }
    if (body.length() > MAX_PARSE) { return "[not logged: too large for log.maskFields]" }
    try {
        def root = parse(body)
        if (root instanceof Element) { maskXml(root, hidden); return XmlUtil.serialize(root) }
        return JsonOutput.prettyPrint(JsonOutput.toJson(maskJson(root, hidden)))
    } catch (Exception e) {
        return "[not logged: payload cannot be read for log.maskFields, " + e.getClass().getSimpleName() + "]"
    }
}

void maskXml(Element element, Set hidden) {
    if (hidden.contains(localName(element))) {
        element.setTextContent("***")
    }
    def attributes = element.getAttributes()
    for (int i = 0; i < attributes.getLength(); i++) {
        def a = attributes.item(i)
        if (hidden.contains(localName(a)) || (hidden.contains(localName(element)) && !a.getNodeName().startsWith("xmlns"))) { a.setNodeValue("***") }
    }
    children(element).each { maskXml(it, hidden) }
}

Object maskJson(Object value, Set hidden) {
    if (value instanceof Map)  { return value.collectEntries { k, v -> [k, hidden.contains(k.toString().toLowerCase()) ? "***" : maskJson(v, hidden)] } }
    if (value instanceof List) { return value.collect { maskJson(it, hidden) } }
    return value
}

/** Passwords in URLs and login headers inside a text. */
String hideSecrets(String text) {
    return text.replaceAll(/(?i)((?:password|passwd|pwd|secret|token|api[-_]?key|signature|sig)=)[^&\s"'<]+/, '$1***')
               .replaceAll(/\b((?i:Bearer|Basic)) +[A-Za-z0-9+\/=._~-]{8,}/, '$1 ***')
}

// ---------------------------------------------------------------- Helpers
/** Reads the payload only up to the limit plus one character, never a huge message as a whole. */
String readBody(Message message, int limit) {
    Reader reader = message.getBody(java.io.Reader)
    if (reader == null) { return "" }
    def text = new StringBuilder()
    char[] buffer = new char[8192]
    int count
    while (text.length() <= limit && (count = reader.read(buffer, 0, Math.min(buffer.length, limit + 1 - text.length()))) > 0) { text.append(buffer, 0, count) }
    return text.toString()
}

/** XML becomes a DOM element, JSON a map or a list. External entities are not resolved. */
Object parse(String body) {
    if (body.length() > MAX_PARSE) { throw new IllegalStateException("Payload is larger than " + MAX_PARSE + " characters") }
    String text = body.trim()
    if (text.startsWith("\uFEFF")) { text = text.substring(1) }
    if (!text.startsWith("<")) { return new JsonSlurper().parse(new StringReader(text)) }
    def factory = DocumentBuilderFactory.newInstance()
    factory.setNamespaceAware(true)
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    def builder = factory.newDocumentBuilder()
    builder.setErrorHandler(null)
    return builder.parse(new InputSource(new StringReader(text))).getDocumentElement()
}

/** Follows a path like Order/Header/Id. Lists and repeated elements are followed completely. */
List find(Object node, List path) {
    if (node instanceof Element) {
        if (!path || localName(node) != path[0].toLowerCase()) { return [] }
        if (path.size() == 1) { return [node.getTextContent()] }
        if (path[1].startsWith("@")) { return [node.getAttribute(path[1].substring(1))] }
        return children(node).collectMany { find(it, path.drop(1)) }
    }
    if (node instanceof List) { return node.collectMany { find(it, path) } }
    if (!path) { return node instanceof Map ? [] : [node] }
    return node instanceof Map ? find(node.get(path[0]), path.drop(1)) : []
}

List children(Element element) {
    def result = []
    for (Node n = element.getFirstChild(); n != null; n = n.getNextSibling()) { if (n instanceof Element) { result << n } }
    return result
}

String localName(Node node) { return (node.getLocalName() ?: node.getNodeName()).toLowerCase() }

boolean looksStructured(String text) { return text.replace("\uFEFF", "").trim().take(1) in ["<", "{", "["] }

String contentType(String body) {
    String start = body.trim().take(1)
    return start == "<" ? "application/xml" : (start == "{" || body.trim() ==~ /(?s)\[\s*[\[{"\]\d-].*/ ? "application/json" : "text/plain")
}

String shorten(String text, int max) {
    return text.length() > max ? text.substring(0, max) + "\n[truncated after " + max + " characters]" : text
}

ZonedDateTime now(Message message) {
    String zone = message.getProperties().get("log.timeZone")?.toString()?.trim()
    try { return ZonedDateTime.now(ZoneId.of(zone ?: "Europe/Zurich")) } catch (Exception ignored) { return ZonedDateTime.now(ZoneId.of("Europe/Zurich")) }
}

String upper(def v) { return v == null ? "" : v.toString().trim().toUpperCase() }

int toInt(def v, int fallback) { String s = v?.toString()?.trim(); return (s ==~ /\d{1,9}/) ? Integer.parseInt(s) : fallback }
