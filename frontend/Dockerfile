FROM node:26-alpine AS build
WORKDIR /app

# The dependencies in their own layer: they are installed again only when the lock file changes.
COPY package.json package-lock.json ./
RUN npm ci

COPY . .
# These tests need no database, so they run here: a failure stops the build.
RUN npm test && npm run build

FROM nginx:alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
