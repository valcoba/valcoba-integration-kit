# Logging script

Shows what happened in your integration flow: payload, headers, properties and errors, directly in monitoring. Store it once, use it in all integration flows.

`ValcobaLogging.groovy` is version 3.0.0. It is part of the script collection **Valcoba Kit Scripts**, so there is nothing to upload after the import of the package.

## Setup

1. Reference the script collection **Valcoba Kit Scripts** in your integration flow.
2. Set the property `log.EnableLogging`, preferably as an externalized parameter.
3. Add a script step, select `ValcobaLogging.groovy` and enter one of the functions below.

## Log levels

| log.EnableLogging | Effect |
| --- | --- |
| not set, FALSE | off |
| ERROR | errors only |
| INFO | plus responses and sent messages |
| DEBUG | plus payload before and after the mapping |
| TRUE | everything |

Recommended for production: `ERROR`. If you need more for a while, set `log.until` to the last day, for example `2027-01-31`. After that, only errors are written.

## Main functions

| Function | Content | Level |
| --- | --- | --- |
| payload_source | payload, headers, properties | TRUE |
| payload_logger_before_mapping | payload | DEBUG |
| payload_logger_after_mapping | payload | DEBUG |
| payload_sent | payload | INFO |
| payload_response | payload, headers, properties | INFO |
| logStep | payload, name from the property `log.step` | INFO |
| logException | error with causes, answer of the other system and stack trace | ERROR |
| logExceptionMessage | error and payload | ERROR |
| logKeys | business keys for the search in monitoring | always |

Example for `logKeys`: `log.keys = OrderNo=/Order/Header/Id; Customer=header.CustomerId`

## Data protection

Passwords, tokens and cookies in headers and properties are always hidden. **The payload is written as it is, unless you list the fields to hide:**

```
log.maskFields = iban,salary,birthDate
```

This works for XML and JSON. Data can still be visible in unusual places, such as free text. Check a test message before you switch logging on in production.

## Coming from version 1.0.0 of the kit

The script had the name `vIntegrationTools-Logging.groovy`. The functions have the same names. Select the new file in your script steps.

[All settings and functions](reference.md)
