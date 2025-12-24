package com.poc.solaceoteljmsjakarta.Messaging;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.Session;
import jakarta.jms.TextMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.core.MessageCreator;
import org.springframework.stereotype.Service;
import com.solace.opentelemetry.javaagent.jms.SolaceJmsW3CTextMapSetter;

@Service
public class TracedMessageProducer {

    @Autowired
    private JmsTemplate jmsTemplate;

    @Autowired
    private Tracer tracer;

    @Autowired
    private OpenTelemetry openTelemetry;

    @Value("${app.destination.name}")
    private String requestDestination;

    // Use Solace formatted setter
    private static final SolaceJmsW3CTextMapSetter setter = new SolaceJmsW3CTextMapSetter();

    public String sendRequest(String payload) {
        Span span = tracer.spanBuilder("send-request")
                .setSpanKind(SpanKind.PRODUCER)
                .startSpan();

        try (Scope scope = span.makeCurrent()) {
            String correlationId = java.util.UUID.randomUUID().toString();
            String replyTopic = "reply/topic/" + correlationId;

            jmsTemplate.send(requestDestination, new MessageCreator() {
                @Override
                public Message createMessage(Session session) throws JMSException {
                    TextMessage message = session.createTextMessage(payload);
                    message.setJMSCorrelationID(correlationId);
                    message.setJMSReplyTo(session.createTopic(replyTopic));

                    // Inject context using Solace setter
                    openTelemetry.getPropagators().getTextMapPropagator().inject(Context.current(), message, setter);
                    return message;
                }
            });

            span.setAttribute("messaging.system", "jms");
            span.setAttribute("messaging.destination", requestDestination);
            span.setAttribute("messaging.destination_kind", "topic");
            // NOTE: JMS Message ID is assigned by the broker/provider during send.
            // JmsTemplate doesn't return it easily, so we omit messaging.message_id for
            // now.
            // We rely on messaging.conversation_id (Solace Correlation ID) for tracing
            // flow.
            span.setAttribute("messaging.conversation_id", correlationId);

            span.setAttribute("solace.reply_to", replyTopic);

            return correlationId;

        } catch (Exception e) {
            span.recordException(e);
            throw new RuntimeException(e);
        } finally {
            span.end();
        }
    }
}
