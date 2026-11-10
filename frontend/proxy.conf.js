// Reenvía las llamadas de la API al backend, pero NO las navegaciones del navegador:
// escribir o recargar http://localhost:4200/orders/<id> debe servir la app Angular, no el JSON de Java.
module.exports = {
  '/orders': {
    target: 'http://localhost:8080',
    secure: false,
    bypass: (req) => (req.headers.accept?.includes('text/html') ? '/index.html' : undefined),
  },
};
