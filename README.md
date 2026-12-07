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
O portal segue o layout do [protótipo do MVP](https://claude.ai/artifact/Sct7jD912RFYDpeP6KSmm6) com o passarinho como logo (30/11/2026): base clara e neutra com a tangerina `#FF6A2B` só de acento (botão principal, aba ativa, ícones, bico do passarinho), tinta `#1D1B2E`, azul `#2F6BFF` de acento, bicos como tickets com picote, Archivo nos títulos e Inter no texto, tema claro e escuro. Tokens em `portal/src/estilos.css`.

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

Para não virar spam, o aviso de bico novo tem freio (pagamentos e cancelamentos avisam sempre):

- no máximo um por prestador a cada `BIKINHO_PUSH_INTERVALO` (padrão 15 min); o que surgir no meio chega depois num
  resumo ("3 bicos novos perto de você"), só com os bicos que ainda estiverem abertos;
- horário de silêncio em que nada de bico novo chega (padrão `BIKINHO_PUSH_SILENCIO_PADRAO=22-7`, no fuso
  `BIKINHO_FUSO`); o prestador muda ou desliga no Perfil do app, onde também pode parar de receber bicos novos.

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

## Pagamentos (Mercado Pago)

`BIKINHO_PAGAMENTO_PROVEDOR=fake` (padrão) aprova na hora sem dinheiro. Com `mercadopago`:

- **O prestador conecta a conta dele** (OAuth) no Perfil, no app ou no portal. Sem isso não aceita bicos (`recebimento_pendente`).
- **O contratante paga por Pix** com QR Code/copia-e-cola na tela, válido por 30 min. O pagamento é criado com o token do
  prestador e a comissão do Bikinho vai em `application_fee` (split): **o dinheiro cai na conta do prestador quando o Pix é pago**.
- O webhook (`/api/v1/webhooks/pagamentos/mercadopago`) tem a assinatura `x-signature` conferida; o status vem sempre de uma
  consulta ao MP. Pix pago depois de vencer, ou para um bico que já foi cancelado, é estornado sozinho.
- Os tokens do prestador ficam cifrados no banco (AES-GCM, chave `BIKINHO_CRIPTO_CHAVE`) e são renovados antes de vencer.

Em aberto: **não há retenção até a confirmação** no split padrão (estamos consultando o Mercado Pago). A tarifa do MP sai da
parte do prestador, e o estorno depende de haver saldo na conta dele.

Para testar no sandbox:

1. Em [Mercado Pago Developers](https://www.mercadopago.com.br/developers/panel/app), crie uma aplicação do tipo marketplace e
   pegue as credenciais **de teste**. Crie usuários de teste (um vendedor para o prestador, um comprador para o contratante).
2. Exponha a API com HTTPS público (ex.: `cloudflared tunnel --url http://localhost:8081`) e cadastre na aplicação:
   - URL de redirecionamento: `https://SEU-TUNEL/api/v1/pagamentos/conexao/retorno`
   - Webhook (evento "Pagamentos"): `https://SEU-TUNEL/api/v1/webhooks/pagamentos/mercadopago`, e copie a assinatura secreta.
3. Num `infra/.env` (fora do Git), defina e suba de novo a API:

```bash
BIKINHO_PAGAMENTO_PROVEDOR=mercadopago
BIKINHO_MP_CLIENT_ID=...            # client id da aplicação
BIKINHO_MP_CLIENT_SECRET=...        # client secret de teste
BIKINHO_MP_WEBHOOK_SECRET=...       # assinatura secreta do webhook
BIKINHO_MP_REDIRECT_URI=https://SEU-TUNEL/api/v1/pagamentos/conexao/retorno
BIKINHO_MP_NOTIFICATION_URL=https://SEU-TUNEL/api/v1/webhooks/pagamentos/mercadopago
BIKINHO_MP_TOKEN_TESTE=true          # só no sandbox: prestador conecta um usuário de teste (token em modo teste)
BIKINHO_MP_SEM_COMISSAO=false        # só em teste com a própria conta da aplicação como prestador; nunca em produção
BIKINHO_CRIPTO_CHAVE=...            # texto aleatório longo; não mude depois de conectar contas
```

O contratante precisa de e-mail cadastrado (em Conta) para gerar o Pix.

## Login por SMS (Twilio)

Em produção o código de login vai por SMS pela Twilio. No `infra/.env` (ou no ambiente do servidor):

```bash
BIKINHO_OTP_SENDER=twilio
BIKINHO_TWILIO_ACCOUNT_SID=AC...     # Console da Twilio → Account Info
BIKINHO_TWILIO_AUTH_TOKEN=...
BIKINHO_TWILIO_REMETENTE=VA...       # Verify Service (recomendado), Messaging Service MG... ou número +...
```

O remetente decide o modo:

- **`VA...` — Twilio Verify (recomendado no Brasil).** A Twilio escolhe o remetente que entrega no Brasil, gera, envia
  e confere o código (texto em português, com aviso de "não compartilhe"). A API continua aplicando os limites abaixo
  antes de pedir o envio. Crie em Console → Identity → Verify → Services, só com o canal SMS.
- **`MG...` ou `+...`** — a API gera o código e envia o texto de `BIKINHO_OTP_MENSAGEM`. O número precisa ter SMS
  habilitado (números brasileiros da Twilio geralmente são só voz).

Limites de envio, contados no banco (valem entre reinícios e com várias instâncias):

| Limite | Padrão | Variável |
|---|---|---|
| Intervalo entre pedidos do mesmo número | 60 s | `bikinho.otp.intervalo-reenvio` |
| Por número, por hora / por dia | 5 / 10 | `BIKINHO_OTP_POR_TELEFONE_HORA` / `_DIA` |
| Por IP, por hora | 20 | `BIKINHO_OTP_POR_IP_HORA` |
| Total da plataforma em 24 h (trava de custo) | 2000 | `BIKINHO_OTP_GLOBAL_DIA` |

Só celular brasileiro (55 + DDD + 9 + 8 dígitos) recebe código: fixo e número estrangeiro são recusados antes de gastar SMS.
O limite por IP depende do IP real do cliente: em produção a API fica atrás de um proxy (Caddy/nginx) que **sobrescreve**
`X-Forwarded-For`, e a porta da API não fica exposta na internet. Códigos com mais de 2 dias são apagados de hora em hora.

## Privacidade (LGPD) e segurança

- **Termos e privacidade:** páginas públicas do portal em `/termos` e `/privacidade` (`portal/src/paginas/Legal.tsx`).
  São um **rascunho**: revisar com advogado e preencher razão social, CNPJ, e-mail do encarregado e foro. Ao mudar o
  texto, suba `BIKINHO_TERMOS_VERSAO`; a versão aceita fica gravada em cada conta. O app abre essas páginas no
  navegador a partir de `EXPO_PUBLIC_PORTAL_URL` (é também a URL de privacidade pedida pela App Store e pela Play Store).
- **Baixar meus dados:** `GET /me/dados` (portal: Conta/Perfil; app: Perfil).
- **Excluir conta:** `DELETE /me`. Recusa com bico em andamento; cancela os abertos; apaga sessões, aparelhos, área,
  habilidades, preferências, conta de recebimento e códigos de SMS; anonimiza nome, telefone, e-mail e endereços.
  Bicos e pagamentos ficam (sem dados pessoais) por obrigação legal. O mesmo número pode criar uma conta nova.
- **Limite de requisições por IP e por minuto**, antes da autenticação: login `BIKINHO_LIMITE_AUTH` (30), rotas
  públicas `BIKINHO_LIMITE_PUBLICAS` (60), resto `BIKINHO_LIMITE_GERAL` (300). Contagem em memória, por instância.
- **Swagger/openapi.json desligados por padrão** (`BIKINHO_API_DOCS=false`); o docker-compose de dev liga.
- **Testes de acesso indevido (IDOR):** `FluxoBicoTests.ninguemVeNemMexeEmBicoOuPagamentoDosOutros`.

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
| Envio do código de login | `log` em dev (com `BIKINHO_OTP_MOSTRAR_CODIGO=true` o código aparece na tela); `twilio` envia SMS (ver "Login por SMS") | WhatsApp como alternativa mais barata |
| Gateway de pagamento | `fake` aprova na hora; `mercadopago` pronto para o sandbox (ver "Pagamentos") | retenção até a confirmação (consultar o Mercado Pago) |
| Geocodificação | portal usa o centro de 18 bairros de SP ou o GPS do navegador | ViaCEP + geocoder no cadastro |
| Notificações | log após commit | push, WhatsApp, e-mail |
| Cancelamento após pagamento | bloqueado (409) | regras de contestação |
