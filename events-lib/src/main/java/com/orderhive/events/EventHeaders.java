package com.orderhive.events;

public final class EventHeaders {
    private EventHeaders() {}

    public static final String EVENT_ID    = "X-Event-Id";
    public static final String EVENT_TYPE  = "X-Event-Type";
    public static final String OCCURRED_AT = "X-Occurred-At";
    public static final String TRACE_ID    = "X-Trace-Id";
    public static final String SCHEMA_VERSION = "X-Schema-Version";
}
