/*
 * buildMail.groovy  -  alerting flow, step 4 (only if alertSendMail = true)
 * Escapes all values for the HTML mail and builds subject, logo, note and buttons.
 *
 * Property (optional): alertLanguage    en (default) or de
 *                      alertTenantUrl   e.g. https://my-tenant.integrationsuite.cfapps.eu10-002.hana.ondemand.com
 *                      alertLogoUrl     public https URL of a PNG or JPG, otherwise a text is shown
 */
import com.sap.it.script.v2.api.Message
import groovy.transform.Field
import java.text.SimpleDateFormat

@Field static final Map TEXTS = [
    en: [subject: "Error in", title: "Error in interface", error: "Error message", stage: "Environment", time: "Time", dateFormat: "yyyy-MM-dd HH:mm:ss",
         openMessage: "Open message", openFlow: "All messages of this iFlow", truncated: "truncated",
         one: "<b>1 more error</b> since the last mail.", many: "<b>%d more errors</b> since the last mail.",
         noEntry: "No entry in the value mapping, therefore sent to the default recipient.",
         footer: "Automatic message from SAP Integration Suite. Error texts may contain personal data, please do not forward."],
    de: [subject: "Fehler in", title: "Fehler in Schnittstelle", error: "Fehlermeldung", stage: "Umgebung", time: "Zeitpunkt", dateFormat: "dd.MM.yyyy HH:mm:ss",
         openMessage: "Nachricht \u00f6ffnen", openFlow: "Alle Nachrichten des iFlows", truncated: "gek\u00fcrzt",
         one: "Seit der letzten Mail kam <b>1 weiterer Fehler</b> dazu.", many: "Seit der letzten Mail kamen <b>%d weitere Fehler</b> dazu.",
         noEntry: "Kein Eintrag im Value Mapping, deshalb an den Standard-Empf\u00e4nger.",
         footer: "Automatische Meldung aus der SAP Integration Suite. Fehlertexte k\u00f6nnen Personendaten enthalten, bitte nicht weiterleiten."]
]

def Message processData(Message message) {
    def p = message.getProperties()
    String language = ((p.get("alertLanguage") ?: "en") as String).trim().toLowerCase()
    Map t = TEXTS[language] ?: TEXTS.en

    String text = p.get("alertErrorText") ?: ""
    if (text.length() > 2000) { text = text.substring(0, 2000) + " [" + t.truncated + "]" }

    def f = new SimpleDateFormat(t.dateFormat as String)
    f.setTimeZone(TimeZone.getTimeZone((p.get("alertTimeZone") ?: "Europe/Zurich") as String))

    String url = httpsUrl(p.get("alertTenantUrl")).replaceAll(/\/+$/, "").replaceAll(/\/shell$/, "")
    String id = (p.get("alertMessageId") ?: "") as String
    String iflow = (p.get("alertIFlowId") ?: "") as String
    String stage = (p.get("alertStage") ?: "CPI") as String

    message.setProperty("mailSubject", ("[" + stage + "] " + t.subject + " " + p.get("alertInterfaceId")).replaceAll(/[\r\n]+/, " ").take(200))
    message.setProperty("mailLanguage", TEXTS.containsKey(language) ? language : "en")
    message.setProperty("mailLabelTitle", t.title)
    message.setProperty("mailLabelError", t.error)
    message.setProperty("mailLabelStage", t.stage)
    message.setProperty("mailLabelTime", t.time)
    message.setProperty("mailFooter", t.footer)
    message.setProperty("mailStage", html(stage))
    message.setProperty("mailInterfaceId", html(p.get("alertInterfaceId")))
    message.setProperty("mailIFlowId", html(iflow ?: "-"))
    message.setProperty("mailMessageId", html(id ?: "-"))
    message.setProperty("mailErrorText", html(text ?: "-").replaceAll(/\r?\n/, "<br>"))
    message.setProperty("mailTime", f.format(new Date()))
    message.setProperty("mailTenant", html(url ? url.substring(8).split(/\./)[0] : "-"))
    message.setProperty("mailLogo", logo(httpsUrl(p.get("alertLogoUrl"))))
    message.setProperty("mailNote", note(t, ((p.get("alertSuppressed") ?: "0") as String) as int, p.get("alertDefaultUsed") == "true"))

    String buttons = ""
    if (url && id) {
        buttons += button(url, '{"identifier":' + quote(id) + '}', t.openMessage as String, true)
    }
    if (url && iflow) {
        buttons += button(url, '{"status":"ALL","time":"PAST24","type":"INTEGRATION_FLOW","artifact":' + quote(iflow) + '}', t.openFlow as String, false)
    }
    message.setProperty("mailButtons", buttons)
    return message
}

/** Returns the URL if it is a real https address, otherwise an empty text. */
String httpsUrl(def v) {
    String s = v == null ? "" : v.toString().trim()
    return (s ==~ /(?i)https:\/\/[^\s<>"]+/) ? s : ""
}

/** Outlook shows neither SVG nor embedded images reliably, hence an https URL or plain text. */
String logo(String address) {
    if (address) {
        return '<img src="' + html(address) + '" width="150" alt="Logo" style="display:block;border:0;width:150px;height:auto;color:#F39301;font-size:22px;font-weight:bold">'
    }
    return '<span style="color:#F39301;font-size:24px;font-weight:bold">Valcoba</span>'
}

String note(Map t, int suppressed, boolean defaultUsed) {
    def lines = []
    if (suppressed == 1) { lines << t.one }
    if (suppressed > 1)  { lines << String.format(t.many as String, suppressed) }
    if (defaultUsed)     { lines << t.noEntry }
    if (!lines) { return "" }
    return '<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="margin-bottom:24px"><tr><td bgcolor="#FEF4E5" class="v-note" style="padding:12px 16px;border-left:4px solid #F39301;font-size:14px;line-height:21px;color:#323754">' + lines.join("<br>") + '</td></tr></table>'
}

String button(String url, String filter, String label, boolean primary) {
    String link = url + "/shell/monitoring/Messages/" + URLEncoder.encode(filter, "UTF-8").replace("+", "%20")
    String color = primary ? "#F39301" : "#FFFFFF"
    String border = primary ? "#F39301" : "#323754"
    return '<table role="presentation" align="left" cellpadding="0" cellspacing="0" style="margin:0 12px 12px 0"><tr><td bgcolor="' + color + '" class="' + (primary ? "v-main" : "v-second") + '" style="border:1px solid ' + border + ';border-radius:4px;padding:11px 18px"><a href="' + html(link) + '" style="color:#323754;font-size:14px;font-weight:bold;text-decoration:none">' + label + '</a></td></tr></table>'
}

String quote(String v) { return '"' + v.replace("\\", "\\\\").replace('"', '\\"') + '"' }

String html(def v) {
    return v == null ? "" : v.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace('"', "&quot;")
}
