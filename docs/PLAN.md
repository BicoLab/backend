# Plano de construção do backend do Bico Já

> **Para agentes:** SUB-SKILL OBRIGATÓRIA: use superpowers:subagent-driven-development (recomendado) ou superpowers:executing-plans para executar este plano tarefa por tarefa. Os passos usam caixas de seleção (`- [ ]`) para acompanhamento.

**Objetivo:** uma API REST em Spring Boot que roda todo o fluxo da demo do Bico Já: cadastro com documento e selfie (aprovação automática, conferência pela equipe depois), publicação de pedidos, candidatura e mensagens por pedido, contratação com Pix simulado, registro de chegada por GPS, conclusão, contestação, cancelamento com reembolso, liberação do pagamento, carteira, avaliações mútuas, denúncias e suspensões.

**Revisão de 15/12/2026:** as Tarefas 3 em diante foram refeitas para o DESIGN.md revisado (propostas do Lucas aceitas por Rafael). As Tarefas 1 e 2 já estão prontas e não mudaram; o plano passou de 12 para 16 tarefas.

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
- **Contrato da API:** `docs/API.md` define os nomes e formatos de toda requisição e resposta, e o backoffice e o app mobile se apoiam nele. Se ele divergir das Interfaces deste plano, vale o `API.md`; mudar um endpoint exige atualizar os dois no mesmo commit, com a mensagem começando por `api:`.
- Chaves de configuração: `bicoja.jwt.secret`, `bicoja.jwt.ttl` (padrão `7d`), `bicoja.uploads-dir` (padrão `./data/uploads`), `bicoja.commission-rate` (padrão `0.05`), `bicoja.cors.allowed-origins` (padrão `http://localhost:5173`).
- Números do negócio (copiados da especificação): idade mínima 18 anos; chegada aceita automaticamente a até 100 m; foto obrigatória até 300 m; recusada acima de 300 m; foto aceita automaticamente depois de 15 min; conclusão confirmada automaticamente depois de 24 h; a janela de chegada abre 1 h antes do início e fecha no prazo; envio só de JPEG/PNG, no máximo 5 MB; comissão de 5%; Pix válido por 30 min; reembolso no cancelamento: mais de 6 h antes → 100%, de 2 h a 6 h → 90%, menos de 2 h → 80%, depois da chegada → 50%; contestação até 24 h depois da conclusão; suspensão de 7 dias, 30 dias ou sem prazo.
- Termos na interface: "contratante" e "profissional", nunca "empregador/empregado".
- **Git (fluxo do Rafael para a BicoLab):** cada tarefa tem seu próprio branch, criado a partir de `development` (por exemplo `feat/03-documents`), com o commit da tarefa. O branch entra em `development` (`git merge --no-ff`), os testes rodam em `development` e, com tudo passando, `development` entra em `main`, que é a versão de release. Os pushes vão para a BicoLab. Integração com API externa (pagamento de verdade, Serpro, SMS etc.) só quando o Rafael avisar.
- Todo teste de integração estende `IntegrationTest` (Tarefa 1) e precisa do Docker (ou Podman) rodando.

## Pontos de atenção na revisão

1. **Mexer no pedido de outra pessoa** (IDOR): qualquer ação num pedido feita por quem não é o contratante nem o profissional contratado daquele pedido deve retornar 403. O mesmo vale para conversas e denúncias. Testes nas Tarefas 7 (`send_byStranger_returns403`), 8 (`hire_byOtherUser_returns403`), 9 (`checkin_byNonHiredProfessional_returns403`) e 14 (`report_byStranger_returns403`).
2. **CPF digitado com ou sem pontuação** (`123.456.789-09` ou `12345678909`) deve ser tratado como o mesmo CPF, para que duplicados sejam detectados. Teste na Tarefa 2 (`register_duplicateCpfDifferentFormatting_returns409`).
3. **Contratar duas vezes / contratar num pedido que não está mais OPEN / pagar um Pix expirado** deve falhar com 409 e nunca criar um segundo pagamento. Testes na Tarefa 8 (`hire_whenJobNotOpen_returns409_andNoSecondPayment`, `hire_whileChargePending_returns409`, `pay_after30Min_returns409_andCanHireAgain`).
4. **Enviar algo que não é imagem ou um arquivo acima de 5 MB** deve retornar 400 com mensagem em pt-BR, sem salvar nada. Teste na Tarefa 3 (`upload_pdf_returns400`, `upload_over5mb_returns400`).
5. **Sacar mais que o saldo, ou um valor zero/negativo** deve retornar 422 e não alterar o saldo. Teste na Tarefa 10 (`withdraw_moreThanBalance_returns422`).
6. **Conta suspensa, devolvida ou encerrada tentando agir** (publicar, se candidatar, ser contratada) deve receber 403 com o motivo, mesmo com um JWT ainda válido. Testes nas Tarefas 6 (`create_byRejectedUser_returns403`) e 14 (`suspended_cannotPostApplyOrBeHired_returns403`).
7. **Telefone escondido para driblar o bloqueio das mensagens** (com espaços, parênteses ou pontos entre os dígitos) deve ser recusado antes do pagamento. Teste na Tarefa 7 (`ContactFilterTest`).
8. **Cancelamento exatamente no limite** (6 h ou 2 h antes) deve cair na faixa certa. Teste na Tarefa 11 (`CancellationPolicyTest`).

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
- Criar: `DocumentType.java`, `UserDocument.java`, `UserDocumentRepository.java`, `DocumentService.java`, `DocumentController.java` (Rafael começou em `users_documents/`; o pacote fica a critério dele)
- Modificar: `users/UserService.java` (`requireApproved` vira `requireActive`)
- Teste: `files/LocalDiskFileStorageTest.java`, `DocumentUploadIT.java`

**Interfaces:**
- Produz:
  - `FileStorage`: `String save(MultipartFile file)` (retorna uma chave aleatória; valida tipo e tamanho), `StoredFile load(String key)`; `StoredFile(Resource resource, String contentType)`.
  - `DocumentType { RG, CNH, SELFIE }`.
  - `DocumentService.upload(UUID userId, DocumentType type, MultipartFile file)`: substitui um documento existente do mesmo tipo; quando o usuário tem (RG ou CNH) **e** SELFIE e está em `PENDING_DOCUMENTS` ou `REJECTED`, passa para `PENDING_REVIEW` e limpa o `rejectionReason`. `List<UserDocument> list(UUID userId)`.
  - `UserService.requireActive(UUID id): User` (substitui `requireApproved`): passa com `PENDING_REVIEW` ou `APPROVED` (**aprovação automática**). Senão 403: `PENDING_DOCUMENTS` → `"Envie seu documento e sua selfie para usar o app"`; `REJECTED` → `"Seu cadastro foi devolvido. Veja o motivo e envie os documentos de novo"`. A Tarefa 4 acrescenta `CLOSED` e a Tarefa 14, a suspensão.
  - `FileAccessPolicy.canRead(UUID requesterId, boolean requesterIsAdmin, String fileKey): boolean`: dono do documento ou administrador. A Tarefa 9 amplia para as fotos de chegada.
  - Endpoints: `POST /api/me/documents/{type}` (campo multipart `file`) → 204; `GET /api/me/status` → `{ status, rejectionReason, canUseApp, documents: [type] }`; `GET /api/files/{key}` → bytes ou 403.

- [ ] **Passo 1: Escrever os testes que falham**
  - `LocalDiskFileStorageTest` (com `@TempDir`): `save_png_thenLoad_returnsSameBytes`; `save_pdf_throwsBadRequest` → mensagem `"Envie uma foto em JPEG ou PNG"`; `save_over5mb_throwsBadRequest` → `"Arquivo maior que 5 MB"`. Verificar o tipo real pelos primeiros bytes do arquivo, não só pelo cabeçalho.
  - `DocumentUploadIT`: `uploadRgAndSelfie_movesToPendingReview_andCanUseApp` (`$.canUseApp == true`); `uploadOnlySelfie_staysPendingDocuments_andCannotUseApp`; `upload_pdf_returns400` e `upload_over5mb_returns400` (nada é salvo) *(Ponto de atenção 4)*; `getFile_ofAnotherUser_returns403`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar. Definir `spring.servlet.multipart.max-file-size=5MB`.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: upload ID document and selfie`.

### Tarefa 4: Conferência dos cadastros pelo administrador

**Arquivos:**
- Criar: `db/migration/V3__user_closed_status.sql` (se o status tiver `check` no banco)
- Criar: `admin/AdminUserController.java`, `admin/dto/*`
- Modificar: `users/UserStatus.java` (acrescentar `CLOSED`), `users/UserService.java` (aprovar/devolver/buscar; `CLOSED` em `requireActive`)
- Teste: `admin/AdminUserIT.java`

**Interfaces:**
- Produz:
  - `UserStatus { PENDING_DOCUMENTS, PENDING_REVIEW, APPROVED, REJECTED, CLOSED }`. `CLOSED` → `requireActive` responde 403 `"Esta conta foi encerrada"`.
  - `UserService.approve(UUID userId)`: só a partir de `PENDING_REVIEW`; senão 409 `"Este cadastro não está aguardando conferência"`. `UserService.reject(UUID userId, String reason)` ("Devolver"): a partir de `PENDING_REVIEW` ou `APPROVED`, motivo obrigatório (400 se vazio). `Page<User> search(UserStatus status /*opcional*/, Boolean works /*opcional*/, Pageable)`. O filtro `works` é ignorado até a Tarefa 5.
  - Endpoints: `GET /api/admin/users?status=&works=&page=` → página de `AdminUserSummary` com os campos de `GET /admin/users` no `API.md` (nesta tarefa: `id, name, cpf, status, age, canWork, neighborhood, createdAt, documentsSentAt, documentType`; `skills` entra na Tarefa 5, as notas e `completedJobs` na 13, `suspended`/`suspension` na 14, até lá vazios ou zerados); `GET /api/admin/users/{id}` → `AdminUserDetail` (todos os dados, idade, endereço, documentos com URLs `/api/files/{key}`); `POST /api/admin/users/{id}/approve` → 204; `POST /api/admin/users/{id}/reject` com corpo `{ "reason": "..." }` → 204.
- Auxiliares de teste (em `IntegrationTest`): `String adminToken()` (insere um administrador direto no banco), `String activeUserToken(String email)` (insere um usuário `APPROVED` direto no banco), `String userTokenWithStatus(String email, UserStatus status)`.

- [ ] **Passo 1: Escrever os testes que falham** `AdminUserIT`: `approve_pendingReviewUser_becomesApproved`; `reject_withReason_userSeesReasonInStatus_andCannotUseApp`; `reject_thenResendDocuments_backToPendingReview`; `reject_withoutReason_returns400`; `approve_userNotPendingReview_returns409`; `adminEndpoint_withUserToken_returns403`; `list_filterByStatus_returnsOnlyThatStatus`; `admin_canReadUserDocumentFile`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: admin reviews sign-ups`.

### Tarefa 5: Categorias, perfil profissional e perfil público

**Arquivos:**
- Criar: `db/migration/V4__categories_profiles_social.sql`
- Criar: `jobs/Category.java`, `jobs/CategoryRepository.java`, `jobs/CategoryController.java`
- Criar: `users/ProfessionalProfile.java`, `users/ProfessionalProfileRepository.java`, `users/ProfessionalProfileService.java`, `users/ProfessionalProfileController.java`, `users/SocialHandles.java`, `users/PublicProfileController.java`
- Modificar: `users/User.java` (`linkedinUser`, `instagramUser`), `users/UserService.java` (`canWork` no `MeResponse`, filtro `works`)
- Teste: `users/SocialHandlesTest.java`, `users/ProfessionalProfileIT.java`

**Interfaces:**
- Produz:
  - A migração insere as categorias (slug, nome): `limpeza` Limpeza, `jardinagem` Jardinagem, `bar-restaurante` Bar e restaurante, `eventos` Eventos, `pintura` Pintura, `ajudante-obra` Ajudante de obra, `eletricista` Eletricista, `encanador` Encanador, `montagem-moveis` Montagem de móveis, `baba` Babá, `cozinheiro` Cozinheiro. Acrescenta `linkedin_user` e `instagram_user` em `users`.
  - `ProfessionalProfile(userId, Set<Category> skills, int radiusKm, double lat, double lng, Set<DayOfWeek> availableDays, String bio)`; `radiusKm` de 1 a 50; pelo menos uma habilidade e um dia.
  - `ProfessionalProfileService`: `ProfessionalProfile upsert(UUID userId, ProfessionalProfileRequest)`, `Optional<ProfessionalProfile> find(UUID userId)`, `ProfessionalProfile requireProfile(UUID userId)` (403 `"Complete seu perfil de profissional para se candidatar"`).
  - `ProfessionalProfileRequest(Set<String> skillSlugs, int radiusKm, double lat, double lng, Set<DayOfWeek> availableDays, String bio)`; dia vazio → 400 `"Marque pelo menos um dia"`.
  - `SocialHandles`: `String linkedin(String raw)` e `String instagram(String raw)` aceitam o link inteiro ou só o nome e devolvem só o nome; LinkedIn `^[A-Za-z0-9-]{3,100}$` (400 `"Use só letras, números e hífen, como em joana-silva."`); Instagram `^(?!.*\.\.)(?!\.)(?!.*\.$)[A-Za-z0-9._]{1,30}$`, sem o `@` (400 `"Use só letras, números, ponto e sublinhado, até 30 caracteres."`). Vazio remove o vínculo.
  - `PublicProfile(UUID id, String name, String neighborhood, YearMonth memberSince, List<String> skills, String linkedinUser, String instagramUser, RatingSummary asProfessional, RatingSummary asClient)`; as notas ficam zeradas até a Tarefa 13. **Nunca** inclui CPF, celular, e-mail ou endereço.
  - Endpoints: `GET /api/categories`; `PUT /api/me/professional-profile` → perfil; `GET /api/me/professional-profile` → perfil ou 404; `PUT /api/me/social` `{ linkedin, instagram }` → 204; `GET /api/users/{id}/profile` → `PublicProfile`.

- [ ] **Passo 1: Escrever os testes que falham**
  - `SocialHandlesTest`: `"https://www.linkedin.com/in/joana-silva/"` → `"joana-silva"`; `"https://instagram.com/joanadasilva.faxina?igsh=x"` → `"joanadasilva.faxina"`; `"@joana"` → `"joana"`; `"joana..silva"` (Instagram) → 400; `"jo"` (LinkedIn) → 400.
  - `ProfessionalProfileIT`: `putProfile_thenMe_canWorkTrue`; `putProfile_noSkills_returns400`; `putProfile_noDays_returns400`; `putProfile_unknownCategory_returns400`; `adminList_worksTrue_returnsOnlyUsersWithProfile`; `publicProfile_neverShowsCpfPhoneEmailOrAddress`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: professional and public profiles`.

### Tarefa 6: Pedidos, busca por proximidade, notificações

**Arquivos:**
- Criar: `db/migration/V5__jobs.sql`
- Criar: `jobs/Job.java`, `jobs/JobStatus.java`, `jobs/JobRepository.java`, `jobs/JobService.java`, `jobs/JobController.java`, `jobs/dto/*`
- Criar: `notifications/NotificationSender.java`, `notifications/LogNotificationSender.java`
- Criar: `shared/GeoDistance.java`
- Teste: `shared/GeoDistanceTest.java`, `jobs/JobIT.java`

**Interfaces:**
- Produz:
  - `JobStatus { OPEN, HIRED, IN_PROGRESS, AWAITING_CONFIRMATION, DISPUTED, COMPLETED, CANCELED }`.
  - Código curto `S-<n>` (coluna `code` única, de uma sequência do banco que começa em 20001), presente no `JobSummary`. As Tarefas 12 e 14 fazem o mesmo para contestações (`C-<n>`, começa em 1, pelo menos três dígitos) e denúncias (`D-<n>`, começa em 101).
  - Campos de `Job`: id, clientId, category, title, description, `List<String> tasks` (guardada como `text[]` ou `jsonb`), `Instant startsAt`, `Instant deadlineAt`, addressText, neighborhood, lat, lng, `BigDecimal price`, status, hiredProfessionalId, hiredAt, checkedInAt, finishedAt, completedAt, canceledAt.
  - `GeoDistance.meters(double lat1, double lng1, double lat2, double lng2): double` (haversine, raio da Terra 6 371 000 m).
  - `NotificationSender.send(UUID userId, String title, String body)`; `LogNotificationSender` registra em nível INFO.
  - `JobService`: `Job create(UUID clientId, CreateJobRequest)` (`requireActive`; `startsAt` no futuro; `deadlineAt` depois de `startsAt`; valor > 0), `Job get(UUID jobId)`, `Job getVisibleTo(UUID userId, UUID jobId)` (dono, profissional contratado ou qualquer usuário ativo com perfil enquanto estiver OPEN; caso contrário 403), `List<Job> mine(UUID clientId)`, `void cancelOpen(UUID clientId, UUID jobId)` (só OPEN; a Tarefa 11 trata os outros casos), `List<NearbyJob> nearby(UUID professionalId)`, `void transition(Job job, JobStatus to)` (preenche a data/hora correspondente a partir do `Clock`).
  - Proximidade: OPEN, categoria entre as habilidades do perfil, `client_id <> eu`, distância ≤ `radiusKm`, **dia da semana de `startsAt` (fuso de Cuiabá) entre os `availableDays`**, ordenado por distância. Distância em km em SQL nativo: `6371 * acos(least(1, cos(radians(:lat)) * cos(radians(j.lat)) * cos(radians(j.lng) - radians(:lng)) + sin(radians(:lat)) * sin(radians(j.lat))))`. `NearbyJob(JobSummary job, double distanceKm)`; o resumo mostra só o **bairro**, nunca o endereço completo.
  - Ao criar um pedido, notificar todo usuário ativo com perfil compatível (habilidade, raio e dia) (`"Novo pedido perto de você"`).
  - Endpoints: `POST /api/jobs` → 201; `GET /api/jobs/mine`; `GET /api/jobs/nearby`; `GET /api/jobs/{id}`; `POST /api/jobs/{id}/cancel` → 204 (só OPEN nesta tarefa).

- [ ] **Passo 1: Escrever os testes que falham**
  - `GeoDistanceTest`: mesmo ponto → 0; Praça Alencastro (−15.5961, −56.0967) até o Shopping Pantanal (−15.5833, −56.0754) ≈ 2 690 m ± 50.
  - `JobIT`: `create_byPendingDocumentsUser_returns403`; `create_byPendingReviewUser_returns201` (aprovação automática); `create_byRejectedUser_returns403`; `create_deadlineBeforeStart_returns400`; `nearby_returnsOnlyMatchingCategoryWithinRadius_sortedByDistance`; `nearby_excludesJobsOnDaysProfessionalDoesNotWork`; `nearby_excludesOwnJobs`; `nearby_showsNeighborhoodNotFullAddress`; `cancel_openJob_byOwner_becomesCanceled`; `cancel_byOtherUser_returns403`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: post jobs and find jobs nearby`.

### Tarefa 7: Candidaturas e mensagens por pedido

**Arquivos:**
- Criar: `db/migration/V6__applications_and_messages.sql`
- Criar: `applications/JobApplication.java`, `applications/ApplicationStatus.java`, `applications/JobApplicationRepository.java`, `applications/ApplicationService.java`, `applications/ApplicationController.java`
- Criar: `messages/Conversation.java`, `messages/Message.java`, `messages/ConversationRepository.java`, `messages/MessageRepository.java`, `messages/MessageService.java`, `messages/MessageController.java`, `messages/ContactFilter.java`
- Teste: `messages/ContactFilterTest.java`, `applications/ApplicationIT.java`, `messages/MessageIT.java`

**Interfaces:**
- Produz:
  - `ApplicationStatus { APPLIED, ACCEPTED, REJECTED }`; única por (job_id, professional_id).
  - `ApplicationService`: `JobApplication apply(UUID professionalId, UUID jobId, String firstMessage /*opcional*/)` (`requireActive` + perfil; pedido OPEN; não pode ser o próprio pedido → 422 `"Você não pode se candidatar ao seu próprio pedido"`; duplicada → 409); cria a conversa (e a primeira mensagem, se houver) e notifica o contratante. `List<ApplicantView> listForJob(UUID clientId, UUID jobId)` (nome, notas, número de serviços, distância, serviços que faz, primeira mensagem; notas zeradas até a Tarefa 13), `List<MyApplicationView> mine(UUID professionalId)`.
  - `ContactFilter.containsContact(String text): boolean`: telefone `(\d[\s.\-()]*){8,}` ou, sem diferenciar maiúsculas, `whats|zap|wpp|insta|@\w{3,}`; `insta` só conta sozinho ou em "instagram", para não recusar "instalar" e "instante".
  - `MessageService`: `Message send(UUID senderId, UUID conversationId, String text)` (só o contratante do pedido ou o profissional da conversa → senão 403; texto de 1 a 1 000 caracteres; **enquanto o pedido não estiver contratado com esse profissional**, `ContactFilter` positivo → 422 `"Telefone e redes sociais só aparecem depois do pagamento"`), `List<ConversationView> list(UUID userId, Role role /*CLIENT, PROFESSIONAL ou nulo*/)` (com contagem de não lidas), `List<Message> messages(UUID userId, UUID conversationId, Instant after /*opcional*/)` (marca como lidas).
  - Endpoints: `POST /api/jobs/{id}/apply` `{ message }` → 201; `GET /api/jobs/{id}/applications`; `GET /api/applications/mine`; `GET /api/conversations?role=`; `GET /api/conversations/{id}/messages?after=`; `POST /api/conversations/{id}/messages` `{ text }` → 201.

- [ ] **Passo 1: Escrever os testes que falham**
  - `ContactFilterTest`: `"me chama no 65 99118-1188"` → true; `"(65) 9 9118 1188"` → true; `"chama no zap"` → true; `"meu insta é @joana.faxina"` → true; `"Chego às 7h, são uns 12 metros"` → false; `"Fica R$ 220,00"` → false.
  - `ApplicationIT`: `apply_withoutProfile_returns403`; `apply_ownJob_returns422`; `apply_twice_returns409`; `apply_opensConversationWithFirstMessage`.
  - `MessageIT`: `send_phoneBeforePayment_returns422_andNothingSaved`; `send_byStranger_returns403` *(Ponto de atenção 1)*; `list_filterByRole_separatesHiringAndWorking`; `messages_after_returnsOnlyNewer_andMarksRead`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: applications and per-job messages`.

### Tarefa 8: Contratação e pagamento por Pix simulado

**Arquivos:**
- Criar: `db/migration/V7__payments.sql`
- Criar: `payments/PaymentGateway.java`, `payments/PixCharge.java`, `payments/FakePaymentGateway.java`, `payments/Payment.java`, `payments/PaymentStatus.java`, `payments/PaymentRepository.java`, `payments/PaymentService.java`, `payments/DevPaymentController.java` (`@Profile("dev")`)
- Criar: `shared/TimeoutsScheduler.java`
- Modificar: `applications/ApplicationService.java` (escolher candidato), `application.yml` (`bicoja.commission-rate: 0.05`), `messages/MessageService.java` (sem filtro depois do pagamento)
- Teste: `payments/PaymentServiceTest.java`, `applications/HiringIT.java`

**Interfaces:**
- Produz:
  - `PaymentGateway`: `PixCharge createPixCharge(UUID paymentId, BigDecimal amount, Instant expiresAt)`, `void release(String reference)`, `void refund(String reference, BigDecimal amount)`. `PixCharge(String reference, String copyPasteCode, Instant expiresAt)`. `FakePaymentGateway` sempre aprova, com referência `"FAKE-" + UUID` e um código copia e cola de exemplo.
  - `PaymentStatus { AWAITING_PAYMENT, HELD, RELEASED, REFUNDED, PARTIALLY_REFUNDED, EXPIRED }`. `Payment`: jobId, applicationId, amount, commission, net, status, reference, pixCode, expiresAt, refundedAmount.
  - `PaymentService`: `Payment createCharge(Job job, UUID applicationId)` (comissão = valor × `bicoja.commission-rate`, `RoundingMode.HALF_UP`, escala 2; líquido = valor − comissão; validade de **30 min** pelo `Clock`), `Payment markPaid(UUID paymentId)` (só `AWAITING_PAYMENT` dentro da validade; expirado → 409 `"Este Pix expirou. Escolha o profissional de novo para gerar outro."`), `Payment release(UUID jobId)`, `Payment refund(UUID jobId, BigDecimal amount)` (`REFUNDED` se for o valor inteiro, senão `PARTIALLY_REFUNDED`), `int expireCharges()`.
  - `ApplicationService.hire(UUID clientId, UUID jobId, UUID applicationId): HireResponse(paymentId, pixCode, expiresAt, amount)`: só o dono; pedido OPEN (senão 409 `"Este pedido não está mais aberto"`); já existe cobrança `AWAITING_PAYMENT` válida → 409 `"Já existe um pagamento em andamento para este pedido"`.
  - Ao pagar (`markPaid`): pagamento `HELD`; a candidatura escolhida → ACCEPTED, as outras → REJECTED; pedido → HIRED com `hiredProfessionalId`; notifica o profissional contratado e os recusados.
  - Telefone e endereço completo: `GET /api/jobs/{id}` inclui `counterpartPhone` e `addressText` para o profissional só quando o status ∈ {HIRED, IN_PROGRESS, AWAITING_CONFIRMATION, DISPUTED, COMPLETED} e quem pede é o profissional contratado; o contratante sempre vê o próprio endereço.
  - `TimeoutsScheduler` (`@EnableScheduling`, `@Scheduled(fixedDelay = 60_000)`) chama `paymentService.expireCharges()`; as Tarefas 9 e 10 acrescentam as suas chamadas.
  - Endpoints: `POST /api/jobs/{id}/hire/{applicationId}` → `HireResponse`; `POST /api/dev/payments/{id}/paid` → 204 (só no perfil `dev`; no perfil `test` o bean é registrado pelo teste).

- [ ] **Passo 1: Escrever os testes que falham**
  - `PaymentServiceTest` (gateway com Mockito): valor `150.00`, taxa `0.05` → comissão `7.50`, líquido `142.50`; valor `99.99` → comissão `5.00`, líquido `94.99`; valor `200.00` → comissão `10.00`, líquido `190.00`.
  - `HiringIT`: `hire_returnsPix_jobStaysOpen`; `pay_acceptsChosen_rejectsOthers_jobHired_paymentHeld`; `hire_whileChargePending_returns409`; `pay_after30Min_returns409_andCanHireAgain`; `hire_whenJobNotOpen_returns409_andNoSecondPayment` *(Ponto de atenção 3)*; `hire_byOtherUser_returns403` *(Ponto de atenção 1)*; `jobDetail_revealsPhoneAndAddressOnlyAfterPayment`; `messages_afterPayment_allowPhoneNumbers`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar. Usar trava pessimista (`@Lock(PESSIMISTIC_WRITE)`) ao carregar o pedido em `hire` e em `markPaid`.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: hire with simulated Pix payment`.

### Tarefa 9: Registro de chegada

**Arquivos:**
- Criar: `db/migration/V8__checkins.sql`
- Criar: `checkin/Checkin.java`, `checkin/CheckinMethod.java`, `checkin/PhotoStatus.java`, `checkin/CheckinRepository.java`, `checkin/CheckinService.java`, `checkin/CheckinController.java`, `checkin/CheckinPolicy.java`
- Modificar: `files/FileAccessPolicy.java` (fotos de chegada visíveis para o contratante do pedido, o profissional contratado e os administradores), `shared/TimeoutsScheduler.java`
- Teste: `checkin/CheckinPolicyTest.java`, `checkin/CheckinIT.java`

**Interfaces:**
- Produz:
  - `CheckinPolicy.decide(Double distanceMeters /*null sem GPS*/, Double accuracyMeters): CheckinDecision { AUTO_ACCEPT, PHOTO_REQUIRED, REFUSED }`: AUTO_ACCEPT quando distância ≤ 100 e precisão ≤ 100; REFUSED quando distância > 300 (com precisão ≤ 100); nos outros casos PHOTO_REQUIRED (sem GPS, precisão ruim ou 100 < distância ≤ 300).
  - `CheckinService`:
    - `Checkin checkIn(UUID professionalId, UUID jobId, Double lat, Double lng, Double accuracyMeters, MultipartFile photo /*opcional*/)`: só o profissional contratado (403); pedido HIRED (409); janela `startsAt − 1h ≤ agora ≤ deadlineAt` (422 `"O registro de chegada abre 1 hora antes do início"` / `"O prazo deste serviço já terminou"`); AUTO_ACCEPT → pedido IN_PROGRESS; PHOTO_REQUIRED sem foto → 422 `"Tire uma foto do local para registrar a chegada"`; com foto → `PhotoStatus.PENDING`, notifica o contratante; REFUSED → 422 `"Você está a mais de 300 m do local do serviço"`.
    - `void reviewPhoto(UUID clientId, UUID jobId, boolean accept)`: aceitar → ACCEPTED, pedido IN_PROGRESS; recusar → REJECTED, pedido continua HIRED, notifica o profissional (ele pode enviar outra).
    - `int autoAcceptExpiredPhotos()`: fotos PENDING com mais de 15 min → aceitas, pedido IN_PROGRESS.
  - Endpoints: `POST /api/jobs/{id}/checkin` (multipart: `lat`, `lng`, `accuracy`, `photo` opcional) → registro de chegada; `POST /api/jobs/{id}/checkin-photo/accept` e `/reject` → 204.

- [ ] **Passo 1: Escrever os testes que falham**
  - `CheckinPolicyTest`: (50, 10) → AUTO_ACCEPT; (100, 10) → AUTO_ACCEPT; (150, 10) → PHOTO_REQUIRED; (300, 10) → PHOTO_REQUIRED; (301, 10) → REFUSED; (50, 250) → PHOTO_REQUIRED; (null, null) → PHOTO_REQUIRED.
  - `CheckinIT` (substituir o `Clock` por um bean de relógio de teste ajustável): `checkin_within100m_jobInProgress`; `checkin_twoHoursBeforeStart_returns422`; `checkin_afterDeadline_returns422`; `checkin_at200mWithoutPhoto_returns422`; `checkin_at200mWithPhoto_clientRejects_thenSendsAgain_clientAccepts`; `photo_notReviewedFor15Min_autoAccepted`; `checkin_byNonHiredProfessional_returns403` *(Ponto de atenção 1)*.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: GPS check-in with photo fallback`.

### Tarefa 10: Conclusão, confirmação, liberação e carteira

**Arquivos:**
- Criar: `db/migration/V9__wallets.sql`
- Criar: `payments/WalletEntry.java`, `payments/WalletEntryRepository.java`, `payments/WalletService.java`, `payments/WalletController.java`
- Criar: `jobs/JobCompletionService.java`
- Modificar: `jobs/JobController.java`, `shared/TimeoutsScheduler.java`
- Teste: `jobs/CompletionIT.java`, `payments/WalletIT.java`

**Interfaces:**
- Produz:
  - Carteira = soma de `wallet_entries.amount` por usuário (créditos positivos, saques negativos); tipos de lançamento `JOB_PAYMENT`, `CANCELLATION_RETAINED` (Tarefa 11), `PIX_WITHDRAWAL`; saque com `WithdrawalStatus` `PROCESSING` / `PAID` (o simulado já nasce `PAID`).
  - `JobCompletionService`: `void finish(UUID professionalId, UUID jobId)` (IN_PROGRESS → AWAITING_CONFIRMATION, notifica o contratante), `void confirm(UUID clientId, UUID jobId)` (AWAITING_CONFIRMATION → COMPLETED; `PaymentService.release`; `WalletService.credit(professionalId, net, jobId, JOB_PAYMENT)`), `int autoConfirmExpired()` (só AWAITING_CONFIRMATION com `finishedAt` há 24 h ou mais; DISPUTED nunca é confirmado sozinho).
  - `WalletService`: `void credit(UUID userId, BigDecimal amount, UUID jobId, EntryType type)`, `BigDecimal balance(UUID userId)`, `List<WalletEntry> entries(UUID userId)`, `void withdraw(UUID userId, BigDecimal amount)` (valor > 0 e ≤ saldo; senão 422 `"Saldo insuficiente"` / `"Informe um valor maior que zero"`; registra o Pix simulado no log).
  - Endpoints: `POST /api/jobs/{id}/finish` → 204; `POST /api/jobs/{id}/confirm` → 204; `GET /api/wallet` → `{ balance, entries }`; `POST /api/wallet/withdraw` `{ amount }` → 204.

- [ ] **Passo 0: Ajustes decididos pelo Rafael em 29/12/2026**, antes dos outros passos e num commit próprio, também com TDD. O `API.md` já traz os campos.
  - `GET /api/me`: `cpfMasked` (`***.982.247-**`), `birthDate` e `address`. Testes: `me_returnsMaskedCpfBirthDateAndAddress`; `me_neverReturnsFullCpf`.
  - `JobDetail`: `locationApproximate`. Só o contratante, o profissional contratado depois do pagamento e o administrador recebem o ponto exato; os outros recebem `lat` e `lng` arredondados a 2 casas e `locationApproximate: true`. Testes: `detail_beforeHiring_showsApproximateLocation`; `detail_forClientAndHiredProfessional_showsExactLocation`.
  - `GET /api/jobs/nearby`: só pedidos com `startsAt` depois de agora, pelo `Clock` injetado. Testes: `nearby_excludesJobsAlreadyStarted`; `nearby_excludesCanceledJobs`.
  - Commit `api: personal data in me and approximate location before hiring`.
- [ ] **Passo 1: Escrever os testes que falham**
  - `CompletionIT`: `finish_thenConfirm_creditsNetToWallet` (valor 200.00 → saldo 190.00); `finish_whenNotInProgress_returns409`; `notConfirmedFor24h_autoConfirmed`; `confirm_byProfessional_returns403`.
  - `WalletIT`: `withdraw_partial_reducesBalance`; `withdraw_moreThanBalance_returns422` e `withdraw_zero_returns422`, saldo inalterado *(Ponto de atenção 5)*.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar; a confirmação roda numa única transação (status + liberação + crédito).
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: completion, payment release and wallet`.

### Tarefa 11: Cancelamento com reembolso pela antecedência

**Arquivos:**
- Criar: `jobs/CancellationPolicy.java`, `jobs/CancellationService.java`, `jobs/dto/CancellationResult.java`
- Modificar: `jobs/JobController.java` (`/cancel` passa a usar o `CancellationService`)
- Teste: `jobs/CancellationPolicyTest.java`, `jobs/CancellationIT.java`

**Interfaces:**
- Produz:
  - `CancellationPolicy.refundPercent(JobStatus status, Instant startsAt, Instant now): int`: OPEN → 0 (não há pagamento); HIRED com `startsAt − now` **maior que 6 h** → 100; **de 2 h a 6 h** (inclusive) → 90; **menos de 2 h** (inclusive depois do horário, ainda sem chegada) → 80; IN_PROGRESS (depois da chegada) → 50. AWAITING_CONFIRMATION, DISPUTED, COMPLETED, CANCELED → 409 `"Este pedido não pode mais ser cancelado"`.
  - `CancellationService.cancel(UUID clientId, UUID jobId): CancellationResult(int refundPercent, BigDecimal refunded, BigDecimal retained)`: só o contratante (403); reembolso = valor × percentual, `HALF_UP`, escala 2; `PaymentService.refund`; pedido → CANCELED; a parte retida vai para a carteira do profissional, descontados os 5% de comissão, como `CANCELLATION_RETAINED` (**decisão provisória**: DESIGN.md seção 10 ainda tem essa pergunta em aberto); notifica o profissional.
  - `GET /api/jobs/{id}/cancel-preview` → `CancellationResult` (para o app mostrar quanto volta antes de confirmar).

- [ ] **Passo 1: Escrever os testes que falham**
  - `CancellationPolicyTest` (início às 12h00): agora 05h59 → 100; 06h00 → 90; 10h00 → 90; 10h01 → 80; 12h30 sem chegada → 80; IN_PROGRESS → 50; OPEN → 0; AWAITING_CONFIRMATION → 409.
  - `CancellationIT`: `cancel_hired7hBefore_refundsAll`; `cancel_hired1hBefore_refunds80_andCreditsRetainedToProfessional` (valor 200.00 → reembolso 160.00, carteira 38.00); `cancel_afterCheckin_refunds50`; `cancel_awaitingConfirmation_returns409`; `cancel_byProfessional_returns403`; `cancelPreview_matchesCancel`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: cancellation with refund by notice`.

### Tarefa 12: Contestação da conclusão

**Arquivos:**
- Criar: `db/migration/V10__disputes.sql`
- Criar: `disputes/Dispute.java`, `disputes/DisputeReason.java`, `disputes/DisputeStatus.java`, `disputes/DisputeDecision.java`, `disputes/DisputeRepository.java`, `disputes/DisputeService.java`, `disputes/DisputeController.java`, `admin/AdminDisputeController.java`
- Teste: `disputes/DisputeIT.java`

**Interfaces:**
- Produz:
  - `DisputeReason { INCOMPLETE, POORLY_DONE, DAMAGE }`, `DisputeStatus { OPEN, RESOLVED }`, `DisputeDecision { RELEASE, REFUND }`.
  - `DisputeService`: `Dispute open(UUID clientId, UUID jobId, DisputeReason reason, String description)` (só o contratante; pedido AWAITING_CONFIRMATION e `finishedAt` há menos de 24 h, senão 409 `"O prazo para contestar terminou"`; descrição obrigatória → 400 `"Escreva o que aconteceu para a equipe analisar."`; pedido → DISPUTED; notifica o profissional), `void respond(UUID professionalId, UUID jobId, String response)` (uma vez; só o profissional contratado), `void decide(UUID adminId, UUID disputeId, DisputeDecision decision, String note)`: RELEASE → pedido COMPLETED, liberação e crédito como em `confirm`; REFUND → pedido CANCELED, reembolso de 100%. `Page<Dispute> search(DisputeStatus status, Pageable)`.
  - Endpoints: `POST /api/jobs/{id}/dispute` `{ reason, description }` → 201; `POST /api/jobs/{id}/dispute/response` `{ text }` → 204; `GET /api/admin/disputes?status=`; `POST /api/admin/disputes/{id}/decide` `{ decision, note }` → 204.

- [ ] **Passo 1: Escrever os testes que falham** `DisputeIT`: `dispute_within24h_jobDisputed_paymentStillHeld`; `dispute_after24h_returns409`; `disputedJob_notAutoConfirmed`; `professional_respondsOnce`; `adminDecidesRelease_creditsProfessional`; `adminDecidesRefund_refundsClient_jobCanceled`; `dispute_byProfessional_returns403`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: completion disputes`.

### Tarefa 13: Avaliações

**Arquivos:**
- Criar: `db/migration/V11__reviews.sql`
- Criar: `reviews/Review.java`, `reviews/ReviewSide.java`, `reviews/ReviewRepository.java`, `reviews/ReviewService.java`, `reviews/ReviewController.java`
- Modificar: `applications/ApplicationService.java` (notas reais no `ApplicantView`), `users/PublicProfileController.java` (notas e avaliações recentes)
- Teste: `reviews/ReviewIT.java`

**Interfaces:**
- Produz:
  - `ReviewSide { AS_CLIENT, AS_PROFESSIONAL }`; única por (job_id, author_id).
  - `ReviewService`: `Review create(UUID authorId, UUID jobId, CreateReviewRequest)`: pedido COMPLETED (senão 409); o autor é o contratante (alvo = profissional, lado AS_PROFESSIONAL) ou o profissional contratado (alvo = contratante, lado AS_CLIENT; `jobMatchedDescription` obrigatório); estrelas de 1 a 5. `RatingSummary summary(UUID userId, ReviewSide side)` → `RatingSummary(double average, long count, long completedJobs)`. `List<ReviewView> forUser(UUID userId)`.
  - `CreateReviewRequest(int stars, Boolean jobMatchedDescription, String comment)`.
  - `JobDetail.reviewedByMe` (decidido pelo Rafael em 29/12/2026): `true` depois que quem consulta avaliou a outra parte.
  - Endpoints: `POST /api/jobs/{id}/review` → 201; `GET /api/users/{id}/reviews` → `{ asClient: RatingSummary, asProfessional: RatingSummary, reviews: [...] }`.

- [ ] **Passo 1: Escrever os testes que falham** `ReviewIT`: `bothSidesReview_completedJob`; `review_beforeCompleted_returns409`; `review_twice_returns409`; `review_byStranger_returns403`; `professionalReview_withoutJobMatched_returns400`; `detail_afterMyReview_showsReviewedByMe`; `summary_separatesClientAndProfessionalAverages`; `publicProfile_showsRatings`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: mutual reviews`.

### Tarefa 14: Denúncias e suspensões

**Arquivos:**
- Criar: `db/migration/V12__reports_and_suspensions.sql`
- Criar: `reports/Report.java`, `reports/ReportReason.java`, `reports/Severity.java`, `reports/ReportStatus.java`, `reports/ReportDecision.java`, `reports/ReportRepository.java`, `reports/ReportService.java`, `reports/ReportController.java`
- Criar: `users/Suspension.java`, `users/SuspensionOrigin.java`, `users/SuspensionRepository.java`, `users/SuspensionService.java`
- Criar: `admin/AdminReportController.java`, `admin/AdminSuspensionController.java`
- Modificar: `users/UserService.java` (`requireActive` recusa conta suspensa), `users/dto/MeResponse.java` (suspensão vigente)
- Teste: `reports/ReportIT.java`, `users/SuspensionIT.java`

**Interfaces:**
- Produz:
  - `ReportReason`, cada um com gravidade fixa (sugestão do Claude; textos em pt-BR no DTO): `SEVERE`: `THREAT` "Ameaça ou agressão", `HARASSMENT` "Assédio", `THEFT_OR_DAMAGE` "Furto ou dano de propósito"; `MODERATE`: `OFF_LISTING_WORK` "Pediu serviço fora do anúncio", `OFF_APP_PAYMENT` "Pediu pagamento por fora do app", `NO_SHOW` "Faltou sem avisar"; `MINOR`: `LATE` "Atraso", `LAST_MINUTE_CHANGE` "Mudou o horário em cima da hora", `OTHER` "Outro".
  - `ReportService`: `Report create(UUID reporterId, UUID jobId, ReportReason reason, String description)` (só o contratante ou o profissional contratado do pedido, a partir de HIRED; o denunciado é a outra parte; uma por (pedido, autor) → senão 409 `"Você já denunciou esta pessoa neste pedido"`; `SEVERE` → `SuspensionService.suspendAutomatically(reportedId, report)` e notifica a equipe), `void decide(UUID adminId, UUID reportId, ReportDecision decision)`: para `SEVERE`, só `CLOSE_ACCOUNT` (status `CLOSED`), `SUSPEND_30_DAYS` (a suspensão automática passa a terminar em 30 dias) ou `REVOKE` (revoga a automática); para as outras, só `WARN` (notifica o denunciado), `SUSPEND_7_DAYS` ou `ARCHIVE`; decisão incompatível → 400. `Page<Report> search(ReportStatus status, Pageable)`.
  - `SuspensionService`: `Suspension suspend(UUID adminId, UUID userId, int days /*7, 30 ou 0 = sem prazo*/, String reason)` (motivo obrigatório → 400 `"Escreva o motivo. A pessoa recebe esse texto."`), `Suspension suspendAutomatically(UUID userId, Report report)` (sem prazo, origem `AUTOMATIC`), `void revoke(UUID adminId, UUID suspensionId)`, `Optional<Suspension> active(UUID userId)` (vigente = não revogada e `endsAt` vazio ou no futuro, calculado na consulta, sem tarefa agendada), `List<Suspension> listActive()`.
  - `requireActive` com suspensão vigente → 403 `"Sua conta está suspensa até dd/MM/aaaa"` ou `"Sua conta está suspensa"` (sem prazo).
  - Endpoints: `POST /api/jobs/{id}/report` `{ reason, description }` → 201; `GET /api/admin/reports?status=`; `POST /api/admin/reports/{id}/decide` `{ decision }` → 204; `GET /api/admin/suspensions`; `POST /api/admin/users/{id}/suspend` `{ days, reason }` → 201; `POST /api/admin/suspensions/{id}/revoke` → 204.

- [ ] **Passo 1: Escrever os testes que falham**
  - `ReportIT`: `severeReport_suspendsReportedImmediately`; `minorReport_doesNotSuspend`; `report_byStranger_returns403` *(Ponto de atenção 1)*; `report_twice_returns409`; `decideCloseAccount_userClosed_cannotLogInToAct`; `decideRevoke_userActiveAgain`; `decideWarn_onSevere_returns400`.
  - `SuspensionIT`: `suspended_cannotPostApplyOrBeHired_returns403` *(Ponto de atenção 6)*; `suspension7Days_endsByItself` (relógio de teste + 7 dias); `suspendWithoutReason_returns400`; `me_showsActiveSuspensionAndReason`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: reports and suspensions`.

### Tarefa 15: Visões do administrador: pendências, serviços e pagamentos

**Arquivos:**
- Criar: `admin/AdminJobController.java`, `admin/AdminPaymentController.java`, `admin/AdminPendingController.java`, `admin/dto/AdminJobSummary.java`, `admin/dto/AdminJobDetail.java`, `admin/dto/AdminPaymentEntry.java`, `admin/dto/PendingSummary.java`
- Teste: `admin/AdminJobIT.java`, `admin/AdminPaymentIT.java`

**Interfaces:**
- Consome: `JobService`, `CheckinService`, `PaymentService`, `WalletService`, `DisputeService`, `ReportService`, `ReviewService`.
- Produz:
  - `GET /api/admin/jobs?status=&page=` → página de `AdminJobSummary(id, title, category, neighborhood, status, clientName, professionalName, applicantsCount, price, startsAt)`; `status` também aceita `IN_PROGRESS_ANY` = IN_PROGRESS, AWAITING_CONFIRMATION ou DISPUTED (a etiqueta "em andamento" do backoffice). `GET /api/admin/jobs/{id}` → `AdminJobDetail` (contratante, profissional, horário/local/método/URL da foto da chegada, situação e valores do pagamento, contestação, as duas avaliações).
  - `GET /api/admin/payments?type=held|released|refund|withdrawal&page=` → página de `AdminPaymentEntry(Instant at, AdminPaymentType type /*HELD, RELEASED, REFUND, WITHDRAWAL*/, String jobCode, UUID jobId /*nulo nos saques*/, UUID userId, BigDecimal amount, BigDecimal commission /*só nas liberações*/, String status)`, mais recente primeiro, e os totais do mês por tipo.
  - `GET /api/admin/pending` → `PendingSummary(long signUpsToReview, long openSevereReports, long openReports, long openDisputes, List<AutomaticSuspensionView> automaticSuspensionsAwaitingDecision)`.

- [ ] **Passo 1: Escrever os testes que falham**
  - `AdminJobIT`: `list_filterInProgressAny_includesDisputed`; `detail_completedJob_includesCheckinPaymentAndReviews`; `list_withUserToken_returns403`.
  - `AdminPaymentIT`: `payments_releasedEntry_showsCommission` (valor 200.00 → comissão 10.00); `payments_filterRefund_returnsOnlyRefunds`; `pending_countsSignUpsReportsAndDisputes`.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar → PASSA.
- [ ] **Passo 5:** Commit `feat: admin pending, jobs and payments views`.

### Tarefa 16: Dados iniciais de desenvolvimento, documentação da API e roteiro da demo

**Arquivos:**
- Criar: `shared/dev/DevSeeder.java` (`@Profile("dev")`, `ApplicationRunner`)
- Criar: `src/main/resources/seed/` com imagem(ns) JPEG de exemplo para os documentos dos dados iniciais
- Modificar: `application-dev.yml` (senhas dos dados iniciais), `README.md` (contas da demo e roteiro da demo)
- Teste: `shared/dev/DevSeederIT.java`

**Interfaces:**
- Produz, de forma idempotente (não faz nada se o e-mail do administrador já existir):
  - `admin@bicoja.dev` (administrador); `contratante@bicoja.dev` (APPROVED, sem perfil); `profissional@bicoja.dev` (APPROVED, perfil: limpeza + jardinagem, raio de 10 km, segunda a sábado, Centro Norte de Cuiabá, Instagram vinculado); `pendente@bicoja.dev` (PENDING_REVIEW, com RG e selfie de exemplo; já usa o app); `suspenso@bicoja.dev` (suspensão automática por uma denúncia grave aberta).
  - Pedidos abertos do contratante em bairros reais de Cuiabá (por exemplo, Jardim das Américas, Boa Esperança, Coxipó), com títulos e valores realistas (por exemplo, "Faxina em casa de 3 quartos", R$ 180,00), um deles com uma candidatura e uma conversa.
  - Um pedido (limpeza) que começa 30 min depois da inicialização, com prazo 4 h depois, já HIRED com o profissional e um pagamento HELD, para que o registro de chegada possa ser mostrado na hora.
  - Swagger UI acessível em `/swagger-ui.html` sem login, com o botão "Authorize" para o JWT (`@SecurityScheme` bearer).

- [ ] **Passo 1: Escrever o teste que falha** `DevSeederIT` (`@ActiveProfiles("dev")`): depois da inicialização existem os 5 usuários com as situações acima, a suspensão e a denúncia existem, o pedido contratado existe com `startsAt` ≈ agora + 30 min, e rodar os dados iniciais duas vezes não cria duplicados.
- [ ] **Passo 2:** Rodar → FALHA.
- [ ] **Passo 3:** Implementar.
- [ ] **Passo 4:** Rodar a suíte inteira `mvn verify` → tudo PASSA.
- [ ] **Passo 5: Roteiro manual da demo** pelo Swagger: como profissional, mandar mensagem num pedido aberto (e ver o telefone ser bloqueado); como contratante, escolher o profissional e simular o Pix; como profissional, registrar a chegada no pedido dos dados iniciais e concluir; como contratante, confirmar; conferir que a carteira mostra 95% do valor; os dois se avaliam; como administrador, conferir `pendente@bicoja.dev`, decidir a denúncia de `suspenso@bicoja.dev` e ver o pedido como concluído e o pagamento liberado com a comissão. Relatar o que falhar.
- [ ] **Passo 6:** Commit `feat: dev seed data and API docs`.
