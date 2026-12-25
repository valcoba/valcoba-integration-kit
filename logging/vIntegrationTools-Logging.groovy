/*
 * vIntegrationTools-Logging  -  Version 2.1  (Scripts 2.x, Groovy 4)
 * Stefan Zimara, Valcoba AG  -  https://valcoba.com
 *
 * Adds payload, headers, properties and errors as attachments to the message in monitoring.
 * Store it once in a script collection and use it in all integration flows.
 *
 * Switch it on with the property log.EnableLogging (or EnableLogging):
 *   not set, FALSE, NONE    off
 *   TRUE, ALL, TRACE        everything
 *   DEBUG, INFO, ERROR      from this level on
 *
 * Optional:
 *   log.useFlowSeverity = TRUE    with TRUE: use the log level of the integration flow
 *   log.severity                  with TRUE: own level (ALL, DEBUG, INFO, ERROR)
 *   log.maxChars                  maximum payload length, default 1000000
 *
 * Passwords, tokens and cookies in headers and properties are masked.
 * The PAYLOAD is NOT masked. It may contain personal data.
 */
import com.sap.it.script.v2.api.Message
import groovy.transform.Field
import groovy.xml.XmlUtil
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Field static final Map LEVELS = [ALL: 0, TRACE: 0, TRUE: 0, DEBUG: 1, INFO: 5, ERROR: 6, NONE: 99, FALSE: 99]
@Field static final String SECRET = /(?i).*(authorization|cookie|passw|pwd|secret|token|api[-_]?key|credential|private[-_]?key|vcap).*/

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

/** Sets the property localTime, e.g. 20270112-083000. */
def Message set_local_time(Message message) {
    message.setProperty("localTime", timestamp("yyyyMMdd-HHmmss"))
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
        def messageLog = messageLogFactory.getMessageLog(message)
        if (messageLog == null) { return message }

        def text = new StringBuilder()
        if (parts.exception)  { text << exceptionText(message) }
        if (parts.headers)    { text << mapText("Header", "header.", message.getHeaders()) }
        if (parts.properties) { text << mapText("Properties", "property.", message.getProperties()) }

        String type = "text/plain"
        if (parts.payload) {
            String body = payloadText(message)
            if (text.length() > 0) { text << "Payload\n--------------------------\n" } else { type = contentType(body) }
            text << body
        }

        int number = toInt(message.getHeaders().get("log.Number"), 1)
        message.setHeader("log.Number", number + 1)
        String stamp = timestamp("yyyyMMddHHmmssSSS")
        messageLog.addAttachmentAsString(String.format("%04d.%s_%s", number, name, stamp), text.toString(), type)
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
    if (mode != "TRUE") { return LEVELS[mode] }
    String level = upper(p.get("log.useFlowSeverity")) == "TRUE" ? upper(p.get("SAP_MPL_LogLevel_Overall")) : upper(p.get("log.severity"))
    return LEVELS.containsKey(level) ? LEVELS[level] : 0
}

String mapText(String title, String prefix, Map values) {
    def out = new StringBuilder(title + "\n--------------------------\n")
    values.each { k, v ->
        String key = k.toString()
        String value = (key ==~ SECRET) ? "***" : String.valueOf(v)
        if (value.length() > 2000) { value = value.substring(0, 2000) + " [truncated]" }
        out << prefix << key << ": " << value << "\n"
    }
    return out.append("\n").toString()
}

String exceptionText(Message message) {
    def out = new StringBuilder("Exception\n--------------------------\n")
    def ex = message.getProperties().get("CamelExceptionCaught")
    if (!(ex instanceof Throwable)) { return out.append("No exception object available\n\n").toString() }
    Throwable t = ex
    for (int i = 0; t != null && i < 20; i++) {
        out << (i == 0 ? "" : "Caused by: ") << t.getClass().getName() << ": " << t.getMessage() << "\n"
        t = (t.getCause() == t) ? null : t.getCause()
    }
    out << "\n"
    ex.getStackTrace().take(30).each { out << "  at " << it.toString() << "\n" }
    return out.append("\n").toString()
}

String payloadText(Message message) {
    String body = message.getBody(java.lang.String) ?: ""
    int max = toInt(message.getProperties().get("log.maxChars"), 1000000)
    return body.length() > max ? body.substring(0, max) + "\n[truncated, original length " + body.length() + " characters]" : body
}

String contentType(String body) {
    String start = body.trim().take(1)
    return start == "<" ? "application/xml" : (start in ["{", "["] ? "application/json" : "text/plain")
}

String timestamp(String pattern) { return ZonedDateTime.now(ZoneId.of("Europe/Zurich")).format(DateTimeFormatter.ofPattern(pattern)) }

String upper(def v) { return v == null ? "" : v.toString().trim().toUpperCase() }

int toInt(def v, int fallback) { String s = v?.toString()?.trim(); return (s ==~ /\d{1,9}/) ? Integer.parseInt(s) : fallback }
