package com.example.unstoppable.config;

import com.vaadin.flow.spring.RootMappedCondition;
import com.vaadin.flow.spring.SpringBootAutoConfiguration;
import com.vaadin.flow.spring.SpringServlet;
import com.vaadin.flow.spring.VaadinConfigurationProperties;
import jakarta.servlet.MultipartConfigElement;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.WebApplicationContext;

/**
 * Registers Vaadin with our own servlet so the {@code VaadinSession} lives in
 * {@link VaadinSessionStore} rather than in the Spring Session HTTP session.
 *
 * <p>Declaring this registration replaces the default
 * {@code servletRegistrationBean} from Vaadin's auto-configuration, so the
 * mapping, push path and multipart setup are delegated to Vaadin's own
 * helper.
 */
@Configuration(proxyBeanMethods = false)
public class VaadinSessionConfiguration {

    @Bean
    ServletRegistrationBean<SpringServlet> vaadinServletRegistration(
            ObjectProvider<MultipartConfigElement> multipartConfig,
            VaadinConfigurationProperties configurationProperties,
            WebApplicationContext context,
            VaadinSessionStore sessionStore) {
        boolean rootMapping = RootMappedCondition.isRootMapping(configurationProperties.getUrlMapping());
        SpringServlet servlet = new InMemoryVaadinSpringServlet(context, rootMapping, sessionStore);
        return SpringBootAutoConfiguration.configureServletRegistrationBean(
                multipartConfig, configurationProperties, servlet);
    }
}
