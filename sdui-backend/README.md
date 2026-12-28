# SDUI Backend (Spring Boot + Flowable)

Journey API for the `sdui-platform` React renderer. Flowable BPMN decides the next screen,
DMN decides routing, and this service validates everything the client sends.

## Run

Requires JDK 17+ and Maven 3.9+.

```bash
mvn test                  # unit + end-to-end tests (in-memory H2)
mvn spring-boot:run       # http://localhost:8080
