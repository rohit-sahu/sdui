# syntax=docker/dockerfile:1
# Frontend image, three stages (static files behind nginx). Unverified until the docker workflow is green.

# Stage 1: tools
FROM node:20-alpine AS base
WORKDIR /app
RUN corepack enable && corepack prepare pnpm@9 --activate

# Stage 2: install and build. The mock client must NOT ship in a deployed build. Empty API URL = same origin, served through nginx.
FROM base AS build
COPY pnpm-workspace.yaml package.json pnpm-lock.yaml ./
COPY packages ./packages
COPY apps ./apps
RUN --mount=type=cache,target=/root/.local/share/pnpm/store pnpm install --frozen-lockfile
ENV VITE_USE_MOCK=false VITE_API_URL=
ARG VITE_OIDC_AUTHORITY=
ARG VITE_OIDC_CLIENT_ID=sdui-web
ENV VITE_OIDC_AUTHORITY=$VITE_OIDC_AUTHORITY VITE_OIDC_CLIENT_ID=$VITE_OIDC_CLIENT_ID
RUN pnpm --filter journey-web build

# Stage 3: runtime. nginx fills ${KEYCLOAK_ORIGIN} into the CSP at start (envsubst on /etc/nginx/templates).
FROM nginx:1.27-alpine AS runtime
COPY --from=build /app/apps/journey-web/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/templates/default.conf.template
ENV KEYCLOAK_ORIGIN=""
EXPOSE 80
HEALTHCHECK --interval=15s --timeout=3s --retries=5 CMD wget -qO /dev/null http://127.0.0.1/ || exit 1
