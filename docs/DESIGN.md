# Bico Já: design

Situação: aprovado por Rafael em 08/12/2026. Este documento será atualizado conforme o projeto evoluir.

Os itens marcados com **(sugestão do Claude)** foram propostos pelo Claude durante a conversa de design e não foram escolhidos explicitamente por Rafael; podem ser alterados à vontade.

## 1. Objetivo

O Bico Já conecta um **contratante** (quem precisa de um serviço pontual ou de uma diária) a um **profissional** (quem trabalha de forma avulsa) em Cuiabá. A visão do produto está no repositório `app-bicoja` (`produto/Documento de Visão — App de Diárias e Serviços.pdf`), e o design system e as telas de exemplo estão em `app-bicoja/design-system/`.

Esta primeira versão é uma **demo**: precisa mostrar o fluxo completo funcionando de ponta a ponta num celular de verdade, com aprovação real do cadastro por um administrador. É também o **projeto de prática de Java** do Rafael, então o código deve seguir o jeito idiomático do Spring Boot, ser simples e legível, aplicando SOLID dentro de um único projeto, e não por meio de projetos em camadas.

## 2. Metas, fora do escopo e o que evitar

**Metas**
- O fluxo completo funciona de ponta a ponta: cadastro com RG e selfie → aprovação pelo administrador → contratante publica um pedido → profissional se candidata → contratante escolhe e "paga" → registro de chegada por GPS → profissional conclui → contratante confirma → pagamento liberado → os dois se avaliam.
- Um backoffice em que a equipe aprova usuários, vê os usuários cadastrados e acompanha os serviços por situação.
- Código limpo e testável: a lógica de negócio depende de interfaces, e os serviços externos podem ser trocados.

**Fora do escopo da demo** (podem vir depois)
- Gateway de pagamento real, custódia com split e saque via Pix (simulados).
- Notificações push reais e confirmação do telefone por SMS (simuladas/puladas).
- Chat, denúncias, taxas de cancelamento e remarcação, reembolso em crédito, gorjeta, desconto na recontratação, assinatura para empresas, pedidos urgentes, detecção de falta e busca de substituto, a recusa "Anúncio não confere" (sugestão do Claude: deixados de fora para manter o fluxo da demo curto).
- Implantação em produção, escalabilidade, alta disponibilidade.

**O que evitar** (seria um fracasso mesmo funcionando)
- Excesso de engenharia: vários projetos/camadas, microsserviços, filas de mensagens. É um projeto pequeno.
- Usar "empregador/empregado" na interface. A interface diz **contratante** e **profissional**.
- Telas que ignoram o design system ou têm "cara de IA" (ver `app-bicoja/prototipo/design-sem-cara-de-ia.md`).

## 3. Abordagens consideradas

**Linguagem do backend**: C# / .NET 10 (a stack do trabalho do Rafael, a mais rápida) ou **Java** (escolhida). Rafael escolheu Java para praticar.

**Estrutura do backend**:
1. **Um projeto, uma pasta por funcionalidade** (escolhida). Rápida e fácil de acompanhar; o compilador não impõe os limites entre camadas, então a disciplina vem das convenções e do SOLID.
2. Clean Architecture em quatro projetos (Domain/Application/Infrastructure/API). Descartada: cerimônia demais para uma demo pequena.
3. Monólito modular. Descartada: exagero.

**Frontend**:
1. Páginas Thymeleaf servidas pelo Spring (a mais rápida, uma só linguagem, mas é um site, não um app).
2. **App mobile de verdade em React Native (Expo) + backoffice em React com Vite** (escolhida). O backend é uma API REST (JSON) usada pelos dois.
3. App web em React para tudo. Descartada em favor de um app mobile de verdade.

## 4. Decisões

| Área | Decisão |
| --- | --- |
| Backend | Java 21, Spring Boot, Maven, API REST (JSON) |
| Banco de dados | PostgreSQL no Docker (docker compose), Spring Data JPA |
| Mobile | React Native com Expo, JavaScript; um app com os dois perfis. Celular da demo: **Android** (Expo Go) |
| Backoffice | React + Vite, JavaScript |
| Contas | **Uma conta para os dois lados**: todo usuário aprovado pode contratar (contratante); a mesma conta também pode trabalhar (profissional) depois de cadastrar suas habilidades. O app alterna entre "Contratar" e "Trabalhar". Administradores têm contas separadas |
| Repositórios | três repositórios separados em `~/projects`: `bicoja-backend`, `bicoja-mobile` (sugestão do Claude), `bicoja-backoffice` (sugestão do Claude). **Por enquanto, só git local**; GitHub, branch `development` e fluxo de PR serão decididos depois |
| Identidade | Todo usuário envia uma **foto do documento (RG ou CNH) e uma selfie**; um administrador aprova ou recusa informando o motivo. Ninguém usa o fluxo principal antes da aprovação |
| Serviços externos | Pagamento e notificações ficam atrás de interfaces, com implementações simuladas |

## 5. Backend

### 5.1 Stack (sugestões do Claude, exceto o que está na seção 4)
- Spring Boot 4.x (a última versão estável; a 3.x deixou de ter suporte open source em 2026) com Java 21.
- Spring Web, Spring Data JPA, Spring Security, Bean Validation.
- **Flyway** para as migrações do banco (o schema é SQL versionado, não gerado automaticamente).
- Login com **JWT** via `spring-boot-starter-oauth2-resource-server` com segredo simétrico (HS256); senhas com hash BCrypt.
- **springdoc-openapi** para o Swagger UI em `/swagger-ui.html`.
- `record`s do Java para os DTOs de requisição e resposta; sem Lombok, para praticar Java puro.
- Testes: JUnit 5 + Mockito para os services; testes do Spring Boot com **Testcontainers (PostgreSQL)** e MockMvc para os endpoints.
- Identificadores do código em inglês; todos os textos para o usuário e mensagens de erro em português (pt-BR).

### 5.2 Estrutura de pastas

```
bicoja-backend/
  docker-compose.yml          # postgres (+ volume)
  pom.xml
  docs/DESIGN.md
  src/main/java/br/com/bicoja/
    BicojaApplication.java
    shared/                   # configuração, segurança (JWT), tratamento de erros, Clock, classes base
    files/                    # interface FileStorage + LocalDiskFileStorage
    users/                    # cadastro, login, perfil, documentos, situação da conta
    jobs/                     # pedidos, busca por proximidade, mudanças de situação
    applications/             # profissional se candidata, contratante escolhe um
    payments/                 # interface PaymentGateway + FakePaymentGateway, saldo da carteira
    checkin/                  # registro de chegada por GPS, alternativa com foto
    reviews/                  # avaliações mútuas
    notifications/            # interface NotificationSender + LogNotificationSender
    admin/                    # endpoints exclusivos do administrador para o backoffice
  src/main/resources/
    application.yml
    db/migration/             # Flyway V1__..., V2__...
  src/test/java/...
```

Cada pasta de funcionalidade tem seus próprios `*Controller`, `*Service`, `*Repository`, entidades JPA e records de DTO. Uma funcionalidade pode chamar o **service** de outra, nunca o repository dela.

### 5.3 Como o SOLID é aplicado
- **S**: os controllers só traduzem HTTP ↔ DTOs; os services guardam as regras de negócio; os repositories só persistem.
- **O / D**: tudo o que é externo fica atrás de uma interface da qual os services dependem: `PaymentGateway`, `FileStorage`, `NotificationSender` e `java.time.Clock` (para que as regras que dependem de tempo sejam testáveis). Implementações reais podem substituir as simuladas depois, sem mexer nos services.
- **L**: as implementações simuladas respeitam os mesmos contratos das futuras implementações reais (por exemplo, um pagamento simulado também pode retornar "recusado" nos testes).
- **I**: interfaces pequenas e focadas; nenhum service "faz-tudo".
- Injeção pelo construtor em todo lugar.

### 5.4 Modelo de domínio (tabelas principais)

- **users**: id, is_admin (booleano; administradores não contratam nem trabalham), nome, cpf (único, com dígito verificador validado), data de nascimento (precisa ter **18 anos ou mais**), telefone, e-mail (único, usado no login), password_hash, endereço (CEP, rua, número, complemento, bairro, cidade, estado), status (`PENDING_DOCUMENTS`, `PENDING_REVIEW`, `APPROVED`, `REJECTED`), motivo da recusa, created_at. Uma pessoa = um CPF = uma conta.
- **user_documents**: user_id, tipo (`RG`, `CNH`, `SELFIE`), file_key, uploaded_at. A conta precisa de um documento de identidade (RG ou CNH) e de uma selfie para chegar a `PENDING_REVIEW`.
- **professional_profiles**: user_id, habilidades (categorias), raio de atuação (km), local de trabalho (lat/lng), bio curta. **É a existência dele que permite à conta trabalhar**: um usuário sem perfil profissional só pode contratar. Pode ser preenchido no cadastro (a etapa "Trabalho" de `cadastro.html`) ou depois. (Disponibilidade por dia/horário: sugestão do Claude, fica de fora da demo.)
- **jobs**: id, client_id, categoria, título, descrição, tarefas (lista), data, horário de início, prazo, endereço em texto, lat/lng, valor (R$, fixo), status, hired_professional_id, data e hora de cada mudança de situação.
- **job_applications**: job_id, professional_id, status (`APPLIED`, `ACCEPTED`, `REJECTED`), created_at.
- **payments**: job_id, valor, comissão, valor líquido, status (`HELD`, `RELEASED`), referência no gateway.
- **wallets / wallet_entries**: saldo do profissional, com seus créditos (pagamentos liberados) e débitos (saques via Pix simulados).
- **checkins**: job_id, lat/lng, distância em metros, método (`GPS`, `PHOTO`), photo_file_key, situação da foto (`PENDING`, `ACCEPTED`, `REJECTED`), created_at.
- **reviews**: job_id, author_id, target_id, target_side (`AS_CLIENT`, `AS_PROFESSIONAL`), estrelas (1–5), job_matched_description (sim/não, perguntado ao profissional), comentário. O perfil mostra médias separadas como contratante e como profissional (sugestão do Claude).

Categorias de serviço: uma lista fixa inserida pela migração (por exemplo, faxina, jardinagem, garçom, pedreiro, eletricista, encanador, babá, cozinheiro) (sugestão do Claude).

### 5.5 Fluxo de situações do pedido

```
OPEN ──(contratante escolhe + pagamento simulado HELD)──> HIRED
HIRED ──(chegada aceita)──> IN_PROGRESS
IN_PROGRESS ──(profissional marca como concluído)──> AWAITING_CONFIRMATION
AWAITING_CONFIRMATION ──(contratante confirma, ou passam 24 h)──> COMPLETED  (pagamento RELEASED para a carteira)
OPEN ──(contratante cancela)──> CANCELED   (sem taxas na demo)
HIRED ──(contratante cancela antes da chegada)──> CANCELED   (reembolso simulado, pagamento REFUNDED)
```
Por isso, `payments.status` também tem `REFUNDED`.
A interface mostra essas situações com as etiquetas de status do design system: aberto, contratado, em andamento (IN_PROGRESS e AWAITING_CONFIRMATION), concluído, cancelado.

### 5.6 Regras de negócio da demo
- Só usuários `APPROVED` podem publicar, se candidatar ou ser contratados. Usuários `PENDING_*` e `REJECTED` só veem a própria situação (e podem reenviar os documentos depois de uma recusa, o que os leva de volta a `PENDING_REVIEW`).
- Para publicar pedidos basta estar `APPROVED`; para se candidatar é preciso estar `APPROVED` **e** ter perfil profissional. Ninguém pode se candidatar ao próprio pedido.
- **Cadastro** (segue `app-bicoja/design-system/telas/cadastro.html`): nome, CPF, data de nascimento (18+), telefone, e-mail, senha, endereço → etapa opcional "Trabalho" (habilidades, raio) → foto do RG ou da CNH e selfie → `PENDING_REVIEW`. A confirmação do telefone por SMS fica de fora (sugestão do Claude).
- **Distribuição dos pedidos**: o profissional vê os pedidos `OPEN` cuja categoria está entre suas habilidades e cujo local está dentro do seu raio de atuação (distância calculada em SQL com a fórmula de haversine; sem PostGIS), ordenados por distância. Quando um pedido é publicado, uma notificação é "enviada" (registrada no log) aos profissionais compatíveis.
- **Escolha e pagamento**: o contratante escolhe um candidato; `PaymentGateway.hold()` é chamado (o simulado sempre aprova); as outras candidaturas passam a `REJECTED`. Só a partir daí o telefone do contratante e o do profissional ficam visíveis um para o outro.
- **Registro de chegada** (da visão do produto): GPS a até **100 m** do local do serviço é aceito automaticamente. Se o GPS estiver impreciso, ou a distância ficar entre 100 m e **300 m**, o profissional envia uma **foto tirada pela câmera** (sem galeria); o contratante aceita ou recusa; sem resposta em **15 min**, vale como aceita. Acima de 300 m, o registro é recusado.
- **Janela de chegada** (sugestão do Claude): de **1 h antes** do horário de início até o prazo do serviço. Se o contratante recusar a foto, o profissional pode enviar outra (o pedido continua `HIRED`). O contratante pode cancelar um pedido `HIRED` antes da chegada, com reembolso simulado, para que nenhum pedido fique travado. A detecção de falta fica fora da demo.
- **Conclusão e confirmação**: o profissional marca o serviço como concluído; o contratante confirma, ou o sistema confirma automaticamente depois de **24 h**. O contratante não pode bloquear o pagamento por insatisfação.
- **Liberação**: o pagamento é liberado, já descontada a comissão, para a carteira do profissional. A taxa de comissão é um valor de configuração, **10%** por padrão (sugestão do Claude; a visão não fixa um número).
- **Saque**: o "Sacar via Pix" é simulado: debita a carteira e registra a operação no log.
- **Avaliações**: depois de `COMPLETED`, cada lado pode avaliar o outro uma vez (1 a 5 estrelas, comentário opcional; o profissional também responde "o anúncio conferia?"). O perfil do usuário mostra a nota média e o número de serviços concluídos.
- As regras que dependem de tempo (15 min, 24 h) rodam numa tarefa `@Scheduled` a cada minuto, usando o `Clock` injetado.

### 5.7 Visão geral da API (tudo em `/api`, JSON)

| Área | Endpoints |
| --- | --- |
| Autenticação | `POST /auth/register`, `POST /auth/login` (retorna o JWT), `GET /me` (inclui a situação e se a conta pode trabalhar) |
| Documentos | `POST /me/documents/{RG|CNH|SELFIE}` (multipart), `GET /me/status` |
| Perfil | `PUT /me/professional-profile` (cria o perfil na primeira vez, liberando o "Trabalhar") |
| Pedidos (contratante) | `POST /jobs`, `GET /jobs/mine`, `GET /jobs/{id}`, `POST /jobs/{id}/cancel`, `GET /jobs/{id}/applications`, `POST /jobs/{id}/hire/{applicationId}`, `POST /jobs/{id}/confirm`, `POST /jobs/{id}/checkin-photo/{accept|reject}` |
| Pedidos (profissional) | `GET /jobs/nearby`, `POST /jobs/{id}/apply`, `GET /applications/mine`, `POST /jobs/{id}/checkin` (lat/lng, foto opcional), `POST /jobs/{id}/finish` |
| Avaliações | `POST /jobs/{id}/review`, `GET /users/{id}/reviews` |
| Carteira | `GET /wallet`, `POST /wallet/withdraw` |
| Arquivos | `GET /files/{key}` (autorizado: dono ou administrador, ou a outra parte do pedido no caso das fotos de chegada) |
| Administração | `GET /admin/users?status=&works=`, `GET /admin/users/{id}` (com links dos documentos), `POST /admin/users/{id}/approve`, `POST /admin/users/{id}/reject` (motivo), `GET /admin/jobs?status=`, `GET /admin/jobs/{id}` |

Os erros usam um único formato JSON (`{ "message": "...", "fields": {...} }`) via `@RestControllerAdvice`.

### 5.8 Arquivos
Interface `FileStorage`, com `LocalDiskFileStorage` salvando numa pasta configurável (padrão `./data/uploads`, ignorada pelo git). Só imagens (JPEG/PNG), no máximo 5 MB cada. Pode ser trocada depois por S3 ou Azure Blob.

### 5.9 Dados iniciais (sugestão do Claude)
Ao iniciar com o perfil `dev`, se ainda não existirem, são criados: um administrador, um usuário aprovado que só contrata, um usuário aprovado que também trabalha (com habilidades e um local em Cuiabá), alguns pedidos abertos em bairros reais de Cuiabá e um pedido que começa **30 minutos depois da inicialização**, para que o registro de chegada sempre possa ser demonstrado, além de um usuário `PENDING_REVIEW` para demonstrar a aprovação no backoffice. As senhas da demo ficam em `application-dev.yml`, nunca na configuração de produção.

## 6. App mobile (`bicoja-mobile`)

- Expo (SDK mais recente), JavaScript, **Expo Router** para a navegação (sugestão do Claude).
- Roda no celular **Android** do Rafael pelo **Expo Go**, na mesma rede Wi-Fi do backend (o endereço da API aponta para o IP do computador na rede local, definido num arquivo de ambiente). O iOS não é testado na demo.
- Bibliotecas (sugestões do Claude): `expo-secure-store` (JWT), `expo-location` (GPS e geocodificação reversa para o endereço), `expo-camera` (selfie, documento, foto de chegada; só câmera, sem galeria), `react-native-maps` (no Android é o Google Maps, com alternância entre satélite e mapa e o pino, como em `app-bicoja/produto/mapa.md`). Se a chave do Google Maps do Expo Go não bastar, a alternativa é uma build de desenvolvimento com a chave do próprio Rafael.
- A navegação tem uma **chave Contratar / Trabalhar**; quando a conta ainda não tem perfil profissional, o "Trabalhar" oferece criá-lo.
- Identidade visual trazida de `app-bicoja/design-system/ds.css`: tokens de cor, espaçamento, fonte Atkinson Hyperlegible, ícones Material Symbols Rounded e as regras de `design-sem-cara-de-ia.md`.
- Telas, baseadas nas telas de exemplo onde elas existem:
  - Comuns: login, cadastro (como em `cadastro.html`, com a etapa opcional "Trabalho"), captura dos documentos (RG ou CNH, selfie), situação "Em análise" / recusado, perfil com avaliações.
  - Contratante: meus pedidos, publicar pedido (`publicar-anuncio.html`), lista de candidatos e contratação, aprovação da foto de chegada, confirmação da conclusão, avaliação.
  - Profissional: perfil profissional (habilidades, raio, local), pedidos perto de você (`pedidos.html`), minhas candidaturas, serviço de hoje com registro de chegada e conclusão (`servico-do-dia.html`), carteira e saque via Pix simulado, avaliação.
- Atualização por consulta periódica / puxar para atualizar (sem push na demo).

## 7. Backoffice (`bicoja-backoffice`)

- React + Vite, JavaScript, React Router (sugestão do Claude). Testes com Vitest.
- Reaproveita diretamente o `ds.css` e o `ds.js` do design system (é web), usando a estrutura do painel administrativo (`.adm`, `.adm-menu`, ...) mostrada em `painel-admin.html`.
- Login do administrador (o mesmo `/auth/login`; só contas `is_admin` são aceitas). O JWT carrega a permissão `ADMIN` para administradores; para os demais usuários, se a conta pode trabalhar é verificado no banco, não no token (sugestão do Claude: isso muda quando o perfil é criado).
- Telas:
  - **Cadastros pendentes**: lista dos usuários `PENDING_REVIEW`; o detalhe mostra os dados (com a idade), a foto do documento e a selfie lado a lado, como em `painel-admin.html`; botões "Aprovar" / "Recusar" (motivo obrigatório).
  - **Serviços**: pedidos filtrados por situação (aberto, contratado, em andamento, concluído, cancelado); detalhe com contratante, profissional, horário/local/foto da chegada, situação do pagamento e avaliações.
  - **Usuários cadastrados**: todos, com filtro por situação e por "trabalha / só contrata".
- O backend libera CORS para a origem do servidor de desenvolvimento do Vite.

## 8. Ambiente de desenvolvimento

- `docker compose up -d` sobe o PostgreSQL; `mvn spring-boot:run` sobe a API em `http://localhost:8080`; `npm run dev` sobe o backoffice; `npx expo start` sobe o app mobile.
- Os segredos (segredo do JWT, senha do banco) vêm de variáveis de ambiente, com valores de desenvolvimento em `application-dev.yml`.

## 9. Fica a critério de quem constrói

- Versões exatas do Spring Boot, do Expo e das bibliotecas (a última estável no momento da construção).
- Tamanhos exatos dos campos, mensagens de validação, padrões de paginação.
- Ordem de construção entre os três repositórios (sugestão: backend primeiro, depois a aprovação no backoffice, depois o fluxo no app mobile).
- Detalhes de layout de cada tela, desde que sigam o design system.
