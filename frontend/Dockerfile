FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
COPY shared/package.json shared/
COPY customer-web/package.json customer-web/
COPY kitchen-web/package.json kitchen-web/
RUN npm ci
COPY . .
ARG APP
RUN test -n "$APP" && npm run build -w "$APP"

FROM nginx:1.29-alpine
ARG APP
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/${APP}/dist /usr/share/nginx/html
EXPOSE 80
