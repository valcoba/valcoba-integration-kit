# Alerting

A central integration flow that reports errors from all interfaces by mail. Without SAP Cloud ALM.

- **One mail instead of hundreds:** a mail on the first error, then again after 25 errors or 2 hours. Configurable, also per interface.
- **Recipients in a value mapping:** changing a recipient means changing one line.
- **No alert gets lost due to missing maintenance:** without an entry, the mail goes to the default recipient.

## How it works

```
Interface (Exception Subprocess)
   └─ buildAlert ── ProcessDirect ──► Alerting flow
                                       1 readAlert       read the message
                                       2 findRecipient   find the recipient
                                       3 Read State      local variables
                                       4 throttle        mail now or later?
                                       5 buildMail       build and send the mail
                                       6 Store State     local variables
```

## Requirement

The scripts are written for **Scripts 2.x** (Groovy 4) and import `com.sap.it.script.v2.api.Message`. They do not run in a script step of version 1.x.

## Alerting flow

**Sender:** ProcessDirect, address `/ALERTING/V1`

**Main process**

1. Content Modifier, exchange properties (type Constant, all externalized):

| Property | Parameter | Example |
| --- | --- | --- |
| alertDefaultRecipient | defaultRecipient | alerts@example.com |
| alertDefaultMaxPerMail | maxPerMail | 25 |
| alertDefaultResetAfterSeconds | resetAfterSeconds | 7200 |
| alertTenantUrl | tenantUrl | https://my-tenant.integrationsuite.cfapps.eu10-002.hana.ondemand.com |
| alertStage | stage | PROD |
| alertTimeZone | timeZone | Europe/Zurich |
| alertLanguage | language | en or de |
| alertLogoUrl | logoUrl | empty, or https URL of a PNG |

2. Groovy script `readAlert`
3. Groovy script `findRecipient`
4. Process Call to the local process **Read State**

**Local process "Read State"**

1. Content Modifier, two properties with source type *Local Variable*:
   - `alertCount` from `${property.alertCountVar}`
   - `alertLastMail` from `${property.alertLastMailVar}`
2. Process Call to **Evaluate and Send**
3. Exception Subprocess for the very first error, when the variables do not exist yet:
   - Content Modifier: `alertCount` = `0`, `alertLastMail` = `0`
   - Process Call to **Evaluate and Send**

**Local process "Evaluate and Send"**

1. Groovy script `throttle`
2. Router
   - Condition `${property.alertSendMail} = 'true'`: `buildMail`, then Send with the mail adapter
   - Default: continue with step 3
3. Write Variables, type Expression, no global scope:

| Name | Value |
| --- | --- |
| `${property.alertCountVar}` | `${property.alertCount}` |
| `${property.alertLastMailVar}` | `${property.alertLastMail}` |

The state is stored after sending. If the mail fails, it does not count as sent.

**Mail adapter:** to `${property.alertRecipient}`, subject `${property.mailSubject}`, body from `templates/mail.html`, type `text/html`, UTF-8.

**Value mapping:** agency `Alerting`, identifier `InterfaceId` to `Recipient`. Example in `value-mapping/example.csv`.

## In every interface

In the Exception Subprocess:

1. Content Modifier, properties:
   - `alertInterfaceId` = ID, e.g. `IF-0042`
   - `alertIFlowId` = `${camelId}` (type Expression)
   - optional `alertMaxPerMail` and `alertResetAfterSeconds`
2. Groovy script `buildAlert`
3. Request Reply with ProcessDirect to `/ALERTING/V1`
4. **Error End**, so that the message stays visible as failed in monitoring

## Test before first use

- [ ] First error: exactly one mail
- [ ] 30 errors in a row: two mails (errors 1 and 26)
- [ ] Interface without an entry in the value mapping: mail to the default recipient
- [ ] Mail server not reachable: the alerting flow fails
- [ ] The link in the mail opens the right message

## Limits

- Only errors that call the flow are reported. If an interface does not start at all, there is no mail.
- If two errors of the same interface arrive at exactly the same time, two mails are possible.
- Error texts may contain personal data. Payloads are deliberately not sent.
