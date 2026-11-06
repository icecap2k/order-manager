# Learning log

## Dudas para el equipo
- ¿Maven o Gradle en el proyecto real? ¿Java 17 o 21?
- ¿Persistencia: JPA o jOOQ/JDBC?

## Por ticket: qué he entendido
(se rellena al cerrar cada ticket)

### Épica 1 – Dominio
- `final` ≈ `readonly` (la referencia no se reasigna, el contenido de una lista sí puede mutar).
- `static final` = constante de clase. Constructor privado + factoría estática (`Order.create`) controla cómo nace un objeto (el id lo genera la clase).
- `record` = value object inmutable con equals/hashCode/toString/accesores gratis; el constructor compacto valida y normaliza.
- `==` compara referencias; para valores `.equals()`. Excepción: enums, donde `==` es lo idiomático.
- `BigDecimal` para dinero; `equals` compara escala, por eso `Money` normaliza a 2 decimales.
- `Collections.unmodifiableList` evita que se salten las invariantes del aggregate root.
- `enum` con métodos + `switch` expresión sin `default` = el compilador exige exhaustividad.

### Épica 2 – Casos de uso
- Puerto (`interface OrderRepository`) vive en `application`; el adaptador (`InMemoryOrderRepository`) en `infrastructure`. La dependencia apunta hacia dentro.
- Un caso de uso orquesta: cargar → llamar al dominio → guardar. Las reglas de negocio no se repiten aquí.
- Mockito: `@Mock` crea un doble del puerto, `verify(...)` comprueba interacciones, `never()` que no se guardó si hubo error.
- El `Order.create` genera siempre un id nuevo; en Épica 4 hará falta una factoría `restore(...)` para rehidratar desde BD.

### Épica 3 – API REST
- `@RestController` + `@RequestMapping` ≈ controller de NestJS/Express; el controller solo traduce HTTP ↔ caso de uso. Nada de reglas aquí.
- DTOs como `record` separados del dominio; `OrderMapper` traduce en los dos sentidos. Así cambiar el JSON no toca `Order` y viceversa.
- `@Configuration` + `@Bean` = composition root. Los casos de uso no llevan `@Service`; se registran a mano en `OrdersConfig`. `@Profile("memory")` elige el adaptador.
- Dos tipos de error: entrada mal formada (Bean Validation → 400) vs operación no permitida en el estado actual (`DomainException` → 409). 404 si no existe.
- `@RestControllerAdvice` centraliza el mapeo excepción → `ProblemDetail` (RFC 9457).
- `@WebMvcTest` carga solo la capa web (rápido, casos de uso con `@MockitoBean`); `@SpringBootTest` + `@AutoConfigureMockMvc` carga todo. En Boot 4 estas anotaciones viven en `org.springframework.boot.webmvc.test.autoconfigure`.
- springdoc 3.x para Spring Boot 4; Swagger UI en `/swagger-ui`, JSON en `/v3/api-docs`.
- Los tests con MockMvc no levantan servidor real: conviene probar también con `curl` contra `spring-boot:run`.

### Épica 4 – Persistencia (T4.1, T4.2, T4.4)
- El dominio no lleva anotaciones JPA: `OrderEntity`/`OrderLineEntity` son un modelo de persistencia aparte (como los DTOs) y `JpaOrderRepository` traduce en ambos sentidos.
- `Order.restore(...)` reconstruye una orden existente. Pasa las líneas por `addLine` mientras está en CREATED y fija el estado al final: los datos de la BD cumplen las mismas reglas que los nuevos.
- Con BD, `findById` devuelve un objeto nuevo: si no llamas a `save` tras modificar, el cambio se pierde (por eso los casos de uso siempre guardan).
- Se cambia de adaptador con el perfil: `spring.profiles.active=jpa` (el `default=memory` solo vale si no hay ninguno activo). `JpaOrderApiIntegrationTest` hereda los tests e2e y los repite contra JPA.
- N+1: cargar N órdenes y tocar sus líneas lazy = 1 + N consultas. `@EntityGraph(attributePaths = "lines")` lo reduce a 1. Se mide con `Statistics.getPrepareStatementCount()` de Hibernate; quitando el EntityGraph el test pasa de 1 a 4 consultas.
- `@DataJpaTest` = solo JPA + H2, cada test en una transacción con rollback. Hay que hacer `flush()` + `clear()` para que la siguiente lectura vaya de verdad a la BD y no a la caché de primer nivel.
- JaCoCo: el único código sin cubrir es el `main()` de `OrdersApplication`. 100 % en dominio (líneas y ramas).


### Épica 4 – Postgres real (T4.3)
- Dos formas de usar Postgres: `docker compose up -d` + `./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres` (la app real), y Testcontainers (un Postgres desechable por clase de test).
- `spring.profiles.group.postgres=jpa`: activar `postgres` activa también `jpa`, así basta un solo flag. `application-postgres.properties` solo contiene la conexión.
- Verificado a mano: crear y confirmar una orden, parar la app, arrancarla de nuevo y la orden sigue ahí (con el perfil `memory` se perdería).
- Los tests de Postgres **heredan** los de H2 (`PostgresJpaOrderRepositoryTest extends JpaOrderRepositoryTest`): mismo contrato, otra base de datos. `@ServiceConnection` conecta el contenedor al DataSource sin escribir URLs.
- `@Testcontainers(disabledWithoutDocker = true)`: sin Docker se saltan y el build sigue verde. Peligro: un verde con `Skipped: 12` no ha probado nada. Mirar siempre ese número.
- Rancher Desktop: Testcontainers solo lo encuentra con las dos variables (probado: con solo `DOCKER_HOST` se saltan los 12 tests):
  `export DOCKER_HOST=unix://$HOME/.rd/docker.sock TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock`
- Rancher reenvía los puertos al Mac con ~3 s de retraso, y el log "ready" de Postgres sale antes. Solución: `Wait.forListeningPort()` (comprueba el puerto desde fuera) en `PostgresContainers`.
- `ddl-auto=create-drop` en tests con contenedor: al cerrar la JVM Hibernate intenta borrar las tablas con el contenedor ya parado y Hikari espera su `connectionTimeout` (30 s). Con `create` desaparece (suite de 44 s a 15 s).
- Incidente de entorno: Rancher no arrancaba por un `lima/0/vz.pid` obsoleto cuyo PID había reutilizado otro proceso; se arregló borrando ese archivo.

### Estructura de paquetes (refactor tras la Épica 4)
- Convención Java: `groupId` = dominio de la organización al revés (`com.plainconcepts`), y el paquete base = groupId + contexto (`com.plainconcepts.orders`). `com.example` es solo el relleno de Spring Initializr.
- Cada carpeta dentro de `src/main/java` es un paquete: el `package` de cada archivo debe coincidir con su ruta, y por eso un renombrado toca todos los archivos.

```
com.plainconcepts.orders
├── OrdersApplication              (raíz del escaneo de Spring: todo lo demás cuelga de aquí)
├── domain
│   ├── order                      agregado: Order, OrderLine, OrderStatus
│   └── shared                     piezas genéricas: Money, DomainException
├── application                    casos de uso + OrderNotFoundException
│   └── port                       OrderRepository (puerto de salida)
└── infrastructure
    ├── web (+ dto)                adaptador de entrada: controller, mapper, errores
    ├── persistence
    │   ├── jpa                    adaptador JPA: entidades, Spring Data, JpaOrderRepository
    │   └── memory                 adaptador en memoria
    └── config                     OrdersConfig (cableado), OpenApiConfig
```

- `domain.order` agrupa lo que forma el agregado; `domain.shared` es lo reutilizable entre agregados (en DDD, "shared kernel"). Las clases que antes compartían paquete sin importarse (`Order` ↔ `Money`/`DomainException`) ahora se importan de forma explícita.
- Los dos adaptadores del mismo puerto (`jpa`, `memory`) viven al mismo nivel; antes el de memoria estaba suelto.
- Los tests replican exactamente la estructura de `main` (mismos paquetes).
- Variantes habituales que NO hemos usado por tamaño: `application.order` / `domain.customer`... al tener varios agregados; nombrar `adapter.in.web` / `adapter.out.persistence` (hexagonal estricto); o poner la interfaz del repositorio en `domain` (DDD clásico) en vez de en `application` (hexagonal). Son convenciones de equipo: conviene preguntar cuál se usa.

### Guía web (docs/)
- La guía didáctica del proyecto vive en `docs/` (VitePress): `cd docs && npm install && npm run docs:dev` → http://localhost:5173. Explica cada fichero de producción línea a línea, con respuestas HTTP, SQL y salidas de `psql` capturadas de la aplicación real.
- El código no se copia: se lee de los ficheros reales con `<<< @/../backend/...#L13-L18{14,16}`. `npm run docs:check -- --strict` falla si algún tramo deja de existir o si queda código de producción sin mostrar (ahora: 100 %).
- Estructura: introducción, proyecto, dominio, casos de uso, API REST, persistencia, refactor de paquetes y apéndices (glosario, incidentes, preguntas de repaso).
