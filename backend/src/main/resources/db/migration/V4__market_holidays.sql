CREATE TABLE market_holidays (
    holiday_date DATE PRIMARY KEY,
    name VARCHAR(100) NOT NULL
);

INSERT INTO market_holidays (holiday_date, name) VALUES
('2027-01-01', 'New Year''s Day'),
('2027-01-18', 'Martin Luther King Jr. Day'),
('2027-02-15', 'Washington''s Birthday'),
('2027-03-26', 'Good Friday'),
('2027-05-31', 'Memorial Day'),
('2027-06-18', 'Juneteenth (observed)'),
('2027-07-05', 'Independence Day (observed)'),
('2027-09-06', 'Labor Day'),
('2027-11-25', 'Thanksgiving'),
('2027-12-24', 'Christmas (observed)');