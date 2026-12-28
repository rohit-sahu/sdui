# O1: frontend image (static files behind nginx). Unverified until the docker workflow is green.
FROM node:20-alpine AS build
WORKDIR /app
RUN corepack enable && corepack prepare pnpm@9 --activate
COPY pnpm-workspace.yaml package.json pnpm-lock.yaml ./
COPY packages ./packages
COPY apps ./apps
RUN pnpm install --frozen-lockfile
# The mock client must NOT ship in a deployed build. Empty API URL = same origin, served through nginx.
ENV VITE_USE_MOCK=false VITE_API_URL=
ARG VITE_OIDC_AUTHORITY=
ARG VITE_OIDC_CLIENT_ID=sdui-web
ENV VITE_OIDC_AUTHORITY=$VITE_OIDC_AUTHORITY VITE_OIDC_CLIENT_ID=$VITE_OIDC_CLIENT_ID
RUN pnpm --filter journey-web build

FROM nginx:1.27-alpine
COPY --from=build /app/apps/journey-web/dist /usr/share/nginx/html
# nginx fills ${KEYCLOAK_ORIGIN} from the environment at start (envsubst on /etc/nginx/templates). Only variables that are set are replaced.
COPY nginx.conf /etc/nginx/templates/default.conf.template
ENV KEYCLOAK_ORIGIN=""
EXPOSE 80
