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
| `app/` | React Native + Expo (SDK 58, expo-router), mesmo visual do portal (tema claro) | Prestador (bicos perto, trabalhos, perfil) e contratante (meus bicos, publicar, conta) |
| `infra/` | Docker Compose local; `infra/prod/` para o servidor (Caddy + HTTPS) | Pronto |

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

### App (prestador e contratante)

```bash
pnpm app               # Metro na porta 8082 (a 8081 é da API); "w" abre no navegador, QR code abre no Expo Go
```

- O app fala direto com a API. No celular físico, aponte para o IP da sua máquina:
  `EXPO_PUBLIC_API_URL=http://192.168.x.x:8081 pnpm app`. O emulador Android usa `10.0.2.2` sozinho.
- A sessão usa o refresh token rotativo guardado no SecureStore (na web de desenvolvimento, no localStorage).
- O cadastro pergunta o papel: "Quero fazer bicos" (prestador, abas em `src/app/(abas)`) ou "Quero contratar"
  (contratante, abas em `src/app/(contratante)`: publicar com CEP, pagar com Pix copia e cola, confirmar com nota,
  contestar, cancelar). Cada conta tem um papel só. Admin vê um aviso para usar o portal.
- Push do contratante: alguém aceitou (pague o Pix), serviço concluído (confirme ou conteste), desistência do prestador
  e contestação decidida. O que a própria pessoa faz não vira aviso.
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

## Produção (infra/prod)

Um domínio só: o Caddy serve o portal e encaminha `/api` e `/actuator/health` para a API, com HTTPS automático
(Let's Encrypt) e `www.` redirecionando para o domínio. Banco e API não publicam portas.

1. DNS: registros A de `BIKINHO_DOMINIO` e de `www.` apontando para o servidor. Firewall: 80 e 443 abertas, 22 só
   para quem administra.
2. No servidor, em `infra/prod`: `cp .env.example .env`, preencha (o compose recusa subir sem os segredos) e
   `docker compose up -d --build`.
3. No Mercado Pago, cadastre exatamente `https://DOMINIO/api/v1/pagamentos/conexao/retorno` (OAuth) e
   `https://DOMINIO/api/v1/webhooks/pagamentos/mercadopago` (webhook, evento Pagamentos).

- O Caddy reescreve o `X-Forwarded-For` com o IP de quem conectou; o limite por IP da API depende disso.
- O compose fixa `BIKINHO_COOKIE_SECURE=true`, a documentação da API desligada e o código de login fora da tela;
  provedores de produção por padrão (Twilio, Expo, Mercado Pago em `retencao`).
- O build do portal usa a raiz do repositório como contexto, filtrada por `portal.Dockerfile.dockerignore` (lista do
  que entra).
- Para testar na própria máquina: `BIKINHO_DOMINIO=localhost` no `.env` (certificado local do Caddy) e
  `docker compose -p bikinho-prod-teste up -d --build`; o nome do projeto separa os volumes dos de dev.

## Pagamentos (Mercado Pago)

`BIKINHO_PAGAMENTO_PROVEDOR=fake` (padrão) aprova na hora sem dinheiro. Com `mercadopago`:

- **O prestador conecta a conta dele** (OAuth) no Perfil, no app ou no portal. Sem isso não aceita bicos (`recebimento_pendente`).
- **O contratante paga por Pix** com QR Code/copia-e-cola na tela, válido por 30 min. O pagamento é criado com o token do
  prestador e a comissão do Bikinho vai em `application_fee` (split): **o dinheiro cai na conta do prestador quando o Pix é pago**.
- O webhook (`/api/v1/webhooks/pagamentos/mercadopago`) tem a assinatura `x-signature` conferida; o status vem sempre de uma
  consulta ao MP. Pix pago depois de vencer, ou para um bico que já foi cancelado, é estornado sozinho.
- Os tokens do prestador ficam cifrados no banco (AES-GCM, chave `BIKINHO_CRIPTO_CHAVE`) e são renovados antes de vencer.

No modo `split` (padrão) **não há retenção até a confirmação**: a tarifa do MP sai da parte do prestador, e o estorno depende
de haver saldo na conta dele.

### Modo retenção (Advanced Payments)

Com `BIKINHO_MP_MODO=retencao` o dinheiro fica retido no Mercado Pago até o contratante confirmar:

- O Pix é criado com o token **do Bikinho** (`BIKINHO_MP_ACCESS_TOKEN`) em `/v1/advanced_payments`, com um repasse
  (`disbursement`) para a conta conectada do prestador, a comissão em `application_fee` e liberação programada para
  `BIKINHO_MP_DIAS_RETENCAO` dias (padrão 60).
- Confirmar (ou a confirmação automática, ou o suporte decidir "liberar") chama `/disburses` e libera na hora.
  Cancelar, desistir depois de pago ou estornar uma contestação chama `/refunds`, sem depender do saldo do prestador.
- Se o Bikinho não liberar, o MP libera sozinho no fim do prazo; por isso bicos com data além de `dias - 4` não podem
  ser pagos ainda (`data_alem_da_retencao`).
- Cada pagamento guarda a modalidade (`pagamento.modalidade`): trocar de modo não afeta liberar/estornar os antigos.
- **Precisa ser habilitado pelo Mercado Pago na conta do Bikinho** (marketplace com Advanced Payments). O formato das
  chamadas segue a documentação e está coberto por testes contra um MP de mentira (`MercadoPagoGatewayTest`), mas
  **ainda não foi exercitado contra o MP de verdade**: teste no sandbox antes de ligar em produção, inclusive se o Pix é
  aceito em pagamentos avançados e qual tópico de webhook chega (a API entende o aviso do Pix interno e o do pagamento avançado).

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

## Fotos e certificados (Cloudflare R2)

O prestador monta a vitrine: foto de perfil, apresentação, fotos de trabalhos (até 12) e certificados (até 10, PDF ou
foto). Toda imagem é regravada pela API em JPEG, o que tira o EXIF (localização do GPS, modelo do celular). O banco
guarda só a chave; os bytes ficam no armazenamento:

- **Local:** `BIKINHO_ARMAZENAMENTO=disco` (padrão), pasta `/dados/arquivos` no volume `arquivos` do compose.
- **Produção (hoje):** também no disco, no volume `arquivos` do `infra/prod`. Entra no backup:
  `docker run --rm -v bikinho-prod_arquivos:/d -v ~/backups:/b alpine tar czf /b/arquivos-$(date +%Y%m%d).tgz -C /d .`
- **Quando crescer:** Cloudflare R2, bucket **privado**.

Em qualquer caso nada sai direto do armazenamento: tudo passa por `GET /api/v1/arquivos/{id}`. Foto e portfólio saem
para quem tem o id; certificado só para o dono e o admin.

Para passar ao R2 (`BIKINHO_ARMAZENAMENTO=r2` no `.env`, e copiar os arquivos do volume para o bucket):
1. No painel da Cloudflare, **R2 > Create bucket**: nome `bikinho-arquivos`, sem acesso público.
2. **R2 > Manage API tokens > Create API token**: permissão *Object Read & Write*, só nesse bucket.
3. No servidor, preencha no `infra/prod/.env`: `BIKINHO_R2_ACCOUNT_ID`, `BIKINHO_R2_ACCESS_KEY_ID`,
   `BIKINHO_R2_SECRET_ACCESS_KEY` (e `BIKINHO_R2_BUCKET`, se o nome for outro). Depois recrie a API.

Com `r2` e sem essas chaves a API sobe normalmente: só o envio de fotos responde "ainda não disponível" (503).

## Endereço por CEP

`GET /enderecos/cep/{cep}` busca rua, bairro e cidade no ViaCEP e o ponto no mapa no geocoder; cada CEP fica guardado em
`cep_geo` (um CEP sem ponto é tentado de novo depois de 30 dias). `GET /enderecos/reverso?lat=&lng=` transforma o GPS em
bairro e cidade. O portal (Publicar, Perfil) e o app (Perfil) usam CEP ou "Usar minha localização"; não há mais lista fixa de bairros.

| `BIKINHO_GEOCODER` | O quê |
|---|---|
| `nominatim` (padrão) | OpenStreetMap público: grátis, 1 requisição/s (a API enfileira). Defina `BIKINHO_GEO_USER_AGENT` com um contato do Bikinho. Com volume, use instância própria (`bikinho.geo.nominatim-url`). |
| `google` | Google Geocoding (pago, mais preciso no número). Chave em `BIKINHO_GEO_GOOGLE_KEY`. |
| `nenhum` | Só ViaCEP; o ponto vem do GPS. |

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

### Conta da revisão das lojas

O revisor da App Store / Google Play não recebe o SMS. Durante a revisão, **um** número pode entrar com um código fixo,
sem SMS. No `.env` do servidor (não no repositório):

```
BIKINHO_REVISAO_TELEFONE=11...       # número que vai nas notas para o revisor; não pode ser de administrador
BIKINHO_REVISAO_CODIGO=......        # 6 números; gere no servidor: shuf -i 100000-999999 -n 1
```

Depois `docker compose up -d --force-recreate api`; o log mostra "Conta de revisão das lojas LIGADA". Se a configuração
estiver errada (incompleta, código óbvio ou telefone de administrador), a API sobe normal com a conta desligada e o
log mostra "Conta de revisão das lojas DESLIGADA" com o motivo. Os limites de
envio e de tentativas valem para esse número também. **Depois da aprovação, apague as duas linhas e recrie a API**: com
elas vazias a conta volta a pedir SMS normalmente. Use a conta só como contratante sem dados reais.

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
ACEITO ──concluir (prestador)──▶ CONCLUIDO ──confirmar + nota (fornecedor) ou 48 h──▶ PAGO (repasse liberado)
ACEITO ──desistir (prestador; estorno)──▶ ABERTO
ACEITO ──cancelar (fornecedor, até 24 h antes da data; estorno)──▶ CANCELADO
ACEITO (data passou) / CONCLUIDO (dentro das 48 h) ──contestar (fornecedor)──▶ EM_CONTESTACAO
EM_CONTESTACAO ──prestador responde (uma vez); suporte decide──▶ PAGO (liberar) ou CANCELADO (estornar)
```

Contestação: motivo (`NAO_COMPARECEU`, `SERVICO_INCOMPLETO`, `SERVICO_MAL_FEITO`, `OUTRO`) + descrição. Contestado, o
bico não é confirmado sozinho; o suporte vê os dois lados no Admin → Bicos (contestações primeiro). O bico traz
`prazoCancelamento` (ACEITO) e `prazoContestacao` (CONCLUIDO) para o front mostrar até quando dá.

- Cada resposta de bico traz `acoes`: o front só mostra os botões, a regra fica na API.
- Taxas (12 % prestador + 5 % contratante) são **gravadas no bico** na criação; mudar a taxa no admin só vale para bicos novos.
- Endereço completo e telefones só aparecem para as partes depois que o pagamento é retido.
- Valores em centavos; erros em Problem Details (RFC 9457) com campo `codigo`.

## Provisório no MVP

| Item | Hoje | Depois |
|---|---|---|
| Envio do código de login | `log` em dev (com `BIKINHO_OTP_MOSTRAR_CODIGO=true` o código aparece na tela); `twilio` envia SMS (ver "Login por SMS") | WhatsApp como alternativa mais barata |
| Gateway de pagamento | `fake` aprova na hora; `mercadopago` no modo `split` (sandbox) ou `retencao` (Advanced Payments, falta testar no MP) | ligar a retenção depois de o MP habilitar e do teste no sandbox |
| Geocodificação | ViaCEP + Nominatim público, com cache por CEP | instância própria ou Google quando o volume crescer |
| Notificações | log após commit | push, WhatsApp, e-mail |
| Contestação | suporte decide entre liberar tudo e estornar tudo | estorno parcial, fotos anexadas, prazo para o prestador responder |
