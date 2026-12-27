# Changelog

## 1.1.1 (2026-12-27)

- The alert mail has its own colors for dark mode, so that the buttons stay readable. Checked with Apple Mail on the iPhone. Other mail programs may still change the colors.
- If you already use the kit, update the script `buildMail` and the mail body in the mail channel together. The mail body is in [alerting/templates/mail.html](alerting/templates/mail.html).

## 1.1.0 (2026-12-27)

- Logging script 3.0.0, now named `ValcobaLogging.groovy` (before: `vIntegrationTools-Logging.groovy`). The functions have the same names. If you already use the kit, select the new file in your script steps.
- New: hide fields in the payload (`log.maskFields`), stop logging after a date (`log.until`), find messages by business keys (`logKeys`).
- The alerting has not changed.

## 1.0.0 (2026-12-25)

- First version
