# Bico Já: design

Situação: aprovado por Rafael em 08/12/2026. **Revisado em 15/12/2026**: Rafael aceitou as propostas do Lucas em `app-bicoja/produto/regras.md` (11/12/2026) e as funções novas das telas do design system (painel da equipe, meu pedido, mensagens, perfil). O que ainda não tem decisão está na seção 10.

Os itens marcados com **(sugestão do Claude)** foram propostos pelo Claude e não foram escolhidos explicitamente por Rafael; podem ser alterados à vontade.

## 1. Objetivo

O Bico Já conecta um **contratante** (quem precisa de um serviço pontual ou de uma diária) a um **profissional** (quem trabalha de forma avulsa) em Cuiabá. No repositório `app-bicoja` estão a visão do produto (`produto/Documento de Visão — App de Diárias e Serviços.pdf`), a lista de regras (`produto/regras.md`) e o design system com as telas de exemplo (`design-system/`).

Esta primeira versão é uma **demo**: precisa mostrar o fluxo completo funcionando de ponta a ponta num celular de verdade. É também o **projeto de prática de Java** do Rafael, então o código deve seguir o jeito idiomático do Spring Boot, ser simples e legível, aplicando SOLID dentro de um único projeto, e não por meio de projetos em camadas.

## 2. Metas, fora do escopo e o que evitar

**Metas**
- O fluxo completo funciona de ponta a ponta: cadastro com documento e selfie → uso imediato do app (a equipe confere depois) → contratante publica um pedido → profissional se candidata e conversa pelo app → contratante escolhe e "paga" por Pix → registro de chegada por GPS → profissional conclui → contratante confirma (ou contesta) → pagamento liberado → os dois se avaliam.
- Um backoffice em que a equipe confere cadastros, analisa denúncias e contestações, suspende contas e acompanha serviços, pagamentos e usuários.
- Código limpo e testável: a lógica de negócio depende de interfaces, e os serviços externos podem ser trocados.

**Fora do escopo da demo** (podem vir depois)
- Gateway de pagamento real, custódia com split e Pix de verdade (simulados).
- Notificações push reais, confirmação do telefone por SMS e recuperação de senha (ver seção 10).
- Gorjeta, desconto na recontratação, assinatura para empresas, pedidos urgentes, remarcação, detecção de falta e busca de substituto, a recusa "Anúncio não confere" (ver seção 10).
- Implantação em produção, escalabilidade, alta disponibilidade.

**O que evitar** (seria um fracasso mesmo funcionando)
- Excesso de engenharia: vários projetos/camadas, microsserviços, filas de mensagens, WebSocket. É um projeto pequeno.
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

**Mensagens**: consulta periódica pela API REST (escolhida, sugestão do Claude) ou WebSocket. Para a demo, o app busca as mensagens novas a cada poucos segundos com a conversa aberta; WebSocket fica para depois.

## 4. Decisões

| Área | Decisão |
| --- | --- |
| Backend | Java 21, Spring Boot, Maven, API REST (JSON) |
| Banco de dados | PostgreSQL no Docker (docker compose), Spring Data JPA |
| Mobile | React Native com Expo, JavaScript; um app com os dois perfis. Celular da demo: **Android** (Expo Go) |
| Backoffice | React + Vite, JavaScript |
| Contas | **Uma conta para os dois lados**: todo usuário ativo pode contratar (contratante); a mesma conta também pode trabalhar (profissional) depois de cadastrar suas habilidades. O app alterna entre "Contratar" e "Trabalhar". Administradores têm contas separadas |
| Repositórios | três repositórios: `bicoja-backend` (no GitHub em `RafaelPIgatto2008/bicoja-backend` e na organização em `BicoLab/backend`), `bicoja-mobile` e `bicoja-backoffice` (sugestão do Claude) |
| Identidade | Todo usuário envia uma **foto do documento (RG ou CNH) e uma selfie**. **Aprovação automática**: a conta pode usar o app assim que os dois são enviados; a equipe confere depois no backoffice e pode devolver o cadastro, informando o motivo |
| Comissão | **5%** do valor do serviço, descontada do que o profissional recebe (valor de configuração) |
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
    users/                    # cadastro, login, perfil, redes sociais, documentos, situação da conta, suspensões
    jobs/                     # pedidos, busca por proximidade, mudanças de situação, cancelamento
    applications/             # profissional se candidata, contratante escolhe um
    messages/                 # conversas por pedido e bloqueio de contato antes do pagamento
    payments/                 # interface PaymentGateway + FakePaymentGateway, reembolsos, saldo da carteira
    checkin/                  # registro de chegada por GPS, alternativa com foto
    disputes/                 # contestação da conclusão ("Algo ficou faltando")
    reports/                  # denúncias entre usuários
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
- **O / D**: tudo o que é externo fica atrás de uma interface da qual os services dependem: `PaymentGateway`, `FileStorage`, `NotificationSender` e `java.time.Clock` (para que as regras que dependem de tempo sejam testáveis). Implementações reais podem substituir as simuladas depois, sem mexer nos services. A política de reembolso do cancelamento e o filtro de contato das mensagens também ficam em classes próprias (`CancellationPolicy`, `ContactFilter`), para mudar a regra sem mexer no resto (sugestão do Claude).
- **L**: as implementações simuladas respeitam os mesmos contratos das futuras implementações reais (por exemplo, um pagamento simulado também pode retornar "recusado" ou "expirado" nos testes).
- **I**: interfaces pequenas e focadas; nenhum service "faz-tudo".
- Injeção pelo construtor em todo lugar.

### 5.4 Modelo de domínio (tabelas principais)

- **users**: id, is_admin (booleano; administradores não contratam nem trabalham), nome, cpf (único, com dígito verificador validado), data de nascimento (precisa ter **18 anos ou mais**), telefone, e-mail (único, usado no login), password_hash, endereço (CEP, rua, número, complemento, bairro, cidade, estado), linkedin_user e instagram_user (opcionais; guarda só o nome de usuário, não o link), status, motivo da devolução, created_at. Uma pessoa = um CPF = uma conta.
  - Status: `PENDING_DOCUMENTS` (ainda não enviou documento e selfie; não usa o app) → `PENDING_REVIEW` (enviou; **já usa o app**; a equipe ainda não conferiu) → `APPROVED` (a equipe conferiu) ou `REJECTED` (a equipe devolveu o cadastro com um motivo; não usa o app até reenviar, e o reenvio volta para `PENDING_REVIEW`). `CLOSED`: conta encerrada após denúncia grave; o CPF continua cadastrado, então a pessoa não cria outra conta.
- **user_documents**: user_id, tipo (`RG`, `CNH`, `SELFIE`), file_key, uploaded_at. A conta precisa de um documento de identidade (RG ou CNH) e de uma selfie para sair de `PENDING_DOCUMENTS`.
- **suspensions**: user_id, motivo (texto que a pessoa recebe), starts_at, ends_at (vazio = sem prazo ou até a análise), origem (`AUTOMATIC`, `ADMIN`), created_by (administrador, quando houver), report_id (quando vier de uma denúncia), revoked_at. Uma conta com suspensão vigente não publica, não se candidata e não é contratada.
- **professional_profiles**: user_id, habilidades (categorias), raio de atuação (km), local de trabalho (lat/lng), dias em que pode trabalhar (seg a dom; pelo menos um), bio curta. **É a existência dele que permite à conta trabalhar**: um usuário sem perfil profissional só pode contratar. Pode ser preenchido no cadastro (a etapa "Trabalho" de `cadastro.html`) ou depois, na tela de perfil.
- **jobs**: id, client_id, categoria, título, descrição, tarefas (lista), data, horário de início, prazo, endereço em texto, lat/lng, valor (R$, fixo), status, hired_professional_id, data e hora de cada mudança de situação.
- **job_applications**: job_id, professional_id, status (`APPLIED`, `ACCEPTED`, `REJECTED`), created_at.
- **conversations / messages**: uma conversa por par (pedido, profissional), aberta quando o profissional se candidata. Cada mensagem: conversation_id, sender_id, texto, created_at, read_at.
- **payments**: job_id, valor, comissão, valor líquido, status (`AWAITING_PAYMENT`, `HELD`, `RELEASED`, `REFUNDED`, `PARTIALLY_REFUNDED`, `EXPIRED`), código Pix copia e cola e validade (30 min), valor reembolsado, referência no gateway.
- **wallets / wallet_entries**: saldo do profissional, com seus créditos (pagamentos liberados, parte retida de cancelamentos) e débitos (saques via Pix simulados, com situação `PROCESSING` / `PAID`).
- **checkins**: job_id, lat/lng, distância em metros, método (`GPS`, `PHOTO`), photo_file_key, situação da foto (`PENDING`, `ACCEPTED`, `REJECTED`), created_at.
- **disputes**: job_id, opened_by (o contratante), motivo (`INCOMPLETE` "Serviço incompleto", `POORLY_DONE` "Ficou malfeito", `DAMAGE` "Houve algum dano"), descrição, resposta do profissional, status (`OPEN`, `RESOLVED`), decisão (`RELEASE` ao profissional ou `REFUND` ao contratante), observação da equipe (opcional, interna), resolved_by, created_at, resolved_at.
- **reports**: job_id, reporter_id, reported_id, papel do denunciado (contratante ou profissional), motivo, gravidade (`SEVERE`, `MODERATE`, `MINOR`), relato, status (`OPEN`, `CLOSED`), decisão (`WARN`, `SUSPEND_7_DAYS`, `SUSPEND_30_DAYS`, `CLOSE_ACCOUNT`, `REVOKE`, `ARCHIVE`), decided_by, created_at, closed_at.
- **reviews**: job_id, author_id, target_id, target_side (`AS_CLIENT`, `AS_PROFESSIONAL`), estrelas (1–5), job_matched_description (sim/não, perguntado ao profissional), comentário. O perfil mostra médias separadas como contratante e como profissional.

Categorias de serviço: uma lista fixa inserida pela migração (por exemplo, limpeza, jardinagem, bar e restaurante, eventos, pintura, ajudante de obra, eletricista, encanador, montagem de móveis, babá, cozinheiro) (sugestão do Claude, seguindo os nomes das telas).

### 5.5 Fluxo de situações do pedido

```
OPEN ──(contratante escolhe um candidato; pagamento AWAITING_PAYMENT)──> OPEN
OPEN ──(Pix pago; pagamento HELD)──> HIRED
HIRED ──(chegada aceita)──> IN_PROGRESS
IN_PROGRESS ──(profissional marca como concluído)──> AWAITING_CONFIRMATION
AWAITING_CONFIRMATION ──(contratante confirma, ou passam 24 h)──> COMPLETED  (pagamento RELEASED para a carteira)
AWAITING_CONFIRMATION ──(contratante contesta)──> DISPUTED
DISPUTED ──(equipe decide RELEASE)──> COMPLETED  (pagamento RELEASED)
DISPUTED ──(equipe decide REFUND)──> CANCELED   (pagamento REFUNDED)
OPEN ──(contratante cancela)──> CANCELED   (nada a devolver)
HIRED / IN_PROGRESS ──(contratante cancela)──> CANCELED   (reembolso pela tabela da seção 5.6)
```
Se o Pix não for pago em 30 minutos, o pagamento fica `EXPIRED` e o contratante pode escolher de novo. A interface mostra essas situações com as etiquetas de status do design system: aberto, contratado, em andamento (IN_PROGRESS, AWAITING_CONFIRMATION e DISPUTED), concluído, cancelado.

### 5.6 Regras de negócio da demo
- **Quem usa o app**: contas `PENDING_REVIEW` ou `APPROVED`, sem suspensão vigente. Contas `PENDING_DOCUMENTS`, `REJECTED`, `CLOSED` ou suspensas só veem a própria situação e o motivo.
- Para publicar pedidos basta poder usar o app; para se candidatar é preciso também ter perfil profissional. Ninguém pode se candidatar ao próprio pedido.
- **Cadastro** (segue `app-bicoja/design-system/telas/cadastro.html`): nome, CPF, data de nascimento (18+), telefone, e-mail, senha, endereço → etapa opcional "Trabalho" (habilidades, raio, dias) → foto do RG ou da CNH e selfie → `PENDING_REVIEW`, já usando o app.
- **Conferência pela equipe**: no backoffice, a equipe vê documento e selfie lado a lado e marca como conferido (`APPROVED`) ou devolve com motivo obrigatório (`REJECTED`). Pedidos e contratações em andamento de quem foi devolvido seguem até o fim (sugestão do Claude).
- **Distribuição dos pedidos**: o profissional vê os pedidos `OPEN` cuja categoria está entre suas habilidades, cujo local está dentro do seu raio de atuação e cuja data cai num dos seus dias (distância calculada em SQL com a fórmula de haversine; sem PostGIS), ordenados por distância. Quando um pedido é publicado, uma notificação é "enviada" (registrada no log) aos profissionais compatíveis.
- **Saída da busca** (decidido pelo Rafael em 29/12/2026): um pedido sem contratação sai da busca quando chega o horário de início, ou antes, quando o contratante o cancela. Ao passar do horário, ele continua `OPEN` para o contratante, que ainda pode cancelar.
- **Local antes da contratação** (decidido pelo Rafael em 29/12/2026): até o pagamento, quem não é o contratante vê só o bairro e um **ponto aproximado** no mapa; o ponto exato e o endereço aparecem para o profissional contratado depois do pagamento.
- **Mensagens**: cada conversa é sobre um pedido e abre quando o profissional se candidata. **Antes do pagamento**, mensagens com telefone (8 dígitos ou mais, com ou sem separadores) ou menção a WhatsApp, Instagram ou outro perfil (`whats`, `zap`, `wpp`, `insta`, `@usuário`) são recusadas com uma mensagem em pt-BR. Depois do pagamento, a conversa fica livre e os telefones aparecem.
- **Escolha e pagamento**: o contratante escolhe um candidato; `PaymentGateway.createPixCharge()` gera um código Pix copia e cola válido por **30 minutos**. Quando o Pix é pago, o pagamento fica `HELD`, o pedido vira `HIRED`, as outras candidaturas passam a `REJECTED` e só então o telefone e o endereço completo ficam visíveis um para o outro. Na demo, o pagamento é confirmado por um endpoint que só existe no perfil `dev` (o botão "Simular pagamento recebido" do protótipo).
- **Registro de chegada**: GPS a até **100 m** do local do serviço é aceito automaticamente. Se o GPS estiver impreciso, ou a distância ficar entre 100 m e **300 m**, o profissional envia uma **foto tirada pela câmera** (sem galeria); o contratante aceita ou recusa; sem resposta em **15 min**, vale como aceita. Acima de 300 m, o registro é recusado.
- **Janela de chegada**: de **1 h antes** do horário de início até o prazo do serviço. Se o contratante recusar a foto, o profissional pode enviar outra (o pedido continua `HIRED`).
- **Cancelamento pelo contratante**, pela antecedência em relação ao horário de início: mais de **6 h** devolve **100%**; de **2 h a 6 h**, **90%**; menos de **2 h**, **80%**; depois da chegada, **50%**. Todo reembolso volta por Pix (simulado). Pedido ainda `OPEN` cancela sem nada a devolver.
- **Conclusão e confirmação**: o profissional marca o serviço como concluído; o contratante confirma, ou o sistema confirma automaticamente depois de **24 h**.
- **Contestação** ("Algo ficou faltando"): dentro dessas 24 h, o contratante pode contestar, escolhendo o motivo e contando o que aconteceu. O pagamento continua guardado, a confirmação automática para, o profissional é avisado e pode responder, e a equipe decide no backoffice entre liberar ao profissional ou devolver ao contratante.
- **Liberação**: o pagamento é liberado, já descontada a comissão de **5%**, para a carteira do profissional. Exemplo: serviço de R$ 200,00 → R$ 10,00 ficam com o app e R$ 190,00 vão para o profissional.
- **Saque**: o "Sacar via Pix" é simulado: debita a carteira e registra a operação no log. Não pode passar do saldo nem ser zero ou negativo.
- **Denúncias**: quem participou de um pedido pode denunciar a outra parte, escolhendo um motivo; cada motivo tem uma gravidade fixa (sugestão do Claude). Denúncia **grave** suspende o denunciado na hora, até a análise. Decisões da equipe: para denúncia grave, encerrar a conta, manter a suspensão por 30 dias ou revogar; para as outras, advertir, suspender por 7 dias ou arquivar.
- **Suspensões**: a equipe também pode suspender uma conta por conta própria, por **7 dias**, **30 dias** ou **sem prazo**, com motivo obrigatório que a pessoa recebe. A suspensão termina sozinha na data final ou quando a equipe a revoga.
- **Avaliações**: depois de `COMPLETED`, cada lado pode avaliar o outro uma vez (1 a 5 estrelas, comentário opcional; o profissional também responde "o anúncio conferia?"). O perfil mostra a nota como profissional e como contratante e o número de serviços.
- **Perfil e privacidade**: o perfil público mostra nome, bairro, notas, serviços que faz, redes sociais vinculadas e avaliações recentes; CPF, celular, e-mail e endereço nunca aparecem nele. A própria pessoa vê o CPF mascarado, o nascimento e o endereço em `GET /me` (decidido pelo Rafael em 29/12/2026).
- As regras que dependem de tempo (15 min da foto, 24 h da confirmação, 30 min do Pix, fim das suspensões) rodam numa tarefa `@Scheduled` a cada minuto, usando o `Clock` injetado.

### 5.7 Visão geral da API (tudo em `/api`, JSON)

| Área | Endpoints |
| --- | --- |
| Autenticação | `POST /auth/register`, `POST /auth/login` (retorna o JWT), `GET /me` (inclui a situação, a suspensão vigente e se a conta pode trabalhar) |
| Documentos | `POST /me/documents/{RG|CNH|SELFIE}` (multipart), `GET /me/status` |
| Perfil | `PUT /me/professional-profile` (cria o perfil na primeira vez, liberando o "Trabalhar"), `PUT /me/social` (LinkedIn, Instagram), `GET /users/{id}/profile` (perfil público) |
| Pedidos (contratante) | `POST /jobs`, `GET /jobs/mine`, `GET /jobs/{id}`, `POST /jobs/{id}/cancel` (responde quanto volta), `GET /jobs/{id}/applications`, `POST /jobs/{id}/hire/{applicationId}` (retorna o Pix), `POST /jobs/{id}/confirm`, `POST /jobs/{id}/dispute`, `POST /jobs/{id}/checkin-photo/{accept|reject}` |
| Pedidos (profissional) | `GET /jobs/nearby`, `POST /jobs/{id}/apply`, `GET /applications/mine`, `POST /jobs/{id}/checkin` (lat/lng, foto opcional), `POST /jobs/{id}/finish`, `POST /jobs/{id}/dispute/response` |
| Mensagens | `GET /conversations?role=client|professional`, `GET /conversations/{id}/messages?after=`, `POST /conversations/{id}/messages` |
| Denúncias | `POST /jobs/{id}/report` |
| Avaliações | `POST /jobs/{id}/review`, `GET /users/{id}/reviews` |
| Carteira | `GET /wallet`, `POST /wallet/withdraw` |
| Arquivos | `GET /files/{key}` (autorizado: dono ou administrador, ou a outra parte do pedido no caso das fotos de chegada) |
| Demo | `POST /dev/payments/{id}/paid` (só no perfil `dev`) |
| Administração | `GET /admin/pending` (contagens e casos que pedem decisão), `GET /admin/users?status=&works=`, `GET /admin/users/{id}` (com links dos documentos), `POST /admin/users/{id}/approve`, `POST /admin/users/{id}/reject` (motivo), `GET /admin/reports?status=`, `POST /admin/reports/{id}/decide`, `GET /admin/disputes?status=`, `POST /admin/disputes/{id}/decide`, `GET /admin/suspensions`, `POST /admin/users/{id}/suspend` (prazo, motivo), `POST /admin/suspensions/{id}/revoke`, `GET /admin/jobs?status=`, `GET /admin/jobs/{id}`, `GET /admin/payments?type=held|released|refund|withdrawal` |

Os erros usam um único formato JSON (`{ "message": "...", "fields": {...} }`) via `@RestControllerAdvice`.

### 5.8 Arquivos
Interface `FileStorage`, com `LocalDiskFileStorage` salvando numa pasta configurável (padrão `./data/uploads`, ignorada pelo git). Só imagens (JPEG/PNG), no máximo 5 MB cada. Pode ser trocada depois por S3 ou Azure Blob.

### 5.9 Dados iniciais (sugestão do Claude)
Ao iniciar com o perfil `dev`, se ainda não existirem, são criados: um administrador, um usuário que só contrata, um usuário que também trabalha (com habilidades, dias e um local em Cuiabá), alguns pedidos abertos em bairros reais de Cuiabá, uma conversa com mensagens, um pedido que começa **30 minutos depois da inicialização** (para que o registro de chegada sempre possa ser demonstrado), um usuário `PENDING_REVIEW` para a conferência no backoffice, uma denúncia aberta e uma suspensão. As senhas da demo ficam em `application-dev.yml`, nunca na configuração de produção.

## 6. App mobile (`bicoja-mobile`)

- Expo (SDK mais recente), JavaScript, **Expo Router** para a navegação (sugestão do Claude).
- Roda no celular **Android** do Rafael pelo **Expo Go**, na mesma rede Wi-Fi do backend (o endereço da API aponta para o IP do computador na rede local, definido num arquivo de ambiente). O iOS não é testado na demo.
- Bibliotecas (sugestões do Claude): `expo-secure-store` (JWT), `expo-location` (GPS e geocodificação reversa para o endereço), `expo-camera` (selfie, documento, foto de chegada; só câmera, sem galeria), `react-native-maps` (no Android é o Google Maps, com alternância entre satélite e mapa e o pino, como em `app-bicoja/produto/mapa.md`), uma biblioteca de QR code para mostrar o Pix. Se a chave do Google Maps do Expo Go não bastar, a alternativa é uma build de desenvolvimento com a chave do próprio Rafael.
- A navegação de baixo tem **Pedidos, Meus serviços, Mensagens e Perfil**, como nas telas de exemplo, e uma chave **Contratar / Trabalhar**; quando a conta ainda não tem perfil profissional, o "Trabalhar" oferece criá-lo.
- Identidade visual trazida de `app-bicoja/design-system/ds.css`: tokens de cor (azul-marinho), espaçamento, tema claro e escuro, fonte Atkinson Hyperlegible, ícones Material Symbols Rounded e as regras de `design-sem-cara-de-ia.md`.
- Telas, baseadas nas telas de exemplo:
  - Comuns: login e cadastro (`cadastro.html`, cinco etapas), captura dos documentos, situação "Em análise" / devolvido / suspenso, mensagens (`mensagens.html`), perfil com notas, redes sociais, dados e carteira (`perfil.html`), denúncia.
  - Contratante: publicar pedido (`publicar-anuncio.html`), meu pedido com candidatos, pagamento por Pix, acompanhamento, chegada, confirmação e contestação (`meu-pedido.html`), avaliação.
  - Profissional: perfil profissional (habilidades, raio, dias), pedidos perto de você (`pedidos.html`), minhas candidaturas, serviço de hoje com registro de chegada e conclusão (`servico-do-dia.html`), carteira e saque via Pix simulado, avaliação.
- Atualização por consulta periódica / puxar para atualizar (sem push na demo).

## 7. Backoffice (`bicoja-backoffice`)

- React + Vite, JavaScript, React Router (sugestão do Claude). Testes com Vitest.
- Reaproveita diretamente o `ds.css` e o `ds.js` do design system (é web), usando a estrutura do painel mostrada em `painel-admin.html`.
- Login do administrador (o mesmo `/auth/login`; só contas `is_admin` são aceitas). O JWT carrega a permissão `ADMIN` para administradores; para os demais usuários, a situação da conta e se ela pode trabalhar são verificadas no banco, não no token.
- Telas, como em `painel-admin.html`:
  - **Pendências**: o que precisa de decisão (denúncias graves, contestações, cadastros a conferir), com aviso em destaque para suspensões automáticas.
  - **Cadastros**: todos, em análise, aprovados e devolvidos; o detalhe mostra os dados (com a idade), o documento e a selfie lado a lado, com "Aprovar" e "Devolver" (motivo obrigatório).
  - **Denúncias**: abertas e encerradas, com gravidade, relato, histórico do denunciado e as decisões da seção 5.6.
  - **Serviços**: pedidos filtrados por situação; detalhe com contratante, profissional, chegada, pagamento, contestação e avaliações.
  - **Pagamentos**: guardados, liberados (com a comissão retida), reembolsos e saques.
  - **Usuários**: todos, com filtro por situação e por "trabalha / só contrata", e o botão de suspender.
  - **Suspensões**: contas suspensas, com motivo, início, fim e quem suspendeu; botão de revogar.
- O backend libera CORS para a origem do servidor de desenvolvimento do Vite.

## 8. Ambiente de desenvolvimento

- `docker compose up -d` sobe o PostgreSQL (no computador do Rafael, `podman-compose`); `mvn spring-boot:run` sobe a API em `http://localhost:8080`; `npm run dev` sobe o backoffice; `npx expo start` sobe o app mobile.
- Os segredos (segredo do JWT, senha do banco) vêm de variáveis de ambiente, com valores de desenvolvimento em `application-dev.yml`.

## 9. Fica a critério de quem constrói

- Versões exatas do Spring Boot, do Expo e das bibliotecas (a última estável no momento da construção).
- Tamanhos exatos dos campos, mensagens de validação, padrões de paginação, lista de motivos de denúncia.
- Ordem de construção entre os três repositórios (sugestão: backend primeiro, depois o backoffice, depois o fluxo no app mobile).
- Detalhes de layout de cada tela, desde que sigam o design system.

## 10. Em aberto

Regras que ainda não têm decisão (as de Lucas vêm de `app-bicoja/produto/regras.md`). Até serem decididas, ficam fora da demo.

| Tema | Pergunta |
| --- | --- |
| Comissão mínima | Os 5% cobrem a taxa do Pix no Asaas nos serviços baratos? Num serviço de R$ 80,00 a comissão é R$ 4,00. Se não cobrir, avaliar uma comissão mínima em reais. |
| Conferência dos documentos | Com a aprovação automática, quem confere: um fornecedor pago ou a equipe, por amostragem? Na demo, a equipe confere tudo no backoffice. |
| Parte retida no cancelamento | Os 10%, 20% ou 50% que não voltam ao contratante vão para o profissional (descontada a comissão) ou ficam com o app? Sugestão do Claude: para o profissional. |
| Instagram | O link aparece para todos ou só depois da contratação? Na demo, aparece no perfil para quem vê a candidatura ou o pedido, como no protótipo. |
| Senha esquecida | Recuperar por SMS ou por e-mail (proposta do Lucas). |
| Celular confirmado por SMS | Proposta do Lucas; fora da demo. |
| Falta do profissional | O painel mostra "sem registro de chegada até 30 min depois do início → reembolso automático". Ainda não é regra decidida. |
| Suspensão com serviços marcados | O que acontece com os pedidos contratados de quem foi suspenso. |
