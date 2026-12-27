# Logging script: all settings

## Settings

All settings are properties of the integration flow.

| Property | Meaning | Default |
| --- | --- | --- |
| log.EnableLogging | `FALSE`, `ERROR`, `INFO`, `DEBUG` or `TRUE` | off |
| log.until | last day for everything below ERROR, format `2027-01-31`. A date that cannot be read counts as over | no end |
| log.maskFields | field names to hide, separated by comma | |
| log.keys | business keys for the function `logKeys` | |
| log.step | name for the function `logStep` | Step |
| log.maxChars | maximum payload length in characters | 1000000 |
| log.maxEntries | maximum number of entries per message, protects against loops | 200 |
| log.timeZone | time zone for names and `log.until` | Europe/Zurich |
| log.useFlowSeverity | only with `TRUE`: use the log level of the integration flow | |
| log.severity | only with `TRUE`: own level | everything |

The script counts its entries in the header `log.Number`. Parallel branches count separately.

Payloads are only read up to `log.maxChars`, so that a very large message does not fill the memory of the tenant. For masking and business keys the limit is 10 million characters.

Headers and properties are sorted by name. Some internal values of Cloud Integration are left out because they do not help with troubleshooting.

After a failed call, the payload in the exception subprocess can be empty. Add `payload_sent` or `logStep` before the call if you need it.

## Functions

| Function | Content | Level |
| --- | --- | --- |
| payload_source, processData | payload, headers, properties | TRUE |
| logHeaderandProperties | headers, properties | TRUE |
| logCamelEnvironment | headers, properties | DEBUG |
| payload_logger, payload_only | payload | DEBUG |
| payload_logger_before_mapping, payload_logger_after_mapping | payload | DEBUG |
| payload_sent, log_Info, logStep | payload | INFO |
| payload_response, payload_redirect | payload, headers, properties | INFO |
| logException | error with causes, HTTP answer and stack trace | ERROR |
| logExceptionMessage, exception_payload_log | error and payload | ERROR |
| logKeys | business keys as custom header properties | always |

Helpers that change the message:

| Function | Effect |
| --- | --- |
| set_local_time | sets the property `localTime`, for example `20270112-083000` |
| fetch_response_error_message_soap | puts the details of a SOAP fault into the body |
| select_attachment | uses the first attachment as body |

## Business keys

Format of `log.keys`: `Name=Source`, several separated by semicolon.

| Source | Example |
| --- | --- |
| XML element | `OrderNo=/Order/Header/Id`, starting with the root element, without namespace prefixes |
| XML attribute | `Currency=/Order/Amount/@currency` |
| JSON field | `OrderNo=order/id` |
| Header | `Customer=header.CustomerId` |
| Property | `Type=property.docType` |

If a path matches several times, the first 10 different values are written. Fields listed in `log.maskFields` are not shown.

## Limits of masking

- It works with XML and JSON. With `log.maskFields` set, other formats such as CSV or EDIFACT are left out completely, as are payloads with more than 10 million characters and XML with a DOCTYPE.
- XML and JSON are read and written again. Line breaks and spaces in the log can differ from the original. The message itself is not changed.
- Free text is not searched. An IBAN in a remark stays visible.

## Coming from vIntegrationTools-Logging

The function names are the same. These points are different from the old version 1:

- Without `log.EnableLogging`, logging is off. Before, it was on.
- Passwords, tokens and cookies in headers and properties are hidden.
- `payload_redirect` writes from level INFO instead of ERROR.
- System environment variables are no longer written. They often contain credentials.
- The script requires Scripts 2.x.

## Hint in the script editor

SAP shows a warning that the script writes payloads to the message processing log. That is its purpose. Keep the level low in production, so that it only happens when you need it.
