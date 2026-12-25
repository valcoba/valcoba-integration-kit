/*
 * buildAlert.groovy  -  belongs in EVERY integration flow (Exception Subprocess)
 * Turns the current error into an alert message for the central alerting flow.
 *
 * Property (required):  alertInterfaceId         ID of the interface, e.g. IF-0042
 * Property (optional):  alertIFlowId             ID of the integration flow, use ${camelId}
 *                       alertMaxPerMail          own limit: errors per mail
 *                       alertResetAfterSeconds   own limit: seconds until the next mail
 */
import com.sap.it.script.v2.api.Message
import groovy.xml.MarkupBuilder

def Message processData(Message message) {
    def p = message.getProperties()
    def h = message.getHeaders()

    Throwable error = p.get("CamelExceptionCaught") as Throwable
    // The actual root cause is often nested several levels deep
    Throwable cause = error
    int depth = 0
    while (cause?.getCause() != null && cause.getCause() != cause && depth++ < 20) { cause = cause.getCause() }
    String text = cause?.getMessage() ?: error?.getMessage() ?: (error ? error.getClass().getName() : "Unknown error")

    def writer = new StringWriter()
    new MarkupBuilder(writer).Alert {
        InterfaceId(clean(p.get("alertInterfaceId")))
        IFlowId(clean(p.get("alertIFlowId")))
        MessageId(clean(h.get("SAP_MessageProcessingLogID") ?: p.get("SAP_MessageProcessingLogID")))
        ErrorText(clean(text))
        MaxPerMail(clean(p.get("alertMaxPerMail")))
        ResetAfterSeconds(clean(p.get("alertResetAfterSeconds")))
    }
    message.setBody(writer.toString())
    message.setHeader("Content-Type", "application/xml")
    return message
}

/** Removes characters that are not allowed in XML 1.0. */
String clean(def value) {
    return value == null ? "" : value.toString().replaceAll(/[\x00-\x08\x0B\x0C\x0E-\x1F]/, " ").trim()
}
