# Logging script

Adds everything you need for troubleshooting to the message in monitoring. Store it once, use it in all integration flows.

## Setup

1. Create a script collection, upload `vIntegrationTools-Logging.groovy` and deploy it.
2. Reference the script collection in your integration flow.
3. Set the property `log.EnableLogging`, preferably as an externalized parameter.
4. Add a script step and enter one of the functions below as script function.

## Log levels

| log.EnableLogging | Effect |
| --- | --- |
| not set, FALSE | off |
| ERROR | errors only |
| INFO | plus responses and sent messages |
| DEBUG | plus payload before and after the mapping |
| TRUE | everything |

Recommended for production: `ERROR`.

## Main functions

| Function | Content | Level |
| --- | --- | --- |
| payload_source | payload, headers, properties | ALL |
| payload_logger_before_mapping | payload | DEBUG |
| payload_logger_after_mapping | payload | DEBUG |
| payload_sent | payload | INFO |
| payload_response | payload, headers, properties | INFO |
| logException | error with root cause and stack trace | ERROR |
| logExceptionMessage | error and payload | ERROR |

## Data protection

Headers and properties whose names look like credentials (Authorization, Password, Token, Cookie and so on) are masked. **The payload is not masked.** A secret in an inconspicuously named field or in a URL also stays visible. Switch logging on deliberately.
