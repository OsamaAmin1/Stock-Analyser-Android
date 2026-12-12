package com.stockanalyser.privateapp;

/** Product policy: no user-selected historical window; all authorized daily history. */
final class HistoryPolicy {
    static final String RANGE="all_available";
    static final String INTERVAL="1D";
    private HistoryPolicy(){}
    static String coverage(boolean verifiedSourceBoundary) {
        return verifiedSourceBoundary ? "provider_boundary_verified" : "partial_unverified";
    }
    static String displayCoverage(boolean verifiedSourceBoundary) {
        return verifiedSourceBoundary ? "Provider boundary verified" : "Partial — earliest available date not verified";
    }
    /**
     * Candidate request for a separately authorized, documented historical data API.
     * EODHD documents no from/to bounds as full history available to the account.
     * No credential, network request, source switch, or entitlement assertion here.
     */
    static String eodhdRequestPath(String ticker) {
        if(ticker==null||!ticker.matches("[A-Z0-9]{1,16}"))throw new IllegalArgumentException("Invalid registered ticker");
        return "/api/eod/"+ticker+".EGX?period=d&fmt=json&order=a";
    }
}
