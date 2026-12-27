# Valcoba Integration Kit

Small tools for SAP Integration Suite, built from everyday integration projects.

- **Alerting:** reports errors by mail, without SAP Cloud ALM. 25 errors, one mail.
- **Logging:** makes payload, headers and errors visible in monitoring. One script for all integration flows. It hides the fields you list and switches itself off after the last day you set.

## Installation

1. Download the package from the folder [package](package).
2. Import it in SAP Integration Suite under **Design > Integrations and APIs > Import**.
3. Follow [Installation and Test](docs/1%20Installation%20and%20Test.pdf).

Requires **Scripts 2.x** (Groovy 4) in Cloud Integration.

## Documentation

- [Installation and Test](docs/1%20Installation%20and%20Test.pdf)
- [Mail Setup](docs/2%20Mail%20Setup.pdf): Microsoft 365, other SMTP servers, mail servers in your own network
- [Operations](docs/3%20Operations.pdf): parameters, regular tasks, troubleshooting

## Folders

| Folder | Content |
| --- | --- |
| [package](package) | Package for the import |
| [alerting](alerting) | Scripts, mail template and structure of the alerting flow |
| [logging](logging) | Logging script and its functions |
| [docs](docs) | Documentation as PDF, with sources |

## Support

Open an issue or write to sap.services@valcoba.com.

## License

[Apache License 2.0](LICENSE), Copyright 2026 Valcoba AG. Provided as is, without warranty. Please test before productive use.
