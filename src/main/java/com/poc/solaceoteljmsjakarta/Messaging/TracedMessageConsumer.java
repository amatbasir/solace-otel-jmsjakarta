package com.poc.solaceoteljmsjakarta.Messaging;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.TextMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import org.springframework.jms.core.JmsTemplate;

import com.solace.opentelemetry.javaagent.jms.SolaceJmsW3CTextMapGetter;
import com.solace.opentelemetry.javaagent.jms.SolaceJmsW3CTextMapSetter;

@Component
public class TracedMessageConsumer {

    @Autowired
    private Tracer tracer;

    @Autowired
    private OpenTelemetry openTelemetry;

    // Use Solace Getter
    private static final SolaceJmsW3CTextMapGetter getter = new SolaceJmsW3CTextMapGetter();

    // Use Solace Setter for reply
    private static final SolaceJmsW3CTextMapSetter setter = new SolaceJmsW3CTextMapSetter();

    @Autowired
    private JmsTemplate jmsTemplate;

    @JmsListener(destination = "${app.destination.name}")
    public void handleMessage(Message message) throws JMSException {
        // Extract context
        Context extractedContext = openTelemetry.getPropagators().getTextMapPropagator()
                .extract(Context.current(), message, getter);

        Span span = tracer.spanBuilder("process-request")
                .setSpanKind(SpanKind.CONSUMER)
                .setParent(extractedContext) // Link to the remote parent
                .startSpan();

        try (Scope scope = span.makeCurrent()) {
            if (message instanceof TextMessage) {
                TextMessage textMessage = (TextMessage) message;
                String text = textMessage.getText();
                span.setAttribute("message.content", text);
                span.setAttribute("messaging.system", "jms");
                try {
                    if (message.getJMSDestination() != null) {
                        span.setAttribute("messaging.destination", message.getJMSDestination().toString());
                    } else {
                        span.setAttribute("messaging.destination", "request/topic");
                    }
                } catch (JMSException e) {
                    span.setAttribute("messaging.destination", "request/topic");
                }
                span.setAttribute("messaging.destination_kind", "topic");
                span.setAttribute("messaging.operation", "process");

                try {
                    if (message.getJMSMessageID() != null)
                        span.setAttribute("messaging.message_id", message.getJMSMessageID());
                    if (message.getJMSCorrelationID() != null) {
                        span.setAttribute("messaging.conversation_id", message.getJMSCorrelationID());
                        span.setAttribute("correlation_id", message.getJMSCorrelationID());
                    }
                } catch (JMSException e) {
                    // ignore
                }

                String responseText = "Processed: " + text;

                // Send Reply
                if (message.getJMSReplyTo() != null) {
                    jmsTemplate.send(message.getJMSReplyTo(), session -> {
                        TextMessage replyMsg = session.createTextMessage(responseText);
                        replyMsg.setJMSCorrelationID(message.getJMSCorrelationID());

                        // Inject context into reply
                        openTelemetry.getPropagators().getTextMapPropagator().inject(Context.current(), replyMsg,
                                setter);

                        return replyMsg;
                    });
                    span.setAttribute("reply.sent", true);
                } else {
                    System.out.println("No JMSReplyTo header found");
                }

            } else {
                System.out.println("Unknown message type");
            }
        } catch (Throwable t) {
            span.recordException(t);
            if (t instanceof JMSException) {
                throw (JMSException) t;
            }
            if (t instanceof RuntimeException) {
                throw (RuntimeException) t;
            }
            if (t instanceof Error) {
                throw (Error) t;
            }
            throw new RuntimeException("Unexpected exception", t);
        } finally {
            span.end();
        }
    }
}
