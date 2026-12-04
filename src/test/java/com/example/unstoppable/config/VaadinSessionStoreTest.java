package com.example.unstoppable.config;

import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.WrappedSession;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;

class VaadinSessionStoreTest {

    private final MutableClock clock = new MutableClock();
    private final VaadinSessionStore store = new VaadinSessionStore(clock);

    @Test
    void keepsSessionOutOfTheHttpSessionAndReloadsItByToken() {
        FakeHttpSession httpSession = new FakeHttpSession();
        VaadinSession session = openSession();

        store.store(session, httpSession);

        Object token = httpSession.getAttribute(VaadinSessionStore.SESSION_KEY_ATTRIBUTE);
        assertNotNull(token, "a small token attribute identifies the Vaadin session");
        assertEquals(Set.of(VaadinSessionStore.SESSION_KEY_ATTRIBUTE), httpSession.getAttributeNames(),
                "the Vaadin session itself must never be an HTTP session attribute");
        assertSame(session, store.load(httpSession));
    }

    @Test
    void handsOutOneStableLockPerHttpSession() {
        FakeHttpSession first = new FakeHttpSession();
        FakeHttpSession second = new FakeHttpSession();

        assertSame(store.lock(first), store.lock(first),
                "Vaadin locks and unlocks the same instance within and across requests");
        assertNotSame(store.lock(first), store.lock(second),
                "two HTTP sessions must never share a lock");
        assertNull(first.getAttribute(VaadinSessionStore.SESSION_KEY_ATTRIBUTE + ".lock"),
                "the lock must not be an HTTP session attribute: Spring Session would clone it");
    }

    @Test
    void returnsNullWithoutTokenSoVaadinBuildsAFreshUi() {
        assertNull(store.load(new FakeHttpSession()));
    }

    @Test
    void separatesSessionsThatShareTheStore() {
        FakeHttpSession first = new FakeHttpSession();
        FakeHttpSession second = new FakeHttpSession();
        VaadinSession firstSession = openSession();
        VaadinSession secondSession = openSession();

        store.store(firstSession, first);
        store.store(secondSession, second);

        assertSame(firstSession, store.load(first));
        assertSame(secondSession, store.load(second));
        assertEquals(2, store.size());
    }

    @Test
    void reloadsTheSameTokenOnEveryStore() {
        FakeHttpSession httpSession = new FakeHttpSession();
        store.store(openSession(), httpSession);
        Object token = httpSession.getAttribute(VaadinSessionStore.SESSION_KEY_ATTRIBUTE);

        store.store(openSession(), httpSession);

        assertSame(token, httpSession.getAttribute(VaadinSessionStore.SESSION_KEY_ATTRIBUTE));
        assertEquals(1, store.size());
    }

    @Test
    void removeForgetsTheSessionAndItsToken() {
        FakeHttpSession httpSession = new FakeHttpSession();
        store.store(openSession(), httpSession);

        store.remove(httpSession);

        assertNull(store.load(httpSession));
        assertNull(httpSession.getAttribute(VaadinSessionStore.SESSION_KEY_ATTRIBUTE));
        assertEquals(0, store.size());
    }

    @Test
    void abandonedSessionsArePurgedOnceTheirHttpSessionWouldHaveExpired() {
        FakeHttpSession httpSession = new FakeHttpSession();
        httpSession.setMaxInactiveInterval(60);
        store.store(openSession(), httpSession);

        clock.advance(Duration.ofSeconds(61));

        assertNull(store.load(httpSession), "a session nobody touched must not stay in memory forever");
        assertEquals(0, store.size());
    }

    @Test
    void loadingASessionRefreshesItsWindow() {
        FakeHttpSession httpSession = new FakeHttpSession();
        httpSession.setMaxInactiveInterval(60);
        store.store(openSession(), httpSession);

        clock.advance(Duration.ofSeconds(50));
        assertNotNull(store.load(httpSession));

        clock.advance(Duration.ofSeconds(50));
        assertNotNull(store.load(httpSession), "activity must extend the in-memory window");
    }

    @Test
    void sessionsThatNeverExpireStay() {
        FakeHttpSession httpSession = new FakeHttpSession();
        httpSession.setMaxInactiveInterval(-1);
        store.store(openSession(), httpSession);

        clock.advance(Duration.ofDays(3650));

        assertNotNull(store.load(httpSession));
    }

    private static VaadinSession openSession() {
        return mock(VaadinSession.class);
    }

    private static final class MutableClock extends Clock {

        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private static final class FakeHttpSession implements WrappedSession {

        private final Map<String, Object> attributes = new LinkedHashMap<>();
        private String id = "session-" + System.nanoTime();
        private int maxInactiveInterval = 3600;

        @Override
        public int getMaxInactiveInterval() {
            return maxInactiveInterval;
        }

        @Override
        public Object getAttribute(String name) {
            return attributes.get(name);
        }

        @Override
        public void setAttribute(String name, Object value) {
            attributes.put(name, value);
        }

        @Override
        public Set<String> getAttributeNames() {
            return Set.copyOf(attributes.keySet());
        }

        @Override
        public void invalidate() {
            attributes.clear();
        }

        @Override
        public String getId() {
            return id;
        }

        @Override
        public long getCreationTime() {
            return 0;
        }

        @Override
        public long getLastAccessedTime() {
            return 0;
        }

        @Override
        public boolean isNew() {
            return false;
        }

        @Override
        public void removeAttribute(String name) {
            attributes.remove(name);
        }

        @Override
        public void setMaxInactiveInterval(int interval) {
            this.maxInactiveInterval = interval;
        }
    }
}
