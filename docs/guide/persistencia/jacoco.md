# Cobertura con JaCoCo

> **Objetivo de esta página:** entender qué mide la cobertura de código, leer los números reales del proyecto, ver cómo la regla del 90 % hace fallar el build, y aprender por qué un 100 % no garantiza buenos tests.

## Qué es la cobertura

Cuando ejecutas los tests, algunas líneas del código se ejecutan y otras no. La **cobertura** es el porcentaje de líneas que sí se ejecutaron. **JaCoCo** (*Java Code Coverage*) la mide enganchándose a la JVM mientras corren los tests, y produce un informe.

Hay varios contadores. Los dos que usamos:

| Contador | Qué cuenta |
|---|---|
| **Líneas** | Cuántas líneas de código se ejecutaron en algún test |
| **Ramas** | Cuántos *caminos* de cada decisión se recorrieron: las dos salidas de un `if`, cada `case` de un `switch` |

::: tip Si vienes de TypeScript
Es lo mismo que `jest --coverage` (con Istanbul): un porcentaje de líneas y de ramas cubiertas. La diferencia es solo la herramienta.
:::

## Los números reales del proyecto

Esto es lo que midió JaCoCo en una ejecución completa (`./mvnw clean verify`, con Docker: 99 tests, 0 saltados):

| Paquete | Líneas | Ramas |
|---|:---:|:---:|
| `application` | 37 / 37 | — |
| `domain.order` | 64 / 64 | 31 / 31 |
| `domain.shared` | 19 / 19 | 6 / 6 |
| `infrastructure.config` | 15 / 15 | — |
| `infrastructure.persistence.jpa` | 38 / 38 | — |
| `infrastructure.persistence.memory` | 6 / 6 | — |
| `infrastructure.web` | 39 / 39 | — |
| `infrastructure.web.dto` | 5 / 5 | — |
| (raíz: `OrdersApplication`) | 1 / 3 | — |
| **Total** | **224 / 226 (99,1 %)** | **37 / 37 (100 %)** |

Dos observaciones:

- **Las dos líneas que faltan** son las de `main` en `OrdersApplication`: la que arranca Spring y la de salida. Ningún test llama a `main` (los tests arrancan Spring por su cuenta), y es lo esperable.
- **Las ramas solo aparecen en el dominio.** Un guion significa "no hay decisiones que contar": solo el dominio tiene `if`s y `switch`es de verdad. Los casos de uso y los controllers no toman decisiones; solo orquestan y traducen. Es otra confirmación del diseño.

## Dónde ver el informe

Tras `./mvnw test` o `./mvnw verify`, el informe queda en `backend/target/site/jacoco/index.html`. Ábrelo en el navegador:

```bash
open backend/target/site/jacoco/index.html
```

Muestra una tabla por paquete y, al entrar en una clase, **el código con colores**: verde (línea ejecutada), rojo (no ejecutada) y amarillo (una decisión con solo una de sus ramas recorrida). Mirar el rojo es la forma más rápida de encontrar código sin probar.

## La regla que hace fallar el build

El `pom.xml` incluye una comprobación en la fase `verify`, que ya vimos en su página:

<<< @/../backend/pom.xml#L125-L145{127,134,137,138,139}

La regla dice: sobre todo el proyecto (`BUNDLE`), la ratio de líneas cubiertas (`LINE`, `COVEREDRATIO`) debe ser al menos `0.90`. ¿Funciona de verdad? Para comprobarlo, se subió el mínimo a `1.00` temporalmente (valor imposible, con 224 de 226 líneas) y se ejecutó `./mvnw verify`. El resultado real:

```text
Rule violated for bundle orders: lines covered ratio is 0.99, but expected minimum is 1.00
BUILD FAILURE
```

El build **falla**, y dice exactamente por qué. (Después se restauró el `0.90`.) La regla es una red de seguridad: si alguien añade código nuevo sin tests y la cobertura cae por debajo del 90 %, el build se rompe.

::: info `test` frente a `verify`
Recuerda que el informe se genera en la fase `test`, pero la regla solo se aplica en `verify`. `./mvnw test` te enseña los números; `./mvnw verify` hace cumplir el mínimo.
:::

## Lo que un 100 % no te dice

Esta es la lección más importante de la página. **Cubierta** significa que un test *ejecutó* la línea, no que *comprobara* que hace lo correcto. El propio proyecto tiene ejemplos concretos:

| Situación real | Cobertura | ¿Detectada? |
|---|:---:|---|
| Quitar `@EntityGraph` de `findAll` (el N+1) | **100 %** | Solo por el test que cuenta consultas. Todos los demás siguen en verde |
| `Objects.requireNonNull` del constructor de `Order` | **100 %** | Ningún test le pasa `null`: la línea se ejecuta siempre, pero nunca falla |
| Quitar `repository.save(order)` de `ConfirmOrder` | **100 %** | Con el repositorio en memoria, los tests de la API siguen en verde; solo lo detectan los tests con JPA y los que verifican la llamada |

En los tres casos, todas las líneas están "cubiertas" y aun así hay un fallo posible. Lo que descubrió cada uno no fue el porcentaje, sino **pensar qué puede ir mal y romperlo a propósito**, como hemos hecho a lo largo de esta guía en cada capítulo.

::: tip Una herramienta que automatiza ese ejercicio
Lo que hicimos a mano (cambiar una línea, ejecutar los tests y ver si alguno falla) se llama **mutation testing**, y existen herramientas que lo hacen solas, como **PIT** para Java. Miden algo que la cobertura no puede: no cuántas líneas se ejecutan, sino cuántos cambios en el código **detectan** tus tests. Es un siguiente paso natural, aunque no lo hemos añadido a este proyecto.
:::

## Para comprobar lo que has entendido

::: details 1. ¿Qué diferencia hay entre cobertura de líneas y de ramas?
La de líneas cuenta cuántas líneas se ejecutaron. La de ramas cuenta cuántos caminos de cada decisión se recorrieron: en un `if`, tanto el caso verdadero como el falso. Una línea con un `if` puede estar ejecutada y tener solo una de sus dos ramas cubierta.
:::

::: details 2. Ejecutas `./mvnw test` con la cobertura por debajo del 90 % y el build pasa. ¿Por qué?
Porque la regla del 90 % está atada a la fase `verify`, y `test` termina antes. Con `./mvnw verify` el build fallaría.
:::

::: details 3. El informe dice 100 % de cobertura. ¿Significa que los tests son buenos?
No. Solo significa que cada línea se ejecutó en algún test, no que se comprobara su resultado. Pueden existir errores (un N+1, un `save` olvidado) en código plenamente cubierto.
:::

::: details 4. ¿Por qué las ramas aparecen solo en el dominio?
Porque es el único sitio con decisiones (`if`, `switch`). Los casos de uso, los controllers y los adaptadores solo orquestan o traducen y no ramifican, así que no hay ramas que contar.
:::
