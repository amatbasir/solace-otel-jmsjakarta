package com.poc.solaceoteljmsjakarta.Messaging;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.TextMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.context.Context;

import com.solace.opentelemetry.javaagent.jms.SolaceJmsW3CTextMapGetter;

@Component
public class AsyncReplyConsumer {

    @Autowired
    private Tracer tracer;

    @Autowired
    private OpenTelemetry openTelemetry;

    // Use Solace Getter
    private static final SolaceJmsW3CTextMapGetter getter = new SolaceJmsW3CTextMapGetter();

    @JmsListener(destination = "reply/topic/>")
    public void receiveReply(Message message) {
        // Extract context
        Context extractedContext = openTelemetry.getPropagators().getTextMapPropagator()
                .extract(Context.current(), message, getter);

        Span span = tracer.spanBuilder("process-reply")
                .setSpanKind(SpanKind.CONSUMER) // Replies are consumed
                .setParent(extractedContext)
                .startSpan();

        try (Scope scope = span.makeCurrent()) {
            if (message instanceof TextMessage) {
                TextMessage textMessage = (TextMessage) message;
                try {
                    String text = textMessage.getText();
                    String correlationId = textMessage.getJMSCorrelationID();
                    span.setAttribute("reply.content", text);
                    span.setAttribute("messaging.system", "jms");
                    try {
                        if (message.getJMSDestination() != null) {
                            span.setAttribute("messaging.destination", message.getJMSDestination().toString());
                        } else {
                            span.setAttribute("messaging.destination", "reply/topic");
                        }
                    } catch (JMSException e) {
                        span.setAttribute("messaging.destination", "reply/topic");
                    }
                    span.setAttribute("messaging.destination_kind", "topic");
                    span.setAttribute("messaging.operation", "process");

                    if (correlationId != null) {
                        span.setAttribute("messaging.conversation_id", correlationId);
                    }
                    if (textMessage.getJMSMessageID() != null) {
                        span.setAttribute("messaging.message_id", textMessage.getJMSMessageID());
                    }

                    System.out.println("Received Async Reply: " + text + " [CorrelationID: " + correlationId + "]");
                } catch (JMSException e) {
                    span.recordException(e);
                    e.printStackTrace();
                }
            } else {
                System.out.println("Received non-text reply message");
            }
        } finally {
            span.end();
        }
    }
}
