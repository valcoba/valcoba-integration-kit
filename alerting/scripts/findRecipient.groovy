/*
 * findRecipient.groovy  -  alerting flow, step 2
 * Looks up the recipient in the value mapping. Without an entry, the mail goes
 * to the default recipient. An alert must never get lost due to missing maintenance.
 *
 * Property (required): alertDefaultRecipient
 */
import com.sap.it.script.v2.api.Message
import com.sap.it.api.ITApiFactory
import com.sap.it.api.mapping.ValueMappingApi

def Message processData(Message message) {
    def p = message.getProperties()
    String recipient = null
    try {
        def api = ITApiFactory.getApi(ValueMappingApi.class, null)
        recipient = api?.getMappedValue("Alerting", "InterfaceId", p.get("alertInterfaceId") as String, "Alerting", "Recipient")
    } catch (Exception ignored) {
        recipient = null   // value mapping is missing or not deployed
    }
    boolean found = recipient?.trim()
    if (!found) {
        recipient = p.get("alertDefaultRecipient") as String
        if (!recipient?.trim()) { throw new IllegalStateException("Property alertDefaultRecipient is not set") }
    }
    message.setProperty("alertRecipient", recipient.trim())
    message.setProperty("alertDefaultUsed", found ? "false" : "true")
    return message
}
