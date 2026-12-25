/*
 * throttle.groovy  -  alerting flow, step 3
 * Decides whether a mail is sent now.
 *
 * A mail is sent on the first error, then again after maxPerMail errors
 * or after resetAfterSeconds seconds, whichever comes first.
 *
 * Input:   alertCount, alertLastMail (epoch milliseconds)      state from the variables
 *          alertMaxPerMail, alertResetAfterSeconds             value of the interface, optional
 *          alertDefaultMaxPerMail, alertDefaultResetAfterSeconds
 * Output:  alertSendMail ("true"/"false"), alertCount, alertLastMail, alertSuppressed
 */
import com.sap.it.script.v2.api.Message
import java.time.Instant

def Message processData(Message message) {
    def p = message.getProperties()
    long now = Instant.now().toEpochMilli()

    long maxPerMail = firstPositive(25L, p.get("alertMaxPerMail"), p.get("alertDefaultMaxPerMail"))
    long resetAfter = firstPositive(7200L, p.get("alertResetAfterSeconds"), p.get("alertDefaultResetAfterSeconds"))
    long count      = toLong(p.get("alertCount")) ?: 0L      // errors since the last mail, including that one
    long lastMail   = toLong(p.get("alertLastMail")) ?: 0L

    boolean send = lastMail <= 0 || count >= maxPerMail || (now - lastMail) >= resetAfter * 1000L

    message.setProperty("alertSendMail", send ? "true" : "false")
    message.setProperty("alertSuppressed", send ? String.valueOf(Math.max(0L, count - 1)) : "0")
    message.setProperty("alertCount", send ? "1" : String.valueOf(count + 1))
    message.setProperty("alertLastMail", String.valueOf(send ? now : lastMail))
    return message
}

/** Variables and XPath return text. Converts it to a number or null. */
Long toLong(def value) {
    String s = value?.toString()?.trim()
    return (s ==~ /\d{1,18}/) ? Long.valueOf(s) : null
}

long firstPositive(long fallback, Object... values) {
    for (v in values) { Long n = toLong(v); if (n != null && n > 0) { return n } }
    return fallback
}
