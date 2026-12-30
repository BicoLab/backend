# Bico Já: contrato da API

Este arquivo é o **contrato** entre o backend, o backoffice e o app mobile. O backend responde exatamente com estes nomes e formatos; o backoffice e o app usam uma API simulada que segue este arquivo até o endpoint real ficar pronto.

- Fonte: `docs/DESIGN.md` (seção 5.7) e `docs/PLAN.md` (Interfaces de cada tarefa). Se este arquivo e o `PLAN.md` divergirem, **vale este arquivo**, e quem mudar um dos dois atualiza o outro no mesmo commit.
- Qualquer mudança aqui avisa os três repositórios: o commit diz `api:` no início da mensagem (por exemplo, `api: add unread count to conversations`).
- A coluna **Tarefa** diz em que tarefa do `PLAN.md` do backend o endpoint fica pronto de verdade.

## Convenções

- Base: `/api`. JSON em UTF-8. Nomes dos campos em inglês, `camelCase`; valores de enum em `UPPER_SNAKE_CASE`.
- Autenticação: `Authorization: Bearer <token>`, com o token de `POST /api/auth/login`. Sem token ou token inválido → `401`.
- Datas e horas: ISO-8601 com fuso, por exemplo `"2026-12-13T07:00:00-04:00"`. Datas sem hora: `"1991-03-14"`.
- Dinheiro: número JSON com duas casas, em reais, por exemplo `220.00`. O front formata como `R$ 220,00`.
- Distâncias: `distanceKm` com uma casa (`2.7`); `distanceMeters` inteiro.
- Erros: sempre `{ "message": "texto em pt-BR para mostrar à pessoa", "fields": { "campo": "mensagem" } }`, com `fields` vazio quando o erro não é de um campo. Status usados: `400` dados inválidos, `401` não autenticado, `403` sem permissão ou conta sem acesso, `404` não encontrado, `409` situação não permite, `422` regra de negócio recusou.
- Paginação: `?page=0&size=20`; resposta `{ "content": [...], "page": { "number": 0, "size": 20, "totalElements": 57, "totalPages": 3 } }`.
- Arquivos: `GET /api/files/{key}` exige o token, então o front baixa a imagem com `fetch` e mostra por um `blob:`/base64; não dá para usar a URL direto numa `<img>`.

## Enums

| Enum | Valores |
| --- | --- |
| `UserStatus` | `PENDING_DOCUMENTS`, `PENDING_REVIEW`, `APPROVED`, `REJECTED`, `CLOSED` |
| `DocumentType` | `RG`, `CNH`, `SELFIE` |
| `JobStatus` | `OPEN`, `HIRED`, `IN_PROGRESS`, `AWAITING_CONFIRMATION`, `DISPUTED`, `COMPLETED`, `CANCELED` |
| `ApplicationStatus` | `APPLIED`, `ACCEPTED`, `REJECTED` |
| `PaymentStatus` | `AWAITING_PAYMENT`, `HELD`, `RELEASED`, `REFUNDED`, `PARTIALLY_REFUNDED`, `EXPIRED` |
| `CheckinMethod` / `PhotoStatus` | `GPS`, `PHOTO` / `PENDING`, `ACCEPTED`, `REJECTED` |
| `DisputeReason` | `INCOMPLETE` "Serviço incompleto", `POORLY_DONE` "Ficou malfeito", `DAMAGE` "Houve algum dano" |
| `DisputeStatus` / `DisputeDecision` | `OPEN`, `RESOLVED` / `RELEASE`, `REFUND` |
| `ReportReason` (gravidade) | `THREAT` "Ameaça ou agressão", `HARASSMENT` "Assédio", `THEFT_OR_DAMAGE` "Furto ou dano de propósito" (`SEVERE`); `OFF_LISTING_WORK` "Pediu serviço fora do anúncio", `OFF_APP_PAYMENT` "Pediu pagamento por fora do app", `NO_SHOW` "Faltou sem avisar" (`MODERATE`); `LATE` "Atraso", `LAST_MINUTE_CHANGE` "Mudou o horário em cima da hora", `OTHER` "Outro" (`MINOR`) |
| `ReportStatus` / `ReportDecision` | `OPEN`, `CLOSED` / `WARN`, `SUSPEND_7_DAYS`, `SUSPEND_30_DAYS`, `CLOSE_ACCOUNT`, `REVOKE`, `ARCHIVE` |
| `SuspensionOrigin` | `AUTOMATIC`, `ADMIN` |
| `WalletEntryType` | `JOB_PAYMENT`, `CANCELLATION_RETAINED`, `PIX_WITHDRAWAL` |
| `WithdrawalStatus` | `PROCESSING` "Em processamento", `PAID` "Pago" (o saque simulado já nasce `PAID`) |
| `AdminPaymentType` | `HELD` "Pagamento guardado", `RELEASED` "Liberado ao profissional", `REFUND` "Reembolso por Pix", `WITHDRAWAL` "Saque por Pix" |
| `DayOfWeek` | `MONDAY` … `SUNDAY` |

Códigos curtos para a equipe: pedidos, denúncias e contestações têm, além do `id`, um `code` legível que o painel mostra e a equipe usa para conversar: pedido `S-20481`, denúncia `D-118`, contestação `C-031`. O número vem de uma sequência do banco por tipo (pedidos começam em 20001, denúncias em 101, contestações em 1, com pelo menos três dígitos: `C-001`), nunca se repete e não muda.

Etiquetas de situação do pedido na interface: `OPEN` → "Aberto", `HIRED` → "Contratado", `IN_PROGRESS`, `AWAITING_CONFIRMATION` e `DISPUTED` → "Em andamento", `COMPLETED` → "Concluído", `CANCELED` → "Cancelado".

## Tipos

```jsonc
// Me
{ "id": "uuid", "name": "Joana da Silva", "email": "joana@exemplo.com", "phone": "65991181188",
  "status": "PENDING_REVIEW", "rejectionReason": null, "canUseApp": true, "canWork": true, "admin": false,
  "cpfMasked": "***.982.247-**" /* o CPF completo nunca sai em /me */, "birthDate": "1991-03-14", "address": Address,
  "suspension": null /* ou { "reason": "texto", "endsAt": "data-hora ou null (sem prazo)" } */ }

// Address (cadastro e endereço da pessoa)
{ "cep": "78040-000", "street": "Rua Rui Barbosa", "number": "210", "complement": null,
  "neighborhood": "Popular", "city": "Cuiabá", "state": "MT" }

// RatingSummary
{ "average": 4.9, "count": 23, "completedJobs": 23 }

// JobSummary
{ "id": "uuid", "code": "S-20512", "title": "Pintura do muro da frente", "category": { "slug": "pintura", "name": "Pintura" },
  "neighborhood": "Popular", "startsAt": "…", "deadlineAt": "…", "price": 220.00, "status": "OPEN" }

// JobDetail = JobSummary +
{ "description": "…", "tasks": ["Lixar", "Pintar duas demãos"], "lat": -15.6, "lng": -56.1,
  "locationApproximate": false /* true para quem não é o contratante nem o profissional contratado: lat e lng vêm arredondados a 2 casas (cerca de 1 km) */,
  "addressText": "Rua Rui Barbosa, 210" /* null para o profissional antes do pagamento */,
  "client": { "id": "uuid", "name": "Cláudia M." },
  "hiredProfessional": null /* ou { "id", "name" } */,
  "counterpartPhone": null /* telefone da outra parte, só depois do pagamento */,
  "myRole": "CLIENT" /* CLIENT, PROFESSIONAL ou VIEWER */,
  "myApplication": null /* ou { "id", "status", "conversationId" } para o profissional */,
  "payment": null /* só para o contratante: { "id", "status", "amount", "commission", "net", "pixCode", "expiresAt" } */,
  "checkin": null /* { "method", "distanceMeters", "photoKey", "photoStatus", "at" } */,
  "dispute": null /* { "id", "reason", "description", "professionalResponse", "status", "decision" } */,
  "reviewedByMe": false /* true depois que EU avaliei a outra parte neste pedido */,
  "applicantsCount": 3 }

// ConversationView
{ "id": "uuid", "role": "CLIENT" /* o que EU sou neste pedido */,
  "job": { "id", "title", "price", "startsAt", "status" }, "other": { "id", "name" },
  "lastMessage": { "text": "Cheguei.", "sentAt": "…", "mine": false }, "unread": 1,
  "contactUnlocked": true, "otherPhone": "65992143080" /* null antes do pagamento */ }

// Message
{ "id": "uuid", "mine": true, "text": "Estou a caminho", "sentAt": "…" }
```

## Endpoints

### Conta e cadastro

| Método e caminho | Corpo | Resposta | Tarefa |
| --- | --- | --- | --- |
| `POST /auth/register` | `{ name, cpf, birthDate, phone, email, password, address: Address }` | `201` `Me` | 2 |
| `POST /auth/login` | `{ email, password }` | `{ token }`; `401` "E-mail ou senha incorretos" | 2 |
| `GET /me` | | `Me` | 2 (`canUseApp` na 3, `canWork` na 5, `cpfMasked`, `birthDate` e `address` na 10, `suspension` na 14) |
| `POST /me/documents/{type}` | multipart `file` (JPEG/PNG, até 5 MB) | `204`; `400` "Envie uma foto em JPEG ou PNG" / "Arquivo maior que 5 MB" | 3 |
| `GET /me/status` | | `{ status, rejectionReason, canUseApp, documents: [DocumentType] }` | 3 |
| `GET /files/{key}` | | bytes da imagem; `403` | 3 |

### Perfil

| Método e caminho | Corpo | Resposta | Tarefa |
| --- | --- | --- | --- |
| `GET /categories` | | `[{ slug, name }]` | 5 |
| `GET /me/professional-profile` | | `{ skills: [slug], radiusKm, lat, lng, availableDays: [DayOfWeek], bio }`; `404` sem perfil | 5 |
| `PUT /me/professional-profile` | o mesmo formato | o perfil | 5 |
| `PUT /me/social` | `{ linkedin, instagram }` (link ou nome; vazio remove) | `204` | 5 |
| `GET /users/{id}/profile` | | `{ id, name, neighborhood, memberSince: "2026-10", skills: [name], linkedinUser, instagramUser, asProfessional: RatingSummary, asClient: RatingSummary }` | 5 (notas na 13) |
| `GET /users/{id}/reviews` | | `{ asClient: RatingSummary, asProfessional: RatingSummary, reviews: [{ stars, comment, authorName, jobTitle, side, at }] }` | 13 |

### Pedidos

| Método e caminho | Corpo | Resposta | Tarefa |
| --- | --- | --- | --- |
| `POST /jobs` | `{ categorySlug, title, description, tasks: [string], startsAt, deadlineAt, addressText, neighborhood, lat, lng, price }` | `201` `JobDetail` | 6 |
| `GET /jobs/mine` | | `[JobSummary]` (como contratante) | 6 |
| `GET /jobs/nearby` | | `[{ job: JobSummary, distanceKm }]`, só pedidos `OPEN` com `startsAt` no futuro | 6 (`startsAt` no futuro na 10) |
| `GET /jobs/{id}` | | `JobDetail` | 6 (`locationApproximate` na 10, `reviewedByMe` na 13) |
| `GET /jobs/{id}/cancel-preview` | | `{ refundPercent, refunded, retained }` | 11 |
| `POST /jobs/{id}/cancel` | | `{ refundPercent, refunded, retained }` | 6 (só `OPEN`), 11 |
| `POST /jobs/{id}/apply` | `{ message }` (opcional) | `201` `{ id, status, conversationId }` | 7 |
| `GET /jobs/{id}/applications` | | `[{ id, status, professional: { id, name, neighborhood }, asProfessional: RatingSummary, distanceKm, skills: [name], firstMessage, conversationId }]` | 7 |
| `GET /applications/mine` | | `[{ id, status, job: JobSummary, conversationId }]` | 7 |
| `POST /jobs/{id}/hire/{applicationId}` | | `{ paymentId, pixCode, expiresAt, amount }` | 8 |
| `POST /jobs/{id}/checkin` | multipart `lat`, `lng`, `accuracy`, `photo` (opcional) | `{ method, distanceMeters, photoStatus, at }` | 9 |
| `POST /jobs/{id}/checkin-photo/accept` e `/reject` | | `204` | 9 |
| `POST /jobs/{id}/finish` | | `204` | 10 |
| `POST /jobs/{id}/confirm` | | `204` | 10 |
| `POST /jobs/{id}/dispute` | `{ reason: DisputeReason, description }` | `201` | 12 |
| `POST /jobs/{id}/dispute/response` | `{ text }` | `204` | 12 |
| `POST /jobs/{id}/review` | `{ stars, jobMatchedDescription, comment }` | `201` | 13 |
| `POST /jobs/{id}/report` | `{ reason: ReportReason, description }` | `201` | 14 |

### Mensagens

| Método e caminho | Corpo | Resposta | Tarefa |
| --- | --- | --- | --- |
| `GET /conversations?role=CLIENT\|PROFESSIONAL` | | `[ConversationView]`, mais recente primeiro | 7 |
| `GET /conversations/{id}/messages?after=` | | `[Message]` em ordem de envio; marca como lidas | 7 |
| `POST /conversations/{id}/messages` | `{ text }` | `201` `Message`; `422` "Telefone e redes sociais só aparecem depois do pagamento" | 7 |

O app consulta `messages?after=<sentAt da última>` a cada **5 segundos** com a conversa aberta, e `conversations` a cada **30 segundos** na lista.

### Carteira

| Método e caminho | Corpo | Resposta | Tarefa |
| --- | --- | --- | --- |
| `GET /wallet` | | `{ balance, entries: [{ id, type: WalletEntryType, amount, jobId, status, at }] }`; `status` é `WithdrawalStatus` nos saques e `null` nos outros lançamentos | 10 |
| `POST /wallet/withdraw` | `{ amount }` | `204`; `422` "Saldo insuficiente" / "Informe um valor maior que zero" | 10 |

### Demo (só no perfil `dev`)

| Método e caminho | Resposta | Tarefa |
| --- | --- | --- |
| `POST /dev/payments/{paymentId}/paid` | `204`; `409` "Este Pix expirou. Escolha o profissional de novo para gerar outro." | 8 |

### Administração (exige `admin: true`)

| Método e caminho | Corpo | Resposta | Tarefa |
| --- | --- | --- | --- |
| `GET /admin/pending` | | `{ signUpsToReview, openSevereReports, openReports, openDisputes, automaticSuspensionsAwaitingDecision: [{ reportId, reportCode, user: { id, name }, reason, since }] }`. Os "casos objetivos" do protótipo (por exemplo, falta do profissional com reembolso automático) ainda não são regra decidida (DESIGN.md, seção 10); até lá, o painel mostra as contestações abertas nesse bloco | 15 |
| `GET /admin/users?status=&works=&page=` | | página de `{ id, name, cpf, status, age, canWork, neighborhood, createdAt, documentsSentAt, documentType: "RG" \| "CNH" \| null, skills: [name], asProfessional: RatingSummary, asClient: RatingSummary, completedJobs, suspended, suspension }` — `completedJobs` soma os serviços concluídos como contratante e como profissional; `suspended` é `true` com suspensão vigente, e `suspension` traz `{ reason, endsAt }` ou `null` | 4 (`skills` e `works` na 5, notas e `completedJobs` na 13, `suspended`/`suspension` na 14) |
| `GET /admin/users/{id}` | | `{ id, name, cpf, birthDate, age, phone, email, address: Address, status, rejectionReason, canWork, skills: [name], createdAt, documents: [{ type, fileKey, uploadedAt }], asProfessional: RatingSummary, asClient: RatingSummary, suspension }` | 4 (notas na 13) |
| `POST /admin/users/{id}/approve` | | `204`; `409` "Este cadastro não está aguardando conferência" | 4 |
| `POST /admin/users/{id}/reject` | `{ reason }` | `204`; `400` sem motivo | 4 |
| `POST /admin/users/{id}/suspend` | `{ days: 7 \| 30 \| 0, reason }` (0 = sem prazo) | `201`; `400` "Escreva o motivo. A pessoa recebe esse texto." | 14 |
| `GET /admin/suspensions` | | `[{ id, user: { id, name }, reason, startsAt, endsAt, origin: SuspensionOrigin, createdBy: { name } \| null }]` | 14 |
| `POST /admin/suspensions/{id}/revoke` | | `204` | 14 |
| `GET /admin/reports?status=&page=` | | página de `{ id, code, reported: { id, name, role }, reporter: { id, name }, reason, severity, jobId, jobCode, jobTitle, createdAt, status, automaticSuspension: boolean }` | 14 |
| `GET /admin/reports/{id}` | | o resumo + `{ description, reportedHistory: { previousReports, completedJobs, rating }, decision, decidedBy }` | 14 |
| `POST /admin/reports/{id}/decide` | `{ decision: ReportDecision }` | `204`; `400` decisão incompatível com a gravidade | 14 |
| `GET /admin/disputes?status=&page=` | | página de `{ id, code, jobId, jobCode, jobTitle, reason, description, professionalResponse, status, decision, createdAt }` | 12 |
| `POST /admin/disputes/{id}/decide` | `{ decision: DisputeDecision, note }` | `204` | 12 |
| `GET /admin/jobs?status=&page=` | `status` aceita `IN_PROGRESS_ANY` | página de `{ id, code, title, category, neighborhood, status, clientName, professionalName, applicantsCount, price, startsAt }` | 15 |
| `GET /admin/jobs/{id}` | | `JobDetail` completo (com `payment`, `checkin`, `dispute`) + `{ reviews: [...] }` | 15 |
| `GET /admin/payments?type=held\|released\|refund\|withdrawal&page=` | | página de `{ at, type: AdminPaymentType, jobId, jobCode, user: { id, name }, amount, commission, status }` — `jobId`/`jobCode` são `null` nos saques; `commission` só aparece em `RELEASED`; `status` é `PaymentStatus` (`HELD`, `RELEASED`, `REFUNDED` ou `PARTIALLY_REFUNDED`) nos pagamentos e `WithdrawalStatus` nos saques + `totals: { held, released, refunded, withdrawn, commission }` do mês | 15 |
