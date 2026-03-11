package com.poc.solaceoteljmsjakarta.Config;

import jakarta.jms.ConnectionFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.config.DefaultJmsListenerContainerFactory;
import org.springframework.jms.connection.CachingConnectionFactory;
import org.springframework.jms.core.JmsTemplate;

@Configuration
public class JmsConfig {

    @Value("${app.jms.pub-sub-domain}")
    private boolean pubSubDomain;

    private CachingConnectionFactory cachingConnectionFactory;

    private synchronized CachingConnectionFactory getCachingConnectionFactory(ConnectionFactory connectionFactory) {
        if (this.cachingConnectionFactory == null) {
            this.cachingConnectionFactory = new CachingConnectionFactory(connectionFactory);
            this.cachingConnectionFactory.setSessionCacheSize(10);
        }
        return this.cachingConnectionFactory;
    }

    @Bean
    public JmsTemplate jmsTemplate(ConnectionFactory connectionFactory) {
        JmsTemplate jmsTemplate = new JmsTemplate(getCachingConnectionFactory(connectionFactory));
        jmsTemplate.setPubSubDomain(pubSubDomain);
        return jmsTemplate;
    }

    @Bean
    public DefaultJmsListenerContainerFactory jmsListenerContainerFactory(ConnectionFactory connectionFactory) {
        DefaultJmsListenerContainerFactory factory = new DefaultJmsListenerContainerFactory();
        factory.setConnectionFactory(getCachingConnectionFactory(connectionFactory));
        factory.setPubSubDomain(pubSubDomain);
        return factory;
    }
}
