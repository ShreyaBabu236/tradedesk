-- Sample ANNOUNCED corporate actions (no coupons; holdings remain derived strictly from settled trades).
INSERT INTO corporate_actions (
    action_ref, security_id, action_type, ex_date, record_date, pay_date,
    cash_rate, ratio_numerator, ratio_denominator, cash_in_lieu_price, status, description
) VALUES
    ('CA-2026-001',
     (SELECT id FROM securities WHERE symbol = 'AAPL'),
     'DIVIDEND', DATE '2026-12-22', DATE '2026-12-23', DATE '2026-12-29',
     0.500000, NULL, NULL, NULL, 'ANNOUNCED',
     'Q4 quarterly cash dividend ($0.50/share)'),
    ('CA-2026-002',
     (SELECT id FROM securities WHERE symbol = 'AAPL'),
     'STOCK_SPLIT', DATE '2026-12-28', DATE '2026-12-29', DATE '2026-12-30',
     NULL, 1.0000, 2.0000, NULL, 'ANNOUNCED',
     '1-for-2 reverse split (5 sh -> 2 sh + 0.5 cash; requires cash_in_lieu_price)'),
    ('CA-2026-003',
     (SELECT id FROM securities WHERE symbol = 'JPM'),
     'BONUS_ISSUE', DATE '2026-12-24', DATE '2026-12-28', DATE '2026-12-30',
     NULL, 1.0000, 5.0000, NULL, 'ANNOUNCED',
     '1-for-5 bonus issue (no fractional remainder on 120 sh)'),
    ('CA-2026-004',
     (SELECT id FROM securities WHERE symbol = 'SPY'),
     'BONUS_ISSUE', DATE '2026-12-24', DATE '2026-12-28', DATE '2026-12-30',
     NULL, 1.0000, 7.0000, 595.400000, 'ANNOUNCED',
     '1-for-7 bonus issue with fractional share cash-in-lieu');
