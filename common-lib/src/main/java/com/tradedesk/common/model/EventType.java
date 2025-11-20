package com.tradedesk.common.model;

/**
 * Enumeration of all event types in the platform.
 * Supports 30M+ events/day with categorization for processing optimization.
 */
public enum EventType {
    // RTB Events
    AD_REQUEST,
    BID_REQUEST,
    BID_RESPONSE,

    // Engagement Events
    IMPRESSION,
    CLICK,
    CONVERSION,

    // Quality Events
    VIEWABILITY,
    BRAND_SAFETY,

    // Attribution Events
    ATTRIBUTION_UPDATE,

    // System Events
    FRAUD_DETECTION,
    BUDGET_UPDATE,
    CACHE_REFRESH
}
