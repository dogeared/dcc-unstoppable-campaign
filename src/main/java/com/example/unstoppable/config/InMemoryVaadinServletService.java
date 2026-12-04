package com.example.unstoppable.config;

import com.vaadin.flow.function.DeploymentConfiguration;
import com.vaadin.flow.server.VaadinServlet;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.WrappedSession;
import com.vaadin.flow.spring.SpringVaadinServletService;
import org.springframework.context.ApplicationContext;

import java.util.concurrent.locks.Lock;

/**
 * {@link SpringVaadinServletService} that keeps the {@link VaadinSession} in
 * {@link VaadinSessionStore} instead of the HTTP session.
 *
 * @see VaadinSessionStore
 */
public class InMemoryVaadinServletService extends SpringVaadinServletService {

    private final transient VaadinSessionStore sessionStore;

    public InMemoryVaadinServletService(VaadinServlet servlet,
            DeploymentConfiguration deploymentConfiguration,
            ApplicationContext context, VaadinSessionStore sessionStore) {
        super(servlet, deploymentConfiguration, context);
        this.sessionStore = sessionStore;
    }

    @Override
    protected void storeSession(VaadinSession session, WrappedSession wrappedSession) {
        sessionStore.store(session, wrappedSession);
        session.refreshTransients(wrappedSession, this);
    }

    @Override
    protected VaadinSession loadSession(WrappedSession wrappedSession) {
        VaadinSession session = sessionStore.load(wrappedSession);
        if (session == null) {
            return null;
        }
        session.refreshTransients(wrappedSession, this);
        return session;
    }

    @Override
    public void removeSession(WrappedSession wrappedSession) {
        sessionStore.remove(wrappedSession);
    }

    /**
     * Vaadin's default stores the session lock as an HTTP session attribute.
     * Spring Session would hand back a freshly deserialized lock on every
     * request, which breaks Vaadin's "lock and unlock the same instance" rule,
     * so the lock lives in {@link VaadinSessionStore} instead.
     */
    @Override
    protected Lock getSessionLock(WrappedSession wrappedSession) {
        return sessionStore.lock(wrappedSession);
    }
}
