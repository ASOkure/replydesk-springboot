package com.mantletechsolutions.replydesk.auth;

import com.mantletechsolutions.replydesk.shared.BusinessId;
import com.mantletechsolutions.replydesk.shared.Db;
import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Users, login sessions and password reset links. Sessions and links are stored only as SHA-256 hashes. */
@Repository
public class AuthRepository {
    private final JdbcClient db;

    public AuthRepository(JdbcClient db) { this.db = db; }

    public record User(long id, long businessId, String email, String password) {}

    public record SessionUser(long userId, long businessId, String email, String tokenHash) {}

    public Optional<User> userByEmail(String email) {
        return db.sql("SELECT id, business_id, email, password FROM users WHERE email = ?").param(email)
                .query((rs, n) -> new User(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4))).optional();
    }

    public boolean emailTaken(String email) {
        return db.sql("SELECT count(*) FROM users WHERE email = ?").param(email).query(Integer.class).single() > 0;
    }

    public long createUser(BusinessId b, String email, String passwordHash) {
        return db.sql("INSERT INTO users(business_id, email, password) VALUES (?, ?, ?) RETURNING id")
                .params(b.value(), email, passwordHash).query(Long.class).single();
    }

    public void setPassword(long userId, String passwordHash) {
        db.sql("UPDATE users SET password = ? WHERE id = ?").params(passwordHash, userId).update();
    }

    public void createSession(String tokenHash, long userId, Instant expires) {
        db.sql("INSERT INTO sessions(token_hash, user_id, expires) VALUES (?, ?, ?)").params(tokenHash, userId, Db.ts(expires)).update();
    }

    public Optional<SessionUser> sessionUser(String tokenHash) {
        return db.sql("SELECT u.id, u.business_id, u.email, s.token_hash FROM sessions s JOIN users u ON u.id = s.user_id WHERE s.token_hash = ? AND s.expires > ?")
                .params(tokenHash, Db.now())
                .query((rs, n) -> new SessionUser(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4))).optional();
    }

    public void deleteSession(String tokenHash) { db.sql("DELETE FROM sessions WHERE token_hash = ?").param(tokenHash).update(); }

    public void deleteSessions(long userId) { db.sql("DELETE FROM sessions WHERE user_id = ?").param(userId).update(); }

    public void createReset(String tokenHash, long userId, Instant expires) {
        db.sql("DELETE FROM resets WHERE user_id = ?").param(userId).update();
        db.sql("INSERT INTO resets(token_hash, user_id, expires) VALUES (?, ?, ?)").params(tokenHash, userId, Db.ts(expires)).update();
    }

    /** Uses up a reset link: it works once, and only before it expires. */
    public Optional<Long> useReset(String tokenHash) {
        return db.sql("DELETE FROM resets WHERE token_hash = ? AND expires > ? RETURNING user_id").params(tokenHash, Db.now())
                .query(Long.class).optional();
    }

    public void deleteResets(long userId) { db.sql("DELETE FROM resets WHERE user_id = ?").param(userId).update(); }
}
