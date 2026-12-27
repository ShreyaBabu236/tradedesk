# TradeDesk

TradeDesk is a small bank back-office web application for trade capture, settlement, position and cash tracking, broker CSV reconciliation, and corporate actions processing. It runs locally.

## Architecture

```mermaid
flowchart LR
    UI["React + Vite + Tailwind\n(localhost:5173)"] -->|/api proxy| API["Spring Boot 3 REST API\n(localhost:8080)"]
    API --> SVC["Services\nTrade · Recon · Holding · CorporateAction"]
    SVC --> JPA["Spring Data JPA + Flyway\n(V1 schema, V2 seed, V3 sample CAs, V4 holidays)"]
    JPA --> DB["H2 File Database\nPostgreSQL Mode (./data/tradedesk)"]
```

## Features

- **Dashboard**: Summary metrics, account balances, recent trades and active breaks.
- **Trades**:
  - Book trades through a form or CSV upload, with row-level accept/reject reporting.
  - Field validation, duplicate trade reference checks and overselling checks.
  - T+1 settlement skips weekends