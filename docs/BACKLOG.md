# Backlog – Order Manager

Stack: Java 21, Spring Boot 4.1 (Maven), luego Python/FastAPI y Angular. Arquitectura DDD/hexagonal:
`domain` (sin Spring) → `application` (casos de uso + puertos) → `infrastructure` (adaptadores).

Estado: ✅ hecho · 🔄 en curso · ⬜ pendiente

## Épica 0 – Setup
- ✅ T0.1 JDK 21 (Homebrew `openjdk@21`; SDKMAN no soporta el bash 3.2 de macOS). `export JAVA_HOME=/opt/homebrew/opt/openjdk@21`
- ✅ T0.2 Proyecto Spring Initializr (web, validation, actuator), `./mvnw test` verde
- ✅ T0.3 Backlog y `git init`

## Épica 1 – Dominio y TDD
- ✅ T1.1 `Money`: record inmutable, BigDecimal escala 2, misma moneda, no negativo, suma y multiplicación
- ✅ T1.2 `OrderLine`: cantidad > 0, subtotal
- ✅ T1.3 `Order`: añadir/quitar líneas, total, sin duplicados, máx. 20 líneas, solo editable en CREATED
- ✅ T1.4 `OrderStatus`: CREATED→CONFIRMED→SHIPPED, CANCELLED; `DomainException`

## Épica 2 – Casos de uso (Mockito)
- ✅ T2.1 Puerto `OrderRepository`
- ✅ T2.2 CreateOrder, AddLineToOrder, ConfirmOrder, CancelOrder, GetOrder, ListOrders
- ✅ T2.3 `InMemoryOrderRepository`

## Épica 3 – API REST
- ✅ T3.1 Controller + DTOs + mapper
- ✅ T3.2 Wiring `@Configuration`, perfiles
- ✅ T3.3 Bean Validation + `@ControllerAdvice` (ProblemDetail)
- ✅ T3.4 `@WebMvcTest` + `@SpringBootTest`
- ✅ T3.5 OpenAPI (springdoc)

## Épica 4 – Persistencia
- ✅ T4.1 JPA + H2, adaptador `JpaOrderRepository`
- ✅ T4.2 `@DataJpaTest`, N+1
- ✅ T4.3 Testcontainers + Postgres + docker-compose (perfil `postgres`; ver LEARNING-LOG para Rancher Desktop)
- ✅ T4.4 JaCoCo (informe en `target/site/jacoco`, mínimo 90 % de líneas en `./mvnw verify`)

## Épica D – Guía web (VitePress en `docs/`)
- ✅ D.1 Andamiaje: VitePress, código incrustado desde los ficheros reales, Mermaid, `docs:check`
- ✅ D.2 Capítulos 0 y 1: introducción y proyecto (`pom.xml`, configuración)
- ✅ D.3 Capítulo 2: dominio con TDD (6 páginas)
- ✅ D.4 Capítulo 3: casos de uso (4 páginas)
- ✅ D.5 Capítulo 4: API REST (6 páginas)
- ✅ D.6 Capítulo 5: persistencia (6 páginas)
- ✅ D.7 Capítulo 6 (refactor de paquetes) y apéndices (glosario, incidentes, preguntas de repaso)

## Futuro
E5 Python/FastAPI ✅ (`risk-service/`: POST /risk/assess, 18 tests pytest) · E6 Angular ✅ (`frontend/`: lista, detalle, formulario reactivo, riesgo; 23 tests Vitest; proxy a :8080) · E7 Integración ✅: cliente HTTP Java → Python (`GET /orders/{id}/risk`), contrato OpenAPI compartido (`contract/openapi.json`, test de contrato, tipos de Angular generados; 108 tests Java) y Docker Compose con los 4 servicios. CI en GitHub Actions ✅ (repo privado icecap2k/order-manager, verde; publish-images sin probar). Pendiente: contrato Java ↔ Python automático, healthchecks de backend/frontend
