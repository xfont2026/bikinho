# Build do portal e imagem do Caddy que o serve. Contexto: a raiz do repositório
# (o que entra está em portal.Dockerfile.dockerignore, por lista do que é permitido).
FROM node:24-slim AS build
RUN corepack enable
WORKDIR /src
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
COPY app/package.json app/
COPY packages/api-client/package.json packages/api-client/
COPY portal/package.json portal/
RUN pnpm install --frozen-lockfile --filter "@bikinho/portal..."
COPY packages/api-client packages/api-client
COPY portal portal
RUN pnpm --filter @bikinho/portal build

FROM caddy:2-alpine
COPY infra/prod/Caddyfile /etc/caddy/Caddyfile
COPY --from=build /src/portal/dist /srv
