package com.mantletechsolutions.replydesk.shared;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** Small helpers for timestamptz columns. The API keeps sending times as milliseconds, as the Node app did. */
public final class Db {
    private Db() {}

    public static OffsetDateTime ts(Instant i) { return i == null ? null : OffsetDateTime.ofInstant(i, ZoneOffset.UTC); }

    public static OffsetDateTime now() { return ts(Instant.now()); }

    public static OffsetDateTime daysAgo(long days) { return ts(Instant.now().minusMillis(days * 86_400_000L)); }

    public static Instant instant(ResultSet rs, String col) throws SQLException {
        OffsetDateTime t = rs.getObject(col, OffsetDateTime.class);
        return t == null ? null : t.toInstant();
    }

    public static Long millis(ResultSet rs, String col) throws SQLException {
        Instant i = instant(rs, col);
        return i == null ? null : i.toEpochMilli();
    }
}
