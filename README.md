# TradeDesk

TradeDesk is a small bank back-office web application for trade capture, settlement, position/cash tracking, broker CSV reconciliation, and corporate actions processing. It runs locally with no login and no Kafka.

## Architecture

```mermaid
flowchart LR
    UI["React + Vite + Tailwind\n(localhost:5173)"] -->|/api proxy| API["Spring Boot 3 REST API\n(localhost:8080)"]
    API --> SVC["Services\nTrade · Recon · Holding · CorporateAction"]
    SVC --> JPA["Spring Data JPA + Flyway\n(V1 schema, V2 seed, V3 sample CAs)"]
    JPA --> DB["H2 File Database\nPostgreSQL Mode (./data/tradedesk)"]
```

## Features Built

- **Dashboard**: Summary metrics (trades, open/settled counts, open breaks, settled market value, net trade cash), account balances, recent trades, and active breaks.
- **Trades**:
  - Book trades via form or bulk CSV upload (`POST /api/trades/upload`) with row-level accept/reject reporting.
  - Field validation, duplicate `trade_ref` checks (both inside the uploaded CSV and against the DB), and overselling checks (`settled_qty - open_pending_sell_qty`, including sequential intra-CSV sells).
  - T+1 settlement date calculation skipping weekends (Sat/Sun); explicit weekend settlement dates are rejected.
  - Trade lifecycle: `BOOKED` → `MATCHED` → `SETTLED` (or `FAILED` / `CANCELLED`). Settling updates `holdings` and writes append-only `TRADE_SETTLEMENT` entries to `cash_ledger`.
- **Holdings & Cash Ledger**:
  - View positions per account/symbol (settled, pending, pending sell, available to sell, avg cost, market value, unrealized P&L).
  - Holdings and initial cash ledger are seeded strictly from settled trades in `V2__seed.sql`.
  - Append-only `cash_ledger` viewer (no deposits, withdrawals, or coupons).
- **Breaks (Broker CSV Reconciliation)**:
  - Upload broker CSVs (`POST /api/reconciliation/broker-csv`) to flag `MISSING_INTERNAL`, `MISSING_BROKER`, `QUANTITY_MISMATCH`, `PRICE_MISMATCH`, and `TRADE_MISMATCH`.
  - Re-uploading updates existing open breaks instead of duplicating them.
  - Update break status (`OPEN`, `INVESTIGATING`, `RESOLVED`, `WAIVED`) and resolution notes (no manual break creation).
- **Corporate Actions**:
  - Supports `DIVIDEND`, `STOCK_SPLIT`, and `BONUS_ISSUE` (no coupons).
  - Record-date eligibility is calculated from settled trade history plus prior non-reversed corporate action deltas, not current `holdings.settled_qty`.
  - Uses exact `BigDecimal` arithmetic and `DECIMAL` columns: new total shares are floored first (`whole_share_delta = floor(new_total) - eligible_qty`), so fractional remainders are never negative.
  - Requires an explicit `cash_in_lieu_price` whenever any account has fractional shares (never defaults to `securities.last_price`).
  - Mandatory preview before applying and before reversing.
  - Database unique constraint `UNIQUE (corporate_action_id, account_id, entry_kind)` prevents applying or reversing the same action twice per account.
  - Reversal appends offsetting `REVERSAL` application rows and `CA_REVERSAL` cash ledger rows (linked via `reversal_of_id`) and is blocked if later active/settled trades or later applied corporate actions exist on that holding.

## Tech Stack

- **Backend**: Java 21, Spring Boot 3.4.5, Spring Data JPA, Flyway, Apache Commons CSV, H2 file database in PostgreSQL compatibility mode.
- **Frontend**: React 18, Vite 6, Tailwind CSS 4, Lucide icons.

## Setup & Run Commands

### 1. Backend

Run the packaged JAR (creates `./data/tradedesk.mv.db` and runs Flyway migrations `V1`–`V3` automatically):

```powershell
java -jar backend/target/tradedesk-backend-0.1.0.jar
```

- API: `http://localhost:8080/api`
- H2 Console: `http://localhost:8080/h2-console`
  - JDBC URL: `jdbc:h2:file:./data/tradedesk;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH`
  - User: `sa` | Password: *(blank)*

To rebuild/test from source (requires Maven 3.9+ and Java 21):

```powershell
mvn -f backend/pom.xml package
```

### 2. Frontend

```powershell
npm --prefix frontend install
npm --prefix frontend run dev
```

- UI: `http://localhost:5173` (Vite proxies `/api` to `http://localhost:8080`)
- Production build: `npm --prefix frontend run build`

### Sample Data

- `sample-data/trades-upload-sample.csv` — 2 valid rows (including Fri → Mon T+1) and 6 rejected validation cases.
- `sample-data/broker-recon-sample.csv` — matches, quantity mismatch, price mismatch, missing internal, and missing broker breaks.
- Sample corporate actions (`CA-2026-001` to `CA-2026-004`) are seeded as `ANNOUNCED` by `V3__sample_corporate_actions.sql`.

## Known Limitations

- No authentication, roles, or multi-user access control.
- No Kafka or external message/market-data feeds; reference `last_price` values are static seed data.
- T+1 weekend skipping covers Saturday/Sunday only (no exchange holiday calendar).
- No CRUD UI for creating/editing accounts or securities (seeded via Flyway).
- Break reconciliation uses broker trade CSVs only (no cash/position custodian feed recon).
- Reversing a corporate action is blocked when later trades or corporate actions exist on that holding; unwind newer events first.
