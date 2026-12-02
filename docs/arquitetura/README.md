# Arquitetura

O Bloodell é um monólito modular organizado por **bounded contexts**. Cada
contexto é dono do seu modelo e da sua persistência; outro contexto não acessa
suas tabelas ou implementações JPA diretamente. As integrações passam por
interfaces de aplicação ou de domínio.

Os seis contextos de negócio são:

- `alocacao`
- `doacaoebolsa`
- `estoque`
- `requisicao`
- `rastreabilidade`
- `telemetriaealertas`

O contexto `suporte` concentra cadastros auxiliares compartilhados.

Em cada contexto, o código é organizado em três camadas lógicas:

- `apresentacao`: controllers REST, DTOs e tratamento de erros HTTP;
- `negocio`: `aplicacao` para casos de uso transacionais e orquestração, e
  `dominio` para agregados, entidades, objetos de valor, políticas e portas;
- `dados`: adaptadores de persistência, repositórios JPA e entidades ORM.

O agregado raiz de alocação está em
`br.edu.cesar.bloodell.alocacao.negocio.dominio.Alocacao`. Ele referencia os
demais agregados por identificador e aplica a política
`PoliticaFEFOCompativel` para priorizar bolsas elegíveis pela validade mais
próxima.
