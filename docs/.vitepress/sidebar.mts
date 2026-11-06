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
    text: 'Apéndices',
    items: [
      { text: 'Plan del proyecto', link: '/BACKLOG' },
      { text: 'Diario de aprendizaje', link: '/LEARNING-LOG' }
    ]
  }
]
