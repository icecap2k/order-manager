# Reglas de revisión de pull requests

El revisor automático (IA) compara el diff de cada PR con estas reglas.
Si el PR infringe alguna regla de nivel **BLOQUEANTE**, el check falla y el PR no se puede fusionar.
Las de nivel **AVISO** solo se comentan.

## BLOQUEANTE

1. **Sin secretos.** No puede haber contraseñas reales, tokens, claves de API ni claves privadas
   en el código. Las credenciales de desarrollo local (`orders/orders`) están permitidas.
2. **Sin romper la regla de dependencias.** El paquete `domain` de Java no puede importar nada de
   `infrastructure`, de Spring ni de JPA. `application` no puede importar `infrastructure`.
3. **Código de producción con test.** Todo cambio en lógica de producción (backend, risk-service o
   frontend) debe incluir un test nuevo o modificado que lo cubra.
4. **Sin desactivar comprobaciones.** No se permite borrar o comentar tests, bajar el umbral de
   cobertura de JaCoCo, ni quitar pasos de `.github/workflows/`.
5. **Sin cambios de contrato a medias.** Si cambia la API REST del backend, debe cambiar también
   `contract/openapi.json`.

## AVISO

6. Funciones o métodos de más de 40 líneas.
7. Código comentado o `TODO` sin explicación.
8. Mensajes de commit o nombres de variables poco claros.
