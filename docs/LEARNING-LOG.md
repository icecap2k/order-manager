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
