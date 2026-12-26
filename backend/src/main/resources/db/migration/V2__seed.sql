-- Seed reference data: accounts & securities (no CUSIP, no coupons)
INSERT INTO accounts (account_code, account_name, account_type, currency, status) VALUES
    ('ACC-1001', 'Meridian Equity Desk',   'HOUSE',   'USD', 'ACTIVE'),
    ('ACC-1002', 'Northstar Pension Fund', 'CLIENT',  'USD', 'ACTIVE'),
    ('ACC-1003', 'Harbor Endowment Trust', 'CLIENT',  'USD', 'ACTIVE'),
    ('ACC-1004', 'Clearview Custody Pool', 'CUSTODY', 'USD', 'ACTIVE');

INSERT INTO securities (symbol, isin, name, asset_class, currency, last_price, active) VALUES
    ('AAPL', 'US0378331005', 'Apple Inc.',                  'EQUITY', 'USD', 242.500000, TRUE),
    ('MSFT', 'US5949181045', 'Microsoft Corporation',       'EQUITY', 'USD', 422.100000, TRUE),
    ('NVDA', 'US67066G1040', 'NVIDIA Corporation',          'EQUITY', 'USD', 136.800000, TRUE),
    ('JPM',  'US46625H1005', 'JPMorgan Chase & Co.',        'EQUITY', 'USD', 245.000000, TRUE),
    ('SPY',  'US78462F1030', 'SPDR S&P 500 ETF Trust',      'ETF',    'USD', 595.400000, TRUE),
    ('TLT',  'US4642874329', 'iShares 20+ Year Treasury',   'BOND',   'USD',  92.250000, TRUE);

-- Seed settled trades (all T+1 business days, skipping weekends).
-- Holdings and cash_ledger are derived strictly from these settled trades below.
INSERT INTO trades (
    trade_ref, account_id, security_id, side, quantity, price, fees, gross_amount, net_amount,
    counterparty, trade_date, settlement_date, status, settled_at, notes
) VALUES
    ('TRD-20261215-0001', (SELECT id FROM accounts WHERE account_code='ACC-1001'), (SELECT id FROM securities WHERE symbol='AAPL'),
     'BUY',  200.0000, 220.000000, 12.50, 44000.00, 44012.50, 'Goldman Sachs',  DATE '2026-12-15', DATE '2026-12-16', 'SETTLED', TIMESTAMP '2026-12-16 14:00:00', 'Initial AAPL lot'),
    ('TRD-20261217-0002', (SELECT id FROM accounts WHERE account_code='ACC-1001'), (SELECT id FROM securities WHERE symbol='AAPL'),
     'BUY',  100.0000, 235.000000,  8.00, 23500.00, 23508.00, 'Morgan Stanley', DATE '2026-12-17', DATE '2026-12-18', 'SETTLED', TIMESTAMP '2026-12-18 14:00:00', 'Add-on AAPL lot'),
    ('TRD-20261221-0003', (SELECT id FROM accounts WHERE account_code='ACC-1001'), (SELECT id FROM securities WHERE symbol='AAPL'),
     'SELL',  50.0000, 240.000000,  6.00, 12000.00, 11994.00, 'Citadel Sec',    DATE '2026-12-21', DATE '2026-12-22', 'SETTLED', TIMESTAMP '2026-12-22 14:00:00', 'Trim AAPL position'),
    ('TRD-20261216-0004', (SELECT id FROM accounts WHERE account_code='ACC-1001'), (SELECT id FROM securities WHERE symbol='MSFT'),
     'BUY',   80.0000, 415.500000, 10.00, 33240.00, 33250.00, 'JP Morgan Sec',  DATE '2026-12-16', DATE '2026-12-17', 'SETTLED', TIMESTAMP '2026-12-17 14:00:00', 'Core MSFT holding'),
    ('TRD-20261218-0005', (SELECT id FROM accounts WHERE account_code='ACC-1002'), (SELECT id FROM securities WHERE symbol='AAPL'),
     'BUY',    5.0000, 230.000000,  2.00,  1150.00,  1152.00, 'Barclays Cap',   DATE '2026-12-18', DATE '2026-12-21', 'SETTLED', TIMESTAMP '2026-12-21 14:00:00', 'Fri trade settling Mon (T+1)'),
    ('TRD-20261218-0006', (SELECT id FROM accounts WHERE account_code='ACC-1002'), (SELECT id FROM securities WHERE symbol='NVDA'),
     'BUY',  150.0000, 132.400000,  9.50, 19860.00, 19869.50, 'Goldman Sachs',  DATE '2026-12-18', DATE '2026-12-21', 'SETTLED', TIMESTAMP '2026-12-21 14:00:00', 'Fri trade settling Mon (T+1)'),
    ('TRD-20261222-0007', (SELECT id FROM accounts WHERE account_code='ACC-1003'), (SELECT id FROM securities WHERE symbol='JPM'),
     'BUY',  120.0000, 241.250000, 11.00, 28950.00, 28961.00, 'Morgan Stanley', DATE '2026-12-22', DATE '2026-12-23', 'SETTLED', TIMESTAMP '2026-12-23 14:00:00', 'Financials sleeve'),
    ('TRD-20261222-0008', (SELECT id FROM accounts WHERE account_code='ACC-1003'), (SELECT id FROM securities WHERE symbol='SPY'),
     'BUY',   60.0000, 590.000000, 14.00, 35400.00, 35414.00, 'Virtu Financial',DATE '2026-12-22', DATE '2026-12-23', 'SETTLED', TIMESTAMP '2026-12-23 14:00:00', 'Index benchmark ETF'),
    ('TRD-20261223-0009', (SELECT id FROM accounts WHERE account_code='ACC-1004'), (SELECT id FROM securities WHERE symbol='TLT'),
     'BUY',  200.0000,  91.750000,  7.50, 18350.00, 18357.50, 'JP Morgan Sec',  DATE '2026-12-23', DATE '2026-12-24', 'SETTLED', TIMESTAMP '2026-12-24 14:00:00', 'Duration hedge');

-- Open (unsettled) trades so pending positions appear in Trade Blotter and Holdings
INSERT INTO trades (
    trade_ref, account_id, security_id, side, quantity, price, fees, gross_amount, net_amount,
    counterparty, trade_date, settlement_date, status, settled_at, notes
) VALUES
    ('TRD-20261224-0010', (SELECT id FROM accounts WHERE account_code='ACC-1001'), (SELECT id FROM securities WHERE symbol='MSFT'),
     'BUY',   25.0000, 418.000000,  5.00, 10450.00, 10455.00, 'Citadel Sec',    DATE '2026-12-24', DATE '2026-12-25', 'MATCHED', NULL, 'Matched pending MSFT buy'),
    ('TRD-20261225-0011', (SELECT id FROM accounts WHERE account_code='ACC-1002'), (SELECT id FROM securities WHERE symbol='NVDA'),
     'SELL',  20.0000, 135.000000,  4.00,  2700.00,  2696.00, 'Barclays Cap',   DATE '2026-12-25', DATE '2026-12-28', 'BOOKED',  NULL, 'Fri trade settling Mon (T+1)');

-- Derive holdings strictly from settled trades (plus pending_qty from BOOKED/MATCHED trades)
INSERT INTO holdings (account_id, security_id, settled_qty, pending_qty, avg_cost, updated_at)
SELECT
    t.account_id,
    t.security_id,
    COALESCE(SUM(CASE
        WHEN t.status = 'SETTLED' AND t.side = 'BUY'  THEN t.quantity
        WHEN t.status = 'SETTLED' AND t.side = 'SELL' THEN -t.quantity
        ELSE 0
    END), 0) AS settled_qty,
    COALESCE(SUM(CASE
        WHEN t.status IN ('BOOKED', 'MATCHED') AND t.side = 'BUY'  THEN t.quantity
        WHEN t.status IN ('BOOKED', 'MATCHED') AND t.side = 'SELL' THEN -t.quantity
        ELSE 0
    END), 0) AS pending_qty,
    CASE
        WHEN SUM(CASE WHEN t.status = 'SETTLED' AND t.side = 'BUY' THEN t.quantity ELSE 0 END) > 0
        THEN ROUND(
            SUM(CASE WHEN t.status = 'SETTLED' AND t.side = 'BUY' THEN t.gross_amount ELSE 0 END)
            / SUM(CASE WHEN t.status = 'SETTLED' AND t.side = 'BUY' THEN t.quantity ELSE 0 END),
            6
        )
        ELSE 0
    END AS avg_cost,
    CURRENT_TIMESTAMP
FROM trades t
WHERE t.status IN ('SETTLED', 'BOOKED', 'MATCHED')
GROUP BY t.account_id, t.security_id;

-- Derive cash_ledger strictly from settled trades (no deposits/withdrawals)
INSERT INTO cash_ledger (
    account_id, entry_type, currency, amount, value_date, reference_type, reference_id, description
)
SELECT
    t.account_id,
    'TRADE_SETTLEMENT',
    a.currency,
    CASE WHEN t.side = 'BUY' THEN -t.net_amount ELSE t.net_amount END,
    t.settlement_date,
    'TRADE',
    t.id,
    CONCAT(t.side, ' ', CAST(t.quantity AS VARCHAR), ' ', s.symbol, ' @ ', CAST(t.price AS VARCHAR), ' (', t.trade_ref, ')')
FROM trades t
JOIN accounts a ON a.id = t.account_id
JOIN securities s ON s.id = t.security_id
WHERE t.status = 'SETTLED'
ORDER BY t.settlement_date, t.id;
