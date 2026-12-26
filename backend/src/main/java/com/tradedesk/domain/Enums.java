package com.tradedesk.domain;

public class Enums {
    public enum AccountType { HOUSE, CLIENT, CUSTODY }
    public enum AccountStatus { ACTIVE, FROZEN, CLOSED }
    public enum AssetClass { EQUITY, BOND, ETF }
    public enum TradeSide { BUY, SELL }
    public enum TradeStatus { BOOKED, MATCHED, SETTLED, FAILED, CANCELLED }
    public enum CashEntryType { TRADE_SETTLEMENT, DIVIDEND, FRACTIONAL_CASH, CA_REVERSAL, FEE, ADJUSTMENT }
    public enum ReferenceType { TRADE, CORPORATE_ACTION, BREAK, ADJUSTMENT }
    public enum BreakType { MISSING_INTERNAL, MISSING_BROKER, QUANTITY_MISMATCH, PRICE_MISMATCH, TRADE_MISMATCH }
    public enum BreakSeverity { LOW, MEDIUM, HIGH }
    public enum BreakStatus { OPEN, INVESTIGATING, RESOLVED, WAIVED }
    public enum CorporateActionType { DIVIDEND, STOCK_SPLIT, BONUS_ISSUE }
    public enum CorporateActionStatus { ANNOUNCED, APPLIED, REVERSED, CANCELLED }
    public enum ApplicationEntryKind { APPLY, REVERSAL }
}
