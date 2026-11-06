# `Money`: el dinero no es un `double`

> **Objetivo de esta página:** entender por qué el dinero necesita su propia clase, y leer `Money` línea a línea: el primer *value object* del proyecto y la mejor puerta de entrada a los `record` de Java.

## El problema

En JavaScript, `0.1 + 0.2` da `0.30000000000000004`. En Java, con `double`, pasa lo mismo. Con dinero, esos céntimos fantasma son inaceptables. Hay dos soluciones habituales: guardar céntimos como enteros, o usar un tipo decimal exacto. Java trae uno: **`BigDecimal`**.

Pero un `BigDecimal` suelto sigue siendo peligroso: no sabe en qué moneda está (¿10 euros o 10 dólares?), se puede quedar con decimales de más y tiene un comportamiento de igualdad traicionero. Por eso envolvemos todo en una clase propia, `Money`, que **hace imposible representar un importe inválido**.

::: tip Si vienes de TypeScript
Piensa en un tipo `Money` inmutable con `readonly amount` y `readonly currency`, cuyos métodos devuelven siempre un `Money` nuevo. La diferencia es que en Java se escribe en una línea gracias a `record`.
:::

## Qué es un *value object*

Un **value object** es un objeto sin identidad propia que se define por su **valor**: dos billetes de 10 € son intercambiables. Tiene tres rasgos:

- Es **inmutable**: una vez creado, no cambia (las operaciones devuelven un objeto nuevo).
- Se **compara por valor**: `10,00 € == 10,00 €` aunque sean dos objetos distintos.
- Se **valida al nacer**: nunca existe uno inválido.

## El código, por tramos

### El `record` y su constructor compacto

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/shared/Money.java#L12-L21{12,14,17,20}

- **L12** — `public record Money(BigDecimal amount, Currency currency)`: un **`record`** es una clase de datos inmutable. Esta única línea hace que el compilador genere por ti los campos privados y `final`, el constructor, los accesores `amount()` y `currency()`, y los métodos `equals`, `hashCode` y `toString`. Los dos componentes entre paréntesis son todo lo que define a un `Money`.
- **L14** — `public Money {`: el **constructor compacto**. No lleva paréntesis ni parámetros (ya están en la cabecera del record) y se ejecuta **antes** de asignar los campos. Es el sitio para validar y normalizar.
- **L15-L16** — `Objects.requireNonNull(x, "nombre")` lanza una `NullPointerException` con ese mensaje si el valor es `null`. Java no tiene `strictNullChecks`: cualquier referencia puede ser nula, así que se comprueba a mano.
- **L17-L19** — `amount.signum()` devuelve -1, 0 o 1 según el signo. Si es negativo, se lanza `IllegalArgumentException` con un mensaje que concatena el valor con `+`. No hay importes negativos.
- **L20** — `amount = amount.setScale(2, RoundingMode.HALF_UP);` reasigna el **parámetro** antes de que se guarde en el campo: así lo que queda almacenado siempre tiene exactamente **2 decimales**, redondeados "de colegio" (`HALF_UP`: 1,005 → 1,01). Esto no es un capricho: lo explica la sección de trampas más abajo.

### Las fábricas estáticas: `of` y `zero`

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/shared/Money.java#L23-L29{23,24,27,28}

- **L23** — `public static Money of(String amount, String currencyCode)`: un método **estático** (se llama sobre la clase: `Money.of(...)`) que sirve de atajo. Recibe cadenas, que es lo cómodo en tests y en la API.
- **L24** — `new BigDecimal(amount)` construye el decimal **desde una cadena** (nunca desde un `double`: `new BigDecimal(0.1)` arrastraría el error de coma flotante). `Currency.getInstance(currencyCode)` convierte `"EUR"` en un objeto `Currency`, y lanza `IllegalArgumentException` si el código no existe.
- **L27** — `zero(Currency currency)`: el importe cero en la moneda indicada.
- **L28** — Usa la constante `BigDecimal.ZERO`. Pasa por el constructor, así que se normaliza a `0.00`.

### Las operaciones: `add` y `multiply`

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/shared/Money.java#L31-L41{31,32,33,36,37,40}

- **L31** — `add` devuelve un **`Money` nuevo**: no modifica el actual. Es lo que significa ser inmutable.
- **L32** — Antes de sumar comprueba que ambas monedas coinciden (el método está más abajo).
- **L33** — `amount.add(other.amount)`: `BigDecimal` también es inmutable y su `add` devuelve otro decimal. `other.amount` accede al campo directamente, algo permitido dentro de la propia clase. Al pasar por el constructor, el resultado se normaliza otra vez a 2 decimales.
- **L36** — `multiply(int quantity)`: multiplica el importe por una cantidad (precio unitario × unidades).
- **L37-L39** — Una cantidad negativa no tiene sentido: `IllegalArgumentException`. El cero sí es válido y da `0.00`.
- **L40** — `BigDecimal.valueOf(quantity)` convierte el `int` en `BigDecimal` para poder multiplicar.

### El método privado de apoyo

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/shared/Money.java#L43-L48{44,45}

- **L43** — `private void requireSameCurrency(Money other)`: un método auxiliar visible solo dentro de la clase.
- **L44** — `!currency.equals(other.currency)`: compara las monedas con **`.equals()`**, no con `==`, porque en objetos `==` compara identidad.
- **L45-L46** — Si difieren, `IllegalArgumentException` con las dos monedas en el mensaje. La instrucción ocupa dos líneas por legibilidad, pero es una sola.

## ¿Por qué así?

| Decisión | Alternativa descartada | Por qué |
|---|---|---|
| `BigDecimal` | `double` | Decimal exacto: sin céntimos fantasma |
| `record` | clase normal con getters | Inmutable y con `equals`/`hashCode` automáticos, en una línea |
| Validar en el constructor | Un método `validate()` aparte | Así es **imposible** crear un `Money` inválido |
| `add` devuelve un objeto nuevo | Mutar `this` | Un valor compartido que cambia por debajo causa errores muy difíciles de rastrear |
| `IllegalArgumentException` | `DomainException` | Un importe negativo es un **dato mal formado**, no una regla de negocio. Verás la diferencia en la [página de `Order`](./order) |

::: warning La trampa de `BigDecimal.equals`
`new BigDecimal("1.0").equals(new BigDecimal("1.00"))` es **`false`**: `equals` compara también la *escala* (los decimales), no solo el valor. Como el `equals` automático del `record` usa el de `BigDecimal`, sin la normalización de la línea 20 dos `Money` iguales de verdad no serían iguales. Normalizar a 2 decimales en el constructor lo arregla de raíz.
:::

## Sus tests

`MoneyTest` tiene 10 métodos de test y 14 casos en total (dos de ellos son parametrizados). Cada uno protege una línea concreta:

| Test | Qué demuestra |
|---|---|
| `normalizesAmountToTwoDecimals` | `10` se guarda como `10.00` (L20) |
| `roundsHalfUp` | `1.005` se redondea a `1.01` |
| `rejectsNegativeAmounts` | Un importe negativo lanza `IllegalArgumentException` (L17-L19) |
| `rejectsNulls` | `amount` o `currency` nulos lanzan `NullPointerException` (L15-L16) |
| `zeroIsZero` | `Money.zero` equivale a `Money.of("0", ...)` |
| `addsAmountsOfSameCurrency` | La suma funciona (3 casos) |
| `cannotAddDifferentCurrencies` | Sumar euros y dólares falla (L44-L46) |
| `multipliesByQuantity` | Precio × cantidad, incluido ×0 (3 casos) |
| `cannotMultiplyByNegativeQuantity` | Cantidad negativa falla (L37-L39) |
| `equalityIgnoresInputScale` | `1.0` y `1.00` son el mismo `Money` |

Dos de ellos merecen leerse con calma. El primero comprueba la normalización:

<<< @/../backend/src/test/java/com/plainconcepts/orders/domain/shared/MoneyTest.java#L17-L21{19,20}

- **L17** — `@Test`.
- **L18** — Nombre-frase del comportamiento.
- **L19** — `isEqualByComparingTo("10.00")` compara el **valor numérico** ignorando la escala: `10` y `10.00` valen lo mismo.
- **L20** — Y aquí se comprueba lo que realmente importa: que la escala sea exactamente 2. Las dos aserciones juntas dicen "vale diez, con dos decimales".

El segundo es un test **parametrizado**: el mismo test para varios datos.

<<< @/../backend/src/test/java/com/plainconcepts/orders/domain/shared/MoneyTest.java#L45-L49{45,46,48}

- **L45** — `@ParameterizedTest`: JUnit ejecutará este método una vez por cada caso, y los mostrará por separado en el informe. Es el `it.each` de Jest.
- **L46** — `@CsvSource({...})`: cada cadena es un caso, con los valores separados por comas: `"1.10,2.20,3.30"` significa a=1.10, b=2.20, esperado=3.30. Son tres casos, incluyendo el borde `0 + 0` y uno donde el redondeo importa (`99.99 + 0.01`).
- **L47** — Los parámetros llegan como `String` (JUnit los convierte desde el texto).
- **L48** — Suma dos `Money` y comprueba el resultado con `isEqualTo`, que usa el `equals` del record. Funciona porque `Money` está normalizado.

El último caso de `equalityIgnoresInputScale` demuestra la trampa de antes:

<<< @/../backend/src/test/java/com/plainconcepts/orders/domain/shared/MoneyTest.java#L70-L74{73}

- **L70-L71** — `@Test` y su nombre.
- **L73** — `Money.of("1.0", "EUR")` es igual a `Money.of("1.00", "EUR")`. Sin la normalización de la línea 20, este test fallaría: es el que protege esa decisión de diseño.

## Para comprobar lo que has entendido

::: details 1. ¿Por qué no usar `double` para el dinero?
Porque la coma flotante no representa exactamente los decimales (`0.1 + 0.2 != 0.3`). Con dinero aparecen céntimos fantasma. `BigDecimal` es un decimal exacto.
:::

::: details 2. ¿Qué devuelve `Money.of("2.345", "EUR").amount()`?
`2.35`. El constructor normaliza a 2 decimales con `HALF_UP` (el 5 sube).
:::

::: details 3. ¿Por qué `add` devuelve un `Money` nuevo en lugar de modificar el actual?
Porque `Money` es inmutable. Si cambiara por dentro, cualquier otro código que lo compartiera vería el cambio sin esperarlo.
:::

::: details 4. ¿Por qué un importe negativo lanza `IllegalArgumentException` y no `DomainException`?
Porque es un dato mal formado (un argumento inválido), no una regla de negocio sobre el estado de un pedido. Las dos excepciones se explican en la página de `Order`.
:::
