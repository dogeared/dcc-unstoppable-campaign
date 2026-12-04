package com.example.unstoppable.config;

import com.vaadin.flow.spring.VaadinConfigurationProperties;
import jakarta.servlet.MultipartConfigElement;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;

class VaadinSessionConfigurationTest {

    @Test
    void replacesTheDefaultVaadinServletWithTheInMemoryOne() {
        VaadinSessionConfiguration configuration = new VaadinSessionConfiguration();

        @SuppressWarnings("unchecked")
        ObjectProvider<MultipartConfigElement> multipartConfig = mock(ObjectProvider.class);
        ServletRegistrationBean<?> registration = configuration.vaadinServletRegistration(
                multipartConfig,
                new VaadinConfigurationProperties(),
                mock(WebApplicationContext.class),
                new VaadinSessionStore());

        assertInstanceOf(InMemoryVaadinSpringServlet.class, registration.getServlet(),
                "Spring Session must not serialize the Vaadin UI tree");
        assertEquals("/vaadinServlet/*", String.join(",", registration.getUrlMappings()),
                "root mapping keeps Vaadin's servlet path and forwarding controller");
    }
}
