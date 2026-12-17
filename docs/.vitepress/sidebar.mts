import type { DefaultTheme } from 'vitepress'

/** Menu lateral. Cada página nueva se añade aquí: un enlace roto hace fallar el build. */
export const sidebar: DefaultTheme.Sidebar = [
  {
    text: '0 · Introducción',
    items: [
      { text: 'Qué construimos', link: '/guide/intro/que-construimos' },
      { text: 'Cómo leer esta guía', link: '/guide/intro/como-leer-esta-guia' },
      { text: 'Requisitos y cómo ejecutarlo', link: '/guide/intro/requisitos-y-arranque' }
    ]
  },
  {
    text: '1 · El proyecto',
    items: [
      { text: 'Estructura del proyecto', link: '/guide/proyecto/estructura' },
      { text: 'pom.xml línea a línea', link: '/guide/proyecto/pom-xml' },
      { text: 'Configuración y perfiles', link: '/guide/proyecto/configuracion' }
    ]
  },
  {
    text: '2 · Dominio con TDD',
    items: [
      { text: 'TDD en la práctica', link: '/guide/dominio/tdd-en-la-practica' },
      { text: 'Money', link: '/guide/dominio/money' },
      { text: 'OrderLine', link: '/guide/dominio/order-line' },
      { text: 'OrderStatus', link: '/guide/dominio/order-status' },
      { text: 'Order y DomainException', link: '/guide/dominio/order' },
      { text: 'Los tests del dominio', link: '/guide/dominio/tests-del-dominio' }
    ]
  },
  {
    text: '3 · Casos de uso',
    items: [
      { text: 'Puertos y adaptadores', link: '/guide/casos-de-uso/puertos-y-adaptadores' },
      { text: 'Los seis casos de uso', link: '/guide/casos-de-uso/casos-de-uso' },
      { text: 'El repositorio en memoria', link: '/guide/casos-de-uso/repositorio-en-memoria' },
      { text: 'Mockito', link: '/guide/casos-de-uso/mockito' }
    ]
  },
  {
    text: '4 · API REST',
    items: [
      { text: 'DTOs y OrderMapper', link: '/guide/api/dtos-y-mapper' },
      { text: 'OrderController', link: '/guide/api/controller' },
      { text: 'El cableado', link: '/guide/api/cableado' },
      { text: 'Validación y errores', link: '/guide/api/validacion-y-errores' },
      { text: 'OpenAPI y Swagger UI', link: '/guide/api/openapi' },
      { text: 'Tests web', link: '/guide/api/tests-web' }
    ]
  },
  {
    text: '5 · Persistencia',
    items: [
      { text: 'Las entidades JPA', link: '/guide/persistencia/entidades-jpa' },
      { text: 'Spring Data y el adaptador', link: '/guide/persistencia/spring-data-y-adaptador' },
      { text: 'El problema N+1', link: '/guide/persistencia/n-mas-1' },
      { text: 'Tests y Testcontainers', link: '/guide/persistencia/tests-jpa-y-testcontainers' },
      { text: 'PostgreSQL y docker-compose', link: '/guide/persistencia/postgres-y-compose' },
      { text: 'Cobertura con JaCoCo', link: '/guide/persistencia/jacoco' }
    ]
  },
  {
    text: '6 · Refactor de paquetes',
    items: [{ text: 'De com.example a una estructura real', link: '/guide/refactor/paquetes' }]
  },
  {
    text: '7 · Servicio Python',
    items: [
      { text: 'El servicio FastAPI', link: '/guide/servicio-python/risk-service' },
      { text: 'El cliente Java', link: '/guide/servicio-python/cliente-java' }
    ]
  },
  {
    text: '8 · Frontend Angular',
    items: [
      { text: 'El proyecto y la capa de API', link: '/guide/angular/proyecto-y-api' },
      { text: 'Los componentes', link: '/guide/angular/componentes' },
      { text: 'Los tests del frontend', link: '/guide/angular/tests' }
    ]
  },
  {
    text: '9 · Integración',
    items: [
      { text: 'El contrato OpenAPI compartido', link: '/guide/integracion/contrato' },
      { text: 'Docker Compose: todo con un comando', link: '/guide/integracion/compose' }
    ]
  },
  {
    text: '10 · CI/CD',
    items: [
      { text: 'GitHub Actions: el fichero de CI/CD', link: '/guide/ci/github-actions' },
      { text: 'Revisión con IA y despliegue', link: '/guide/ci/revision-ia-y-despliegue' }
    ]
  },
  {
    text: 'Apéndices',
    items: [
      { text: 'Glosario Java ↔ TypeScript', link: '/guide/apendices/glosario' },
      { text: 'Incidentes y lecciones', link: '/guide/apendices/incidentes' },
      { text: 'Preguntas de repaso', link: '/guide/apendices/preguntas-de-repaso' },
      { text: 'Plan del proyecto', link: '/BACKLOG' },
      { text: 'Diario de aprendizaje', link: '/LEARNING-LOG' }
    ]
  }
]
