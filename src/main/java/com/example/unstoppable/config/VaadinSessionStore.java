package com.example.unstoppable.config;

import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.WrappedSession;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Keeps the live {@link VaadinSession} (and therefore the whole UI tree) and
 * its session lock in this JVM instead of serializing them into the HTTP
 * session.
 *
 * <p>Vaadin views and dialogs hold references to Spring beans such as
 * {@code CampaignService}, which Spring exposes as CGLIB proxies that cannot be
 * serialized. Spring Session JDBC serializes every HTTP session attribute on
 * each request, so storing the Vaadin session there made every UIDL request
 * fail with {@code NotSerializableException} right after login.
 *
 * <p>The lock has to live here too: Spring Session deserializes a fresh copy of
 * every attribute on each request, so a lock stored in the HTTP session would
 * be a new instance per request while Vaadin insists on locking and unlocking
 * the same instance.
 *
 * <p>Only a small random token is written to the HTTP session. Spring Session
 * still persists the token (and the Spring Security context) in Postgres, so a
 * signed-in user survives a restart or a deploy. The Vaadin UI state itself
 * lives here, so after a restart the token resolves to nothing and Vaadin
 * builds a fresh UI for the still-authenticated user.
 */
@Component
public class VaadinSessionStore {

    /** Name of the only Vaadin-owned attribute left in the HTTP session. */
    static final String SESSION_KEY_ATTRIBUTE = VaadinSessionStore.class.getName() + ".session-key";

    private static final long PURGE_INTERVAL_MILLIS = 60_000L;

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();
    private final Clock clock;

    private volatile long nextPurgeAt;

    public VaadinSessionStore() {
        this(Clock.systemUTC());
    }

    VaadinSessionStore(Clock clock) {
        this.clock = clock;
    }

    /**
     * Returns the lock that guards the given HTTP session, creating it on first
     * use. Vaadin calls this far more often than {@link #load}, and expects the
     * same instance for the whole life of the session.
     */
    Lock lock(WrappedSession httpSession) {
        purgeExpired();
        return entry(httpSession).lock;
    }

    /**
     * Associates the given Vaadin session with the HTTP session, creating the
     * token attribute on first use.
     */
    void store(VaadinSession session, WrappedSession httpSession) {
        purgeExpired();
        Entry entry = entry(httpSession);
        entry.session = session;
        entry.expiresAt = expiresAt(httpSession);
    }

    /**
     * Looks up the Vaadin session that belongs to the HTTP session, or
     * {@code null} when there is none (for example after a restart).
     *
     * <p>Must not touch any {@link VaadinSession} state here: this runs before
     * Vaadin acquires the session lock, and every session accessor checks that
     * lock.
     */
    VaadinSession load(WrappedSession httpSession) {
        purgeExpired();
        String token = currentToken(httpSession);
        if (token == null) {
            return null;
        }
        Entry entry = entries.get(token);
        if (entry == null || entry.session == null) {
            return null;
        }
        if (entry.expiresAt <= clock.millis()) {
            entries.remove(token);
            return null;
        }
        entry.expiresAt = expiresAt(httpSession);
        return entry.session;
    }

    /** Forgets the Vaadin session bound to the HTTP session. */
    void remove(WrappedSession httpSession) {
        String token = currentToken(httpSession);
        if (token != null) {
            entries.remove(token);
        }
        httpSession.removeAttribute(SESSION_KEY_ATTRIBUTE);
    }

    /** Visible for tests: number of Vaadin sessions currently held in memory. */
    int size() {
        return entries.size();
    }

    private Entry entry(WrappedSession httpSession) {
        Entry entry = entries.computeIfAbsent(token(httpSession), key -> new Entry());
        entry.expiresAt = expiresAt(httpSession);
        return entry;
    }

    private String token(WrappedSession httpSession) {
        String token = currentToken(httpSession);
        if (token != null) {
            return token;
        }
        String created = UUID.randomUUID().toString();
        httpSession.setAttribute(SESSION_KEY_ATTRIBUTE, created);
        return created;
    }

    private String currentToken(WrappedSession httpSession) {
        Object value = httpSession.getAttribute(SESSION_KEY_ATTRIBUTE);
        return value instanceof String token ? token : null;
    }

    private long expiresAt(WrappedSession httpSession) {
        int intervalSeconds = httpSession.getMaxInactiveInterval();
        if (intervalSeconds <= 0) {
            return Long.MAX_VALUE;
        }
        return clock.millis() + intervalSeconds * 1000L;
    }

    /**
     * Drops sessions whose HTTP session expired without an explicit
     * invalidation, so the map cannot grow forever. Runs at most once a minute
     * and never touches an entry that is currently in use.
     */
    private void purgeExpired() {
        long now = clock.millis();
        if (now < nextPurgeAt) {
            return;
        }
        nextPurgeAt = now + PURGE_INTERVAL_MILLIS;
        for (Iterator<Map.Entry<String, Entry>> iterator = entries.entrySet().iterator(); iterator.hasNext();) {
            Entry entry = iterator.next().getValue();
            if (entry.expiresAt <= now && !entry.lock.isLocked()) {
                iterator.remove();
            }
        }
    }

    private static final class Entry {

        private final ReentrantLock lock = new ReentrantLock();

        private VaadinSession session;

        private long expiresAt;
    }
}
