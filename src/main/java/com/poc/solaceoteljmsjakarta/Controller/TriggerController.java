package com.poc.solaceoteljmsjakarta.Controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.poc.solaceoteljmsjakarta.Messaging.TracedMessageProducer;

@RestController
public class TriggerController {

    @Autowired
    private TracedMessageProducer producer;

    @GetMapping("/trigger")
    public String trigger(@RequestParam(defaultValue = "Hello Solace") String message) {
        String correlationId = producer.sendRequest(message);
        return "Request initiated with Correlation ID: " + correlationId;
    }
}
