# Plano de construção do backend do Bico Já

> **Para agentes:** SUB-SKILL OBRIGATÓRIA: use superpowers:subagent-driven-development (recomendado) ou superpowers:executing-plans para executar este plano tarefa por tarefa. Os passos usam caixas de seleção (`- [ ]`) para acompanhamento.

**Objetivo:** uma API REST em Spring Boot que roda todo o fluxo da demo do Bico Já: cadastro com documento e selfie, aprovação pelo administrador, publicação de pedidos, candidatura, contratação com pagamento simulado, registro de chegada por GPS, conclusão, liberação do pagamento, carteira e avaliações mútuas.

**Arquitetura:** um único projeto Maven, um pacote por funcionalidade dentro de `br.com.bicoja` (controller → service → repository dentro de cada um). As funcionalidades chamam os services umas das outras, nunca os repositories. Tudo o que é externo (pagamento, armazenamento de arquivos, notificações, horário) é uma interface com uma implementação para a demo.

**Stack:** Java 21, Spring Boot 4.x (última estável), Maven, PostgreSQL 17 no Docker, Spring Data JPA, Flyway, Spring Security + OAuth2 Resource Server (JWT HS256), Bean Validation, springdoc-openapi, JUnit 5, Mockito, Testcontainers, MockMvc.

**Especificação:** `docs/DESIGN.md` (leia primeiro; este plano só acrescenta as decisões que a especificação deixa em aberto).

O backoffice e o app mobile terão planos próprios depois que este estiver pronto.

## Restrições gerais

- Java 21; Spring Boot 4.x na última versão estável (confira em start.spring.io); sem Lombok; os DTOs são `record`s do Java.
- Pacote base `br.com.bicoja`; um pacote por funcionalidade, como na seção 5.2 do DESIGN.md. Identificadores do código em inglês; toda mensagem para o usuário em português (pt-BR).
- IDs são `UUID`; dinheiro é `BigDecimal` com escala 2 (`numeric(12,2)`); instantes são `Instant` / `timestamptz`; o `Clock` da aplicação usa o fuso `America/Cuiaba`.
- O schema só muda por migrações Flyway em `src/main/resources/db/migration`; `spring.jpa.hibernate.ddl-auto=validate`.
- Todos os endpoints ficam em `/api`; os erros sempre seguem `ApiError(String message, Map<String,String> fields)`.
- Chaves de configuração: `bicoja.jwt.secret`, `bicoja.jwt.ttl` (padrão `7d`), `bicoja.uploads-dir` (padrão `./data/uploads`), `bicoja.commission-rate` (padrão `0.10`), `bicoja.cors.allowed-origins` (padrão `http://localhost:5173`).
- Números do negócio (copiados da especificação): idade mínima 18 anos; chegada aceita automaticamente a até 100 m; foto obrigatória até 300 m; recusada acima de 300 m; foto aceita automaticamente depois de 15 min; conclusão confirmada automaticamente depois de 24 h; a janela de chegada abre 1 h antes do início e fecha no prazo; envio só de JPEG/PNG, no máximo 5 MB.
- Termos na interface: "contratante" e "profissional", nunca "empregador/empregado".
- **Git (regra do Rafael):** todo passo "Commit" significa: mostrar ao Rafael os arquivos e a mensagem, e só fazer o commit depois do OK dele. Só repositório local; sem push.
- Todo teste de integração estende `IntegrationTest` (Tarefa 1) e precisa do Docker (ou Podman) rodando.

## Pontos de atenção na revisão

1. **Mexer no pedido de outra pessoa** (IDOR): qualquer ação num pedido feita por quem não é o contratante nem o profissional contratado daquele pedido deve retornar 403. Testes na Tarefa 7 (`hire_byOtherUser_returns403`) e na Tarefa 8 (`checkin_byNonHiredProfessional_returns403`).
2. **CPF digitado com ou sem pontuação** (`123.456.789-09` ou `12345678909`) deve ser tratado como o mesmo CPF, para que duplicados sejam detectados. Teste na Tarefa 2 (`register_duplicateCpfDifferentFormatting_returns409`).
3. **Contratar duas vezes / contratar num pedido que não está mais OPEN** deve falhar com 409 e nunca criar um segundo pagamento. Teste na Tarefa 7 (`hire_whenJobNotOpen_returns409`).
4. **Enviar algo que não é imagem ou um arquivo acima de 5 MB** deve retornar 400 com mensagem em pt-BR, sem salvar nada. Teste na Tarefa 3 (`upload_pdf_returns400`, `upload_over5mb_returns400`).
5. **Sacar mais que o saldo, ou um valor zero/negativo** deve retornar 422 e não alterar o saldo. Teste na Tarefa 9 (`withdraw_moreThanBalance_returns422`).

---

### Tarefa 1: Esqueleto do projeto, banco no Docker, infraestrutura comum

**Arquivos:**
- Criar: `pom.xml`, `docker-compose.yml`, `.gitignore`, `README.md`
- Criar: `src/main/resources/application.yml`, `src/main/resources/application-dev.yml`
- Criar: `src/main/java/br/com/bicoja/BicojaApplication.java`
- Criar: `src/main/java/br/com/bicoja/shared/TimeConfig.java`, `shared/error/ApiError.java`, `shared/error/ApiException.java`, `shared/error/GlobalExceptionHandler.java`
- Teste: `src/test/java/br/com/bicoja/IntegrationTest.java`, `src/test/java/br/com/bicoja/shared/error/GlobalExceptionHandlerTest.java`

**Interfaces:**
- Produz: bean `Clock` (fuso `America/Cuiaba`); `ApiException(HttpStatus status, String message)` com os métodos de fábrica `notFound(String)`, `forbidden(String)`, `conflict(String)`, `unprocessable(String)`, `badRequest(String)`; `ApiError(String message, Map<String,String> fields)`; classe abstrata `IntegrationTest` (`@SpringBootTest @AutoConfigureMockMvc`, `PostgreSQLContainer` `postgres:17` com `@ServiceConnection`, expõe `protected MockMvc mvc`).

- [ ] **Passo 1:** `git init`; o `.gitignore` cobre `target/`, `data/`, `.idea/`, `*.iml`, `.env`.
- [ ] **Passo 2:** `pom.xml`: Java 21, dependências `webmvc`, `data-jpa`, `validation`, `security-oauth2-resource-server`, `flyway` (+ `flyway-database-postgresql`), `postgresql`, `springdoc-openapi-starter-webmvc-ui`; de teste: os starters `*-test`, `spring-boot-testcontainers`, `testcontainers-postgresql`, `testcontainers-junit-jupiter`.
- [ ] **Passo 3:** `docker-compose.yml`: serviço `db`, imagem `postgres:17`, banco/usuário/senha `bicoja`, porta `5432`, volume nomeado. O `application-dev.yml` guarda o segredo JWT de desenvolvimento (≥ 32 bytes) e as senhas da demo; o `application.yml` lê `${DB_URL}`, `${JWT_SECRET}` etc., com `spring.profiles.default=dev`.
- [ ] **Passo 4: Escrever o teste que falha** `GlobalExceptionHandlerTest` (MockMvc standalone com um pequeno controller de teste):
  - `apiException_returnsStatusAndMessage`: lançar `ApiException.conflict("CPF já cadastrado")` → 409, `$.message == "CPF já cadastrado"`.
  - `validationError_returnsFieldMap`: enviar `{}` para um endpoint de teste com `@NotBlank String name` → 400, `$.fields.name` presente, `$.message == "Dados inválidos"`.
- [ ] **Passo 5:** Rodar `mvn test -Dtest=GlobalExceptionHandlerTest` → FALHA (classes inexistentes).
- [ ] **Passo 6:** Implementar `ApiError`, `ApiException`, `GlobalExceptionHandler` (`@RestControllerAdvice`; também converte `MaxUploadSizeExceededException` → 400 "Arquivo maior que 5 MB" e exceções desconhecidas → 500 "Erro inesperado"), `TimeConfig` (`Clock.system(ZoneId.of("America/Cuiaba"))`).
- [ ] **Passo 7:** Rodar `mvn test` → PASSA. Além disso, `docker compose up -d && mvn spring-boot:run` sobe sem erros (a segurança bloqueia tudo por enquanto; tudo bem).
- [ ] **Passo 8:** `README.md`: como subir o banco e a API, rodar os testes e abrir o Swagger. Commit `chore: create Spring Boot project skeleton`.

### Tarefa 2: Usuários, cadastro, login, JWT

**Arquivos:**
- Criar: `db/migration/V1__users.sql`
- Criar: `users/User.java`, `users/UserStatus.java`, `users/Address.java` (`@Embeddable`), `users/UserRepository.java`, `users/UserService.java`, `users/AuthController.java`, `users/MeController.java`, `users/Cpf.java`, `users/dto/*`
- Criar: `shared/security/SecurityConfig.java`, `shared/security/JwtService.java`, `shared/security/CurrentUser.java`
- Teste: `users/CpfTest.java`, `users/AuthFlowIT.java`

**Interfaces:**
- Produz:
  - `UserStatus { PENDING_DOCUMENTS, PENDING_REVIEW, APPROVED, REJECTED }`
  - `Cpf.normalize(String raw): String` (só dígitos) e `Cpf.isValid(String raw): boolean` (dígitos verificadores; recusa todos os dígitos iguais).
  - `UserService`: `User register(RegisterRequest)`, `String login(String email, String password)` (retorna o JWT), `User get(UUID id)`, `User requireApproved(UUID id)` (lança `ApiException.forbidden("Seu cadastro ainda não foi aprovado")`).
  - `JwtService.issue(User user): String`: claims `sub` = id do usuário, `admin` = booleano; HS256.
  - `CurrentUser.id(): UUID` (lê o `sub` do JWT autenticado).
  - `SecurityConfig`: sem sessão; `permitAll` para `POST /api/auth/**`, `/swagger-ui/**`, `/v3/api-docs/**`; `/api/admin/**` exige a permissão `ADMIN` (vinda da claim `admin == true`); todo o resto exige autenticação. CORS a partir de `bicoja.cors.allowed-origins`. Bean `PasswordEncoder` BCrypt.
  - `MeResponse(UUID id, String name, String email, String phone, UserStatus status, String rejectionReason, boolean canWork, boolean admin)`. `canWork` fica `false` até a Tarefa 5 incluir a verificação do perfil.
  - Endpoints: `POST /api/auth/register` → 201 `MeResponse`; `POST /api/auth/login` → 200 `{ "token": "..." }`; `GET /api/me` → `MeResponse`.
- `RegisterRequest(String name, String cpf, LocalDate birthDate, String phone, String email, String password, AddressDto address)`; `AddressDto(String cep, String street, String number, String complement, String neighborhood, String city, String state)`. Senha com no mínimo 8 caracteres. Usuários novos começam em `PENDING_DOCUMENTS`.

- [ ] **Passo 1: Escrever os testes que falham**
  - `CpfTest`: `isValid("529.982.247-25") == true`, `isValid("52998224725") == true`, `isValid("111.111.111-11") == false`, `isValid("529.982.247-24") == false`; `normalize("529.982.247-25") == "52998224725"`.
  - `AuthFlowIT`:
    - `register_thenLogin_thenMe_returnsPendingDocuments` → `$.status == "PENDING_DOCUMENTS"`, `$.canWork == false`.
    - `register_under18_returns422` (data de nascimento = hoje menos 17 anos) → mensagem `"É preciso ter 18 anos ou mais para usar o app."`.
    - `register_invalidCpf_returns400`.
    - `register_duplicateCpfDifferentFormatting_returns409` (primeiro `52998224725`, depois `529.982.247-25`). *(Ponto de atenção 2)*
    - `register_duplicateEmail_returns409`.
    - `login_wrongPassword_returns401` com a mensagem `"E-mail ou senha incorretos"`.
    - `me_withoutToken_returns401`.
- [ ] **Passo 2:** Rodar `mvn test -Dtest='CpfTest,AuthFlowIT'` → FALHA.
- [ ] **Passo 3:** `V1__users.sql`: tabela `users` conforme a seção 5.4 do DESIGN.md (`cpf` único, `email` único em minúsculas, `is_admin boolean not null default false`).
- [ ] **Passo 4:** Implementar os arquivos acima. A verificação de idade usa o `Clock` injetado. Guardar o CPF normalizado e o e-mail em minúsculas.
- [ ] **Passo 5:** Rodar os testes → PASSA.
- [ ] **Passo 6:** Commit `feat: sign-up, login and JWT`.

### Tarefa 3: Armazenamento de arquivos e envio de documentos

**Arquivos:**
- Criar: `db/migration/V2__user_documents.sql`
- Criar: `files/FileStorage.java`, `files/LocalDiskFileStorage.java`, `files/StoredFile.java`, `files/FileController.java`, `files/FileAccessPolicy.java`
- Criar: `users/DocumentType.java`, `users/UserDocument.java`, `users/UserDocumentRepository.java`, `users/DocumentService.java`, `users/DocumentController.java`
- Teste: `files/LocalDiskFileStorageTest.java`, `users/DocumentUploadIT.java`

**Interfaces:**
- Produz:
  - `FileStorage`: `String save(MultipartFile file)` (retorna uma chave aleatória; valida tipo e tamanho), `StoredFile load(String key)`; `StoredFile(Resource resource, String contentType)`.
  - `DocumentType { RG, CNH, SELFIE }`.
  - `DocumentService.upload(UUID userId, DocumentType type, MultipartFile file)`: substitui um documento existente do mesmo tipo; quando o usuário tem (RG ou CNH) **e** SELFIE e está em `PENDING_DOCUMENTS` ou `REJECTED`, passa para `PENDING_REVIEW` e limpa o `rejectionReason`. `List<UserDocument> list(UUID userId)`.
  - `FileAccessPolicy.canRead(UUID requesterId, boolean requesterIsAdmin, String fileKey): boolean`: dono do documento ou administrador. A Tarefa 8 amplia para as fotos de chegada.
  - Endpoints: `POST /api/me/documents/{type}` (campo multipart `file`) → 204; `GET /api/me/status` → `{ status, rejectionReason, documents: [type] }`; `GET /api/files/{key}` → bytes ou 403.

- [ ] **Passo 1: Escrever os testes que falham**
  - `LocalDiskFileStorageTest` (com `@TempDir`): `save_png_thenLoad_returnsSameBytes`; `save_pdf_throwsBadRequest` → mensagem `"Envie uma foto em JPEG ou PNG"`; `save_over5mb_throwsBadRequest` → `"Arquivo maior que 5 MB"`. Verificar o tipo real pelos primeiros bytes do arquivo, não só pelo cabeçalho.
  - `DocumentUploadIT`: `uploadRgAndSelfie_movesToPendingReview`; `uploadOnlySelfie_staysPendingDocuments`; `upload_pdf_returns400` e `upload_over5mb_returns400` (nada é salvo) *(Ponto de atenção 4)*; `getFile_ofAnotherUser_returns403`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar. Definir `spring.servlet.multipart.max-file-size=5MB`.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: upload ID document and selfie`.

### Tarefa 4: Análise de cadastros pelo administrador

**Arquivos:**
- Criar: `admin/AdminUserController.java`, `admin/dto/*`
- Modificar: `users/UserService.java` (incluir aprovar/recusar/buscar)
- Teste: `admin/AdminUserIT.java`

**Interfaces:**
- Produz:
  - `UserService.approve(UUID userId)`: só a partir de `PENDING_REVIEW`; caso contrário, 409 `"Este cadastro não está aguardando análise"`. `UserService.reject(UUID userId, String reason)`: motivo obrigatório (400 se vazio). `Page<User> search(UserStatus status /*opcional*/, Boolean works /*opcional*/, Pageable)`. O filtro `works` é ignorado até a Tarefa 5.
  - Endpoints: `GET /api/admin/users?status=&works=&page=` → página de `AdminUserSummary(id, name, cpf, status, age, canWork, createdAt)`; `GET /api/admin/users/{id}` → `AdminUserDetail` (todos os dados, idade, endereço, documentos com URLs `/api/files/{key}`); `POST /api/admin/users/{id}/approve` → 204; `POST /api/admin/users/{id}/reject` com corpo `{ "reason": "..." }` → 204.
- Auxiliares de teste (em `IntegrationTest`): `String adminToken()` (insere um administrador direto no banco), `String approvedUserToken(String email)` (insere um usuário `APPROVED` direto no banco).

- [ ] **Passo 1: Escrever os testes que falham** `AdminUserIT`: `approve_pendingUser_becomesApproved`; `reject_withReason_userSeesReasonInMe`; `reject_withoutReason_returns400`; `approve_userNotPendingReview_returns409`; `adminEndpoint_withUserToken_returns403`; `list_filterByStatus_returnsOnlyThatStatus`; `admin_canReadUserDocumentFile`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: admin approves and rejects sign-ups`.

### Tarefa 5: Categorias e perfil profissional

**Arquivos:**
- Criar: `db/migration/V3__categories_and_professional_profiles.sql`
- Criar: `jobs/Category.java`, `jobs/CategoryRepository.java`, `jobs/CategoryController.java`
- Criar: `users/ProfessionalProfile.java`, `users/ProfessionalProfileRepository.java`, `users/ProfessionalProfileService.java`, `users/ProfessionalProfileController.java`
- Modificar: `users/UserService.java` (`canWork` no `MeResponse`, filtro `works`)
- Teste: `users/ProfessionalProfileIT.java`

**Interfaces:**
- Produz:
  - A migração insere as categorias (slug, nome): `faxina` Faxina, `jardinagem` Jardinagem, `garcom` Garçom, `pedreiro` Pedreiro, `eletricista` Eletricista, `encanador` Encanador, `baba` Babá, `cozinheiro` Cozinheiro.
  - `ProfessionalProfile(userId, Set<Category> skills, int radiusKm, double lat, double lng, String bio)`; `radiusKm` de 1 a 50.
  - `ProfessionalProfileService`: `ProfessionalProfile upsert(UUID userId, ProfessionalProfileRequest)` (pelo menos uma habilidade), `Optional<ProfessionalProfile> find(UUID userId)`, `ProfessionalProfile requireProfile(UUID userId)` (403 `"Complete seu perfil de profissional para se candidatar"`).
  - `ProfessionalProfileRequest(Set<String> skillSlugs, int radiusKm, double lat, double lng, String bio)`.
  - Endpoints: `GET /api/categories` (para usuários autenticados); `PUT /api/me/professional-profile` → perfil; `GET /api/me/professional-profile` → perfil ou 404.

- [ ] **Passo 1: Escrever os testes que falham** `ProfessionalProfileIT`: `putProfile_thenMe_canWorkTrue`; `putProfile_noSkills_returns400`; `putProfile_unknownCategory_returns400`; `adminList_worksTrue_returnsOnlyUsersWithProfile`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: professional profile and categories`.

### Tarefa 6: Pedidos, busca por proximidade, notificações

**Arquivos:**
- Criar: `db/migration/V4__jobs.sql`
- Criar: `jobs/Job.java`, `jobs/JobStatus.java`, `jobs/JobRepository.java`, `jobs/JobService.java`, `jobs/JobController.java`, `jobs/dto/*`
- Criar: `notifications/NotificationSender.java`, `notifications/LogNotificationSender.java`
- Criar: `shared/GeoDistance.java`
- Teste: `shared/GeoDistanceTest.java`, `jobs/JobIT.java`

**Interfaces:**
- Produz:
  - `JobStatus { OPEN, HIRED, IN_PROGRESS, AWAITING_CONFIRMATION, COMPLETED, CANCELED }`.
  - Campos de `Job`: id, clientId, category, title, description, `List<String> tasks` (guardada como `text[]` ou `jsonb`), `Instant startsAt`, `Instant deadlineAt`, addressText, lat, lng, `BigDecimal price`, status, hiredProfessionalId, hiredAt, checkedInAt, finishedAt, completedAt, canceledAt.
  - `GeoDistance.meters(double lat1, double lng1, double lat2, double lng2): double` (haversine, raio da Terra 6 371 000 m).
  - `NotificationSender.send(UUID userId, String title, String body)`; `LogNotificationSender` registra em nível INFO.
  - `JobService`: `Job create(UUID clientId, CreateJobRequest)` (exige aprovação; `startsAt` no futuro; `deadlineAt` depois de `startsAt`; valor > 0), `Job get(UUID jobId)`, `Job getVisibleTo(UUID userId, UUID jobId)` (dono, profissional contratado ou qualquer profissional aprovado enquanto estiver OPEN; caso contrário 403), `List<Job> mine(UUID clientId)`, `void cancel(UUID clientId, UUID jobId)` (a Tarefa 7 amplia para HIRED), `List<NearbyJob> nearby(UUID professionalId)`, `void transition(Job job, JobStatus to)` (preenche a data/hora correspondente a partir do `Clock`).
  - Proximidade: OPEN, categoria entre as habilidades do perfil, `client_id <> eu`, distância ≤ `radiusKm`, ordenado por distância. Distância em km em SQL nativo: `6371 * acos(least(1, cos(radians(:lat)) * cos(radians(j.lat)) * cos(radians(j.lng) - radians(:lng)) + sin(radians(:lat)) * sin(radians(j.lat))))`. `NearbyJob(JobSummary job, double distanceKm)`.
  - Ao criar um pedido, notificar todo usuário aprovado com perfil cujas habilidades incluem a categoria e cujo raio alcança o pedido (`"Novo pedido perto de você"`).
  - Endpoints: `POST /api/jobs` → 201; `GET /api/jobs/mine`; `GET /api/jobs/nearby`; `GET /api/jobs/{id}`; `POST /api/jobs/{id}/cancel` → 204.

- [ ] **Passo 1: Escrever os testes que falham**
  - `GeoDistanceTest`: mesmo ponto → 0; Praça Alencastro (−15.5961, −56.0967) até o Shopping Pantanal (−15.5833, −56.0754) ≈ 2 690 m ± 50.
  - `JobIT`: `create_byPendingUser_returns403`; `create_deadlineBeforeStart_returns400`; `nearby_returnsOnlyMatchingCategoryWithinRadius_sortedByDistance`; `nearby_excludesOwnJobs`; `cancel_openJob_byOwner_becomesCanceled`; `cancel_byOtherUser_returns403`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: post jobs and find jobs nearby`.

### Tarefa 7: Candidaturas, contratação e pagamento simulado

**Arquivos:**
- Criar: `db/migration/V5__applications_and_payments.sql`
- Criar: `applications/JobApplication.java`, `applications/ApplicationStatus.java`, `applications/JobApplicationRepository.java`, `applications/ApplicationService.java`, `applications/ApplicationController.java`
- Criar: `payments/PaymentGateway.java`, `payments/FakePaymentGateway.java`, `payments/Payment.java`, `payments/PaymentStatus.java`, `payments/PaymentRepository.java`, `payments/PaymentService.java`
- Modificar: `jobs/JobService.java` (cancelar HIRED)
- Teste: `payments/PaymentServiceTest.java`, `applications/HiringIT.java`

**Interfaces:**
- Produz:
  - `ApplicationStatus { APPLIED, ACCEPTED, REJECTED }`; único por (job_id, professional_id).
  - `PaymentGateway`: `String hold(UUID jobId, BigDecimal amount)` (retorna a referência; pode lançar `ApiException.unprocessable("Pagamento recusado")`), `void release(String reference)`, `void refund(String reference)`. `FakePaymentGateway` sempre aprova, com referência `"FAKE-" + UUID`.
  - `PaymentStatus { HELD, RELEASED, REFUNDED }`.
  - `PaymentService`: `Payment hold(Job job)` (comissão = valor × `bicoja.commission-rate`, `RoundingMode.HALF_UP`, escala 2; líquido = valor − comissão), `Payment release(UUID jobId)`, `void refund(UUID jobId)`.
  - `ApplicationService`: `JobApplication apply(UUID professionalId, UUID jobId)` (aprovado + perfil; pedido OPEN; não pode ser o próprio pedido → 422 `"Você não pode se candidatar ao seu próprio pedido"`; duplicada → 409), `List<ApplicantView> listForJob(UUID clientId, UUID jobId)` (nome, média como profissional, número de serviços concluídos, distância; as notas vêm da Tarefa 10, retornar 0 até lá), `List<MyApplicationView> mine(UUID professionalId)`, `Job hire(UUID clientId, UUID jobId, UUID applicationId)`: só o dono; o pedido precisa estar OPEN (senão 409 `"Este pedido não está mais aberto"`); retém o pagamento; a escolhida → ACCEPTED, as outras → REJECTED; pedido → HIRED; notifica o profissional contratado.
  - `JobService.cancel` agora também aceita HIRED antes da chegada: reembolsa o pagamento, pedido → CANCELED, notifica o profissional.
  - Telefone visível: `GET /api/jobs/{id}` inclui `counterpartPhone` só quando o status ∈ {HIRED, IN_PROGRESS, AWAITING_CONFIRMATION, COMPLETED} e quem pede é o contratante ou o profissional contratado.
  - Endpoints: `POST /api/jobs/{id}/apply` → 201; `GET /api/jobs/{id}/applications`; `POST /api/jobs/{id}/hire/{applicationId}` → pedido; `GET /api/applications/mine`.

- [ ] **Passo 1: Escrever os testes que falham**
  - `PaymentServiceTest` (gateway com Mockito): valor `150.00`, taxa `0.10` → comissão `15.00`, líquido `135.00`; valor `99.99` → comissão `10.00`, líquido `89.99`.
  - `HiringIT`: `apply_withoutProfile_returns403`; `apply_ownJob_returns422`; `apply_twice_returns409`; `hire_acceptsChosen_rejectsOthers_holdsPayment`; `hire_whenJobNotOpen_returns409_andNoSecondPayment` *(Ponto de atenção 3)*; `hire_byOtherUser_returns403` *(Ponto de atenção 1)*; `jobDetail_revealsPhoneOnlyAfterHire`; `cancel_hiredJob_refundsPayment`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar. Usar trava pessimista (`@Lock(PESSIMISTIC_WRITE)`) ao carregar o pedido em `hire`.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: apply, hire and hold fake payment`.

### Tarefa 8: Registro de chegada

**Arquivos:**
- Criar: `db/migration/V6__checkins.sql`
- Criar: `checkin/Checkin.java`, `checkin/CheckinMethod.java`, `checkin/PhotoStatus.java`, `checkin/CheckinRepository.java`, `checkin/CheckinService.java`, `checkin/CheckinController.java`, `checkin/CheckinPolicy.java`
- Criar: `shared/TimeoutsScheduler.java`
- Modificar: `files/FileAccessPolicy.java` (fotos de chegada visíveis para o contratante do pedido, o profissional contratado e os administradores); `jobs/JobService.java` (cancelar HIRED fica bloqueado depois da chegada)
- Teste: `checkin/CheckinPolicyTest.java`, `checkin/CheckinIT.java`

**Interfaces:**
- Produz:
  - `CheckinPolicy.decide(Double distanceMeters /*null sem GPS*/, Double accuracyMeters): CheckinDecision { AUTO_ACCEPT, PHOTO_REQUIRED, REFUSED }`: AUTO_ACCEPT quando distância ≤ 100 e precisão ≤ 100; REFUSED quando distância > 300 (com precisão ≤ 100); nos outros casos PHOTO_REQUIRED (sem GPS, precisão ruim ou 100 < distância ≤ 300).
  - `CheckinService`:
    - `Checkin checkIn(UUID professionalId, UUID jobId, Double lat, Double lng, Double accuracyMeters, MultipartFile photo /*opcional*/)`: só o profissional contratado (403); pedido HIRED (409); janela `startsAt − 1h ≤ agora ≤ deadlineAt` (422 `"O registro de chegada abre 1 hora antes do início"` / `"O prazo deste serviço já terminou"`); AUTO_ACCEPT → pedido IN_PROGRESS; PHOTO_REQUIRED sem foto → 422 `"Tire uma foto do local para registrar a chegada"`; com foto → `PhotoStatus.PENDING`, notifica o contratante; REFUSED → 422 `"Você está a mais de 300 m do local do serviço"`.
    - `void reviewPhoto(UUID clientId, UUID jobId, boolean accept)`: aceitar → ACCEPTED, pedido IN_PROGRESS; recusar → REJECTED, pedido continua HIRED, notifica o profissional (ele pode enviar outra).
    - `int autoAcceptExpiredPhotos()`: fotos PENDING com mais de 15 min → aceitas, pedido IN_PROGRESS.
  - `TimeoutsScheduler` (`@EnableScheduling`, `@Scheduled(fixedDelay = 60_000)`) chama `checkinService.autoAcceptExpiredPhotos()`; a Tarefa 9 acrescenta a sua chamada.
  - Endpoints: `POST /api/jobs/{id}/checkin` (multipart: `lat`, `lng`, `accuracy`, `photo` opcional) → registro de chegada; `POST /api/jobs/{id}/checkin-photo/accept` e `/reject` → 204.

- [ ] **Passo 1: Escrever os testes que falham**
  - `CheckinPolicyTest`: (50, 10) → AUTO_ACCEPT; (100, 10) → AUTO_ACCEPT; (150, 10) → PHOTO_REQUIRED; (300, 10) → PHOTO_REQUIRED; (301, 10) → REFUSED; (50, 250) → PHOTO_REQUIRED; (null, null) → PHOTO_REQUIRED.
  - `CheckinIT` (substituir o `Clock` por um bean de relógio de teste ajustável): `checkin_within100m_jobInProgress`; `checkin_twoHoursBeforeStart_returns422`; `checkin_afterDeadline_returns422`; `checkin_at200mWithoutPhoto_returns422`; `checkin_at200mWithPhoto_clientRejects_thenSendsAgain_clientAccepts`; `photo_notReviewedFor15Min_autoAccepted`; `checkin_byNonHiredProfessional_returns403` *(Ponto de atenção 1)*; `cancel_afterCheckin_returns409`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: GPS check-in with photo fallback`.

### Tarefa 9: Conclusão, confirmação, liberação e carteira

**Arquivos:**
- Criar: `db/migration/V7__wallets.sql`
- Criar: `payments/WalletEntry.java`, `payments/WalletEntryRepository.java`, `payments/WalletService.java`, `payments/WalletController.java`
- Criar: `jobs/JobCompletionService.java`
- Modificar: `jobs/JobController.java`, `shared/TimeoutsScheduler.java`
- Teste: `jobs/CompletionIT.java`, `payments/WalletIT.java`

**Interfaces:**
- Produz:
  - Carteira = soma de `wallet_entries.amount` por usuário (créditos positivos, saques negativos); tipos de lançamento `JOB_PAYMENT`, `PIX_WITHDRAWAL`.
  - `JobCompletionService`: `void finish(UUID professionalId, UUID jobId)` (IN_PROGRESS → AWAITING_CONFIRMATION, notifica o contratante), `void confirm(UUID clientId, UUID jobId)` (AWAITING_CONFIRMATION → COMPLETED; `PaymentService.release`; `WalletService.credit(professionalId, net, jobId)`), `int autoConfirmExpired()` (AWAITING_CONFIRMATION com `finishedAt` há 24 h ou mais).
  - `WalletService`: `void credit(UUID userId, BigDecimal amount, UUID jobId)`, `BigDecimal balance(UUID userId)`, `List<WalletEntry> entries(UUID userId)`, `void withdraw(UUID userId, BigDecimal amount)` (valor > 0 e ≤ saldo; senão 422 `"Saldo insuficiente"` / `"Informe um valor maior que zero"`; registra o Pix simulado no log).
  - Endpoints: `POST /api/jobs/{id}/finish` → 204; `POST /api/jobs/{id}/confirm` → 204; `GET /api/wallet` → `{ balance, entries }`; `POST /api/wallet/withdraw` `{ amount }` → 204.

- [ ] **Passo 1: Escrever os testes que falham**
  - `CompletionIT`: `finish_thenConfirm_creditsNetToWallet` (valor 150.00 → saldo 135.00); `finish_whenNotInProgress_returns409`; `notConfirmedFor24h_autoConfirmed`; `confirm_byProfessional_returns403`.
  - `WalletIT`: `withdraw_partial_reducesBalance`; `withdraw_moreThanBalance_returns422` e `withdraw_zero_returns422`, saldo inalterado *(Ponto de atenção 5)*.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar; a confirmação roda numa única transação (status + liberação + crédito).
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: completion, payment release and wallet`.

### Tarefa 10: Avaliações

**Arquivos:**
- Criar: `db/migration/V8__reviews.sql`
- Criar: `reviews/Review.java`, `reviews/ReviewSide.java`, `reviews/ReviewRepository.java`, `reviews/ReviewService.java`, `reviews/ReviewController.java`
- Modificar: `applications/ApplicationService.java` (nota real no `ApplicantView`), `users/MeController.java` (notas no `/me`)
- Teste: `reviews/ReviewIT.java`

**Interfaces:**
- Produz:
  - `ReviewSide { AS_CLIENT, AS_PROFESSIONAL }`; única por (job_id, author_id).
  - `ReviewService`: `Review create(UUID authorId, UUID jobId, CreateReviewRequest)`: pedido COMPLETED (senão 409); o autor é o contratante (alvo = profissional, lado AS_PROFESSIONAL) ou o profissional contratado (alvo = contratante, lado AS_CLIENT; `jobMatchedDescription` obrigatório); estrelas de 1 a 5. `RatingSummary summary(UUID userId, ReviewSide side)` → `RatingSummary(double average, long count, long completedJobs)`. `List<ReviewView> forUser(UUID userId)`.
  - `CreateReviewRequest(int stars, Boolean jobMatchedDescription, String comment)`.
  - Endpoints: `POST /api/jobs/{id}/review` → 201; `GET /api/users/{id}/reviews` → `{ asClient: RatingSummary, asProfessional: RatingSummary, reviews: [...] }`.

- [ ] **Passo 1: Escrever os testes que falham** `ReviewIT`: `bothSidesReview_completedJob`; `review_beforeCompleted_returns409`; `review_twice_returns409`; `review_byStranger_returns403`; `professionalReview_withoutJobMatched_returns400`; `summary_separatesClientAndProfessionalAverages`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: mutual reviews`.

### Tarefa 11: Visão dos pedidos para o administrador

**Arquivos:**
- Criar: `admin/AdminJobController.java`, `admin/dto/AdminJobSummary.java`, `admin/dto/AdminJobDetail.java`
- Teste: `admin/AdminJobIT.java`

**Interfaces:**
- Consome: `JobService`, `CheckinService`, `PaymentService`, `ReviewService`.
- Produz: `GET /api/admin/jobs?status=&page=` → página de `AdminJobSummary(id, title, category, status, clientName, professionalName, price, startsAt)`; `status` também aceita `IN_PROGRESS_ANY`, que significa IN_PROGRESS ou AWAITING_CONFIRMATION (a etiqueta "em andamento" do backoffice). `GET /api/admin/jobs/{id}` → `AdminJobDetail` (contratante, profissional, horário/local/método/URL da foto da chegada, situação e valores do pagamento, as duas avaliações).

- [ ] **Passo 1: Escrever os testes que falham** `AdminJobIT`: `list_filterInProgressAny_returnsBothStatuses`; `detail_completedJob_includesCheckinPaymentAndReviews`; `list_withUserToken_returns403`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: admin job views`.

### Tarefa 12: Dados iniciais de desenvolvimento, documentação da API e roteiro da demo

**Arquivos:**
- Criar: `shared/dev/DevSeeder.java` (`@Profile("dev")`, `ApplicationRunner`)
- Criar: `src/main/resources/seed/` com imagem(ns) JPEG de exemplo para os documentos dos dados iniciais
- Modificar: `application-dev.yml` (senhas dos dados iniciais), `README.md` (contas da demo e roteiro da demo)
- Teste: `shared/dev/DevSeederIT.java`

**Interfaces:**
- Produz, de forma idempotente (não faz nada se o e-mail do administrador já existir):
  - `admin@bicoja.dev` (administrador); `contratante@bicoja.dev` (APPROVED, sem perfil); `profissional@bicoja.dev` (APPROVED, perfil: faxina + jardinagem, raio de 10 km, Centro Norte de Cuiabá); `pendente@bicoja.dev` (PENDING_REVIEW, com RG e selfie de exemplo).
  - Pedidos abertos do contratante em bairros reais de Cuiabá (por exemplo, Jardim das Américas, Boa Esperança, Coxipó), com títulos e valores realistas (por exemplo, "Faxina em casa de 3 quartos", R$ 180,00).
  - Um pedido (faxina) que começa 30 min depois da inicialização, com prazo 4 h depois, já HIRED com o profissional e um pagamento HELD, para que o registro de chegada possa ser mostrado na hora.
  - Swagger UI acessível em `/swagger-ui.html` sem login, com o botão "Authorize" para o JWT (`@SecurityScheme` bearer).

- [ ] **Passo 1: Escrever o teste que falha** `DevSeederIT` (`@ActiveProfiles("dev")`): depois da inicialização existem 4 usuários com as situações acima, o pedido contratado existe com `startsAt` ≈ agora + 30 min, e rodar os dados iniciais duas vezes não cria duplicados.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar a suíte inteira `mvn verify` → tudo PASSA.
- [ ] **Passo 5: Roteiro manual da demo** pelo Swagger: entrar como `profissional@bicoja.dev`, registrar a chegada no pedido dos dados iniciais e concluir; entrar como contratante e confirmar; conferir que a carteira mostra 90% do valor; os dois se avaliam; como administrador, aprovar `pendente@bicoja.dev` e ver o pedido como concluído. Relatar o que falhar.
- [ ] **Passo 6:** Commit `feat: dev seed data and API docs`.
