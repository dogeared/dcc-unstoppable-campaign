package com.example.unstoppable.config;

import com.vaadin.flow.function.DeploymentConfiguration;
import com.vaadin.flow.server.ServiceException;
import com.vaadin.flow.server.VaadinServletService;
import com.vaadin.flow.spring.SpringServlet;
import org.springframework.context.ApplicationContext;

/**
 * Vaadin servlet that uses {@link InMemoryVaadinServletService} so the UI tree
 * is never written to the (serialized) HTTP session.
 *
 * @see VaadinSessionStore
 */
public class InMemoryVaadinSpringServlet extends SpringServlet {

    private final transient ApplicationContext applicationContext;
    private final transient VaadinSessionStore sessionStore;

    public InMemoryVaadinSpringServlet(ApplicationContext context, boolean rootMapping,
            VaadinSessionStore sessionStore) {
        super(context, rootMapping);
        this.applicationContext = context;
        this.sessionStore = sessionStore;
    }

    @Override
    protected VaadinServletService createServletService(DeploymentConfiguration deploymentConfiguration)
            throws ServiceException {
        InMemoryVaadinServletService service = new InMemoryVaadinServletService(
                this, deploymentConfiguration, applicationContext, sessionStore);
        service.init();
        return service;
    }
}
