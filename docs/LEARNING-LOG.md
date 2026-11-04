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
