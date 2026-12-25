/*
 * readAlert.groovy  -  alerting flow, step 1
 * Reads the alert message and stores all values as properties.
 * If the interface ID is missing, the alert is still sent (interface "UNKNOWN").
 */
import com.sap.it.script.v2.api.Message
import groovy.xml.XmlSlurper

def Message processData(Message message) {
    def alert = new XmlSlurper().parse(message.getBody(java.io.Reader))

    String interfaceId = alert.InterfaceId.text().trim() ?: "UNKNOWN"
    message.setProperty("alertInterfaceId", interfaceId)
    message.setProperty("alertIFlowId", alert.IFlowId.text().trim())
    message.setProperty("alertMessageId", alert.MessageId.text().trim())
    message.setProperty("alertErrorText", alert.ErrorText.text().trim())
    message.setProperty("alertMaxPerMail", alert.MaxPerMail.text().trim())
    message.setProperty("alertResetAfterSeconds", alert.ResetAfterSeconds.text().trim())

    // Names of the two variables that hold the state per interface
    String key = interfaceId.replaceAll(/[^A-Za-z0-9_-]/, "_")
    message.setProperty("alertCountVar", "alert_" + key + "_count")
    message.setProperty("alertLastMailVar", "alert_" + key + "_lastMail")
    return message
}
