# Bikinho

Marketplace de bicos de bairro: o fornecedor publica, o prestador do raio aceita, a plataforma retém o pagamento e libera depois da confirmação.

- Arquitetura: [Bikinho — Arquitetura do Portal, App e API](https://claude.ai/artifact/KJJDRkJmtfMvnCUctijizH)
- Protótipo validado: [Bikinho MVP](https://claude.ai/artifact/Sct7jD912RFYDpeP6KSmm6)

## Estrutura

| Pasta | O que é | Estado |
|---|---|---|
| `api/` | Java 21 + Spring Boot 4, PostgreSQL + PostGIS, Flyway | Fase 1 pronta |
| `packages/api-client/` | `openapi.json` + cliente tipado (openapi-fetch) usado pelo portal e pelo app | Contrato v1 |
| `portal/` | React + TypeScript (Vite), visual sóbrio com o passarinho | Fornecedor, prestador e admin prontos |
| `app/` | React Native + Expo (SDK 58, expo-router) | App do prestador: bicos perto, trabalhos, perfil |
| `infra/` | Docker Compose local | Pronto |

## Rodar localmente

```bash
cd infra && docker compose up -d --build     # PostGIS em :5433, API em :8081
docker compose logs -f api                   # código de login: aparece também na própria tela de login (só dev)
```

- Swagger: http://localhost:8081/api/v1/docs
- Contrato: http://localhost:8081/api/v1/openapi.json (`pnpm api:contrato` atualiza `packages/api-client/openapi.json`)
- O telefone `11900000000` entra como admin (`BIKINHO_ADMIN_TELEFONES`).

Portal (com a API rodando):

```bash
corepack enable && pnpm install
pnpm portal            # http://localhost:5173 — /api vai para a API pelo proxy do Vite
pnpm api:contrato      # depois de mudar a API: atualiza openapi.json e os tipos do cliente
```

Identidade visual: [Bikinho — Logo e identidade, direção Passarinho](https://claude.ai/artifact/M4LQCzZikgvqkaEP1vfyw3#page-passarinho).
O portal mantém o passarinho e o lema, mas com paleta mais contida (29/11/2026): papel `#F6F4EF`, tinta `#1D1C1A`, laranja queimado `#C4470F` como única cor de ação; verde, âmbar e azul só nos status. Títulos em Bricolage Grotesque, texto em Hanken Grotesk. Tokens em `portal/src/estilos.css`.

### App do prestador

```bash
pnpm app               # Metro na porta 8082 (a 8081 é da API); "w" abre no navegador, QR code abre no Expo Go
```

- O app fala direto com a API. No celular físico, aponte para o IP da sua máquina:
  `EXPO_PUBLIC_API_URL=http://192.168.x.x:8081 pnpm app`. O emulador Android usa `10.0.2.2` sozinho.
- A sessão usa o refresh token rotativo guardado no SecureStore (na web de desenvolvimento, no localStorage).
- Só o prestador usa o app; contratante e admin veem um aviso para usar o portal.
- Mesmos tokens visuais do portal, em `app/src/tema.ts`.

#### Notificações push

O prestador recebe aviso de bico novo no raio (quem tem a habilidade, ou quem não marcou nenhuma), pagamento
garantido, dinheiro liberado, cancelamento e recusa. A API envia pelo serviço de push do Expo
(`BIKINHO_PUSH_SENDER=expo`, padrão no docker-compose; `log` só registra). Tokens que o Expo diz não existirem mais
são apagados sozinhos.

Para receber no celular:

1. `cd app && npx eas init`: liga o app a um projeto EAS e grava o `projectId` no `app.json`. Sem ele o app não pede token.
2. Gere um build de desenvolvimento (`npx eas build --profile development` ou `npx expo run:android`). O Expo Go no
   Android não recebe push. No Android é preciso configurar as credenciais do FCM no EAS; no iOS, conta Apple paga.
3. No app, toque em "Ativar avisos" (aparece em Bicos perto e no Perfil).

Testes (precisam de Docker para o Testcontainers):

```bash
cd api && ./mvnw test
```

Sem JDK local (só JRE), rode pelo container:

```bash
docker run --rm -v "$PWD/api":/w -v bikinho-m2:/root/.m2 -v /var/run/docker.sock:/var/run/docker.sock \
  --add-host=host.docker.internal:host-gateway -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal \
  -w /w maven:3.9-eclipse-temurin-21 ./mvnw test
```

## Ciclo do bico

```
ABERTO ──aceitar (prestador no raio)──▶ AGUARDANDO_PAGAMENTO ──pagamento retido──▶ ACEITO
  ▲  │                                      │  desistir / recusar_prestador ──▶ ABERTO
  │  └──cancelar──▶ CANCELADO ◀──cancelar───┘
ACEITO ──concluir (prestador)──▶ CONCLUIDO ──confirmar + nota (fornecedor) ou 48 h──▶ PAGO (split liberado)
```

- Cada resposta de bico traz `acoes`: o front só mostra os botões, a regra fica na API.
- Taxas (12 % prestador + 5 % contratante) são **gravadas no bico** na criação; mudar a taxa no admin só vale para bicos novos.
- Endereço completo e telefones só aparecem para as partes depois que o pagamento é retido.
- Valores em centavos; erros em Problem Details (RFC 9457) com campo `codigo`.

## Provisório no MVP

| Item | Hoje | Depois |
|---|---|---|
| Envio do código de login | `log` (só dev; com `BIKINHO_OTP_MOSTRAR_CODIGO=true` o código volta na resposta e aparece na tela) | WhatsApp/SMS: nova implementação de `OtpSender` |
| Gateway de pagamento | `fake` aprova na hora | Mercado Pago, Pagar.me, Asaas ou Iugu: nova implementação de `PagamentoGateway` |
| Geocodificação | portal usa o centro de 18 bairros de SP ou o GPS do navegador | ViaCEP + geocoder no cadastro |
| Notificações | log após commit | push, WhatsApp, e-mail |
| Cancelamento após pagamento | bloqueado (409) | regras de contestação |
