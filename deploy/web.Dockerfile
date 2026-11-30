# Builds the Angular app and serves it with nginx, which also forwards /api to the two services.
FROM node:24.22.3-slim AS build
WORKDIR /web
COPY web/package.json web/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY web/ ./
ENV NG_CLI_ANALYTICS=false
RUN npx ng build

FROM nginx:1.30.8-alpine
COPY deploy/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /web/dist/web/browser /usr/share/nginx/html
