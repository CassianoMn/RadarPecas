// Descarta caches de versões que armazenavam respostas de requisições autenticadas.
self.addEventListener('activate', (event) => {
  event.waitUntil(
    Promise.all(
      ['radarpecas-api-busca', 'radarpecas-api-catalogo', 'radarpecas-api-geral'].map((nome) =>
        caches.delete(nome)
      )
    )
  );
});
