# Solace OTEL JMS POC

This Proof of Concept (POC) demonstrates **Distributed Tracing** with **Solace PubSub+** using **OpenTelemetry (OTEL)**.

It showcases a full **Request-Reply** flow over JMS Topics, with **Context Propagation** ensuring that spans from the Application (Producer, Consumer, Reply Consumer) and the Solace Broker are all linked into a single, cohesive trace.

## Features
-   **Spring Boot + Solace JMS**: Uses the official starter.
-   **Async Request-Reply**: Uses dynamic topics for replies (`reply/topic/{UUID}`).
-   **OpenTelemetry Instrumentation**:
    -   Manual tracing for fine-grained control.
    -   **Solace OTEL Integration (`solace-opentelemetry-jms-integration`)**: Uses `SolaceJmsW3CTextMapSetter` and `Getter` to ensure the Solace Broker can correlate its own spans with the application's trace.
-   **Jaeger Export**: Spans are exported via OTLP to a local Jaeger instance for visualization.

## Architecture Flow
1.  **Trigger**: User sends HTTP GET to `/trigger`.
2.  **Producer**:
    -   Starts `send-request` span.
    -   Injects OTEL context into JMS message (using Solace format).
    -   Sends "Ping" to `request/topic`.
3.  **Solace Broker**: Receives message, recognizes trace context, creates its own span (if configured), and routes to queue.
4.  **Consumer**:
    -   Extracts OTEL context.
    -   Starts `process-request` span (linked to `send-request`).
    -   Processes message.
    -   Sends "Pong" reply to dynamic reply topic.
    -   **Injects** current context into the reply message.
5.  **Reply Consumer**:
    -   Extracts OTEL context from reply.
    -   Starts `process-reply` span (linked to `process-request`).
    -   Logs completion.

---

## Step-by-Step Testing Guide

### 1. Environment Setup (Solace + OTEL + Jaeger)
Instead of running services individually, we recommend using the **Solace Distributed Tracing Demo** repository, which provides a pre-configured `docker-compose` environment with:
-   **Solace PubSub+ Broker**
-   **OpenTelemetry Collector**
-   **Jaeger**

Follow these steps:
1.  **Clone the infrastructure repository**:
    ```bash
    git clone https://github.com/TamimiGitHub/solace-dt-demo.git
    cd solace-dt-demo
    ```
2.  **Start the services**:
    ```bash
    docker-compose up -d
    ```
    *This starts the Solace Broker (ports 8080, 55555), OTEL Collector (4317), and Jaeger (16686).*

3.  **Verify Services**:
    -   **Solace Console**: [http://localhost:8080](http://localhost:8080) (User: `admin`, Pass: `admin`)
    -   **Jaeger UI**: [http://localhost:16686](http://localhost:16686)

> **Note**: This environment setup is based on the [Solace Codelabs: Distributed Tracing with OpenTelemetry](https://codelabs.solace.dev/codelabs/dt-otel/#0).

### 2. Configuration
The `application.properties` is pre-configured for this local setup. Verify `src/main/resources/application.properties`:

```properties
server.port=8081

# Solace Connection (Matches solace-dt-demo defaults)
solace.jms.host=tcp://localhost:55555
solace.jms.msgVpn=default
solace.jms.clientUsername=default
solace.jms.clientPassword=default

# OTEL Service Name
otel.service.name=solace-otel-poc
```

### 3. Build the Application
Run the following command to compile the project:

```bash
mvn clean compile
```

### 4. Run the Application
Start the Spring Boot service:

```bash
mvn spring-boot:run
```
*Wait for the application to start (look for `Started SolaceOtelPocApplication`).*

### 5. Trigger a Trace
Open a new terminal and send a request using `curl`:

```bash
curl "http://localhost:8081/trigger?message=FullTraceTest"
```

**Expected Output:**
```
Request initiated with Correlation ID: <UUID>
```

### 6. Verify Results

#### Application Logs
Check the terminal where `springboot:run` is running. You should see logs indicating flow:

```text
[DEBUG] Injecting traceparent=...
[DEBUG] Extracted traceparent=...
Received Async Reply: Processed: FullTraceTest ...
```

#### Jaeger UI
1.  Open your browser to [http://localhost:16686](http://localhost:16686).
2.  Select Service: `solace-otel-poc-jmsjakarta`.
3.  Click **Find Traces**.
4.  You should see a trace with **3 Spans**:
    *   `send-request`
    *   `process-request`
    *   `process-reply`
5.  Click on the trace to view the details. You will see the full timeline demonstrating the asynchronous request-reply flow.

---

### 7. Helper Scripts (Recommended)

We provide helper scripts to simplify building and testing.

#### **A. Build and Run**
Instead of manually running maven commands, use `build_and_run.sh`.
1.  Make the script executable (first time only):
    ```bash
    chmod +x build_and_run.sh
    ```
2.  Run the script:
    ```bash
    ./build_and_run.sh
    ```
    *This will clean, compile, and start the application. Wait until you see "Started SolaceOtelPocjmsjakartaApplication" (or similar).*

#### **B. Send Test Request**
To trigger the flow with a unique message:
1.  Make the script executable:
    ```bash
    chmod +x test_request.sh
    ```
2.  Run it:
    ```bash
    ./test_request.sh
    ```
    *This sends a request to `localhost:8081` and prints the confirmation.*

## Troubleshooting
-   **Broken Traces?**: Ensure `SolaceJmsW3CTextMapSetter` is used in the Producer and `TracedMessageConsumer` (for the reply).
-   **No Spans in Jaeger?**: Ensure Jaeger is running on port `4317` and `OtelConfig.java` points to `http://localhost:4317`.
-   **Connection Refused?**: Check your Solace Broker coordinates in `application.properties`.
