package com.poc.solaceoteljmsjakarta.Config;

import jakarta.jms.ConnectionFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.config.DefaultJmsListenerContainerFactory;
import org.springframework.jms.core.JmsTemplate;

@Configuration
public class JmsConfig {

    // The Solace ConnectionFactory is auto-configured by the starter.
    // We can customize the JmsTemplate if needed, or just let Spring Boot handle
    // it.

    @Value("${app.jms.pub-sub-domain}")
    private boolean pubSubDomain;

    @Bean
    public JmsTemplate jmsTemplate(ConnectionFactory connectionFactory) {
        JmsTemplate jmsTemplate = new JmsTemplate(connectionFactory);
        // Ensure we are using PubSubDomain = false for Queues (standard point to point)
        // or true for Topics. For this Request-Reply POC, Queue is typical.
        jmsTemplate.setPubSubDomain(pubSubDomain);
        return jmsTemplate;
    }

    @Bean
    public DefaultJmsListenerContainerFactory jmsListenerContainerFactory(ConnectionFactory connectionFactory) {
        DefaultJmsListenerContainerFactory factory = new DefaultJmsListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setPubSubDomain(pubSubDomain);
        return factory;
    }
}
