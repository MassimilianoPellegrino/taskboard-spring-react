# The frontend image, in two stages.
# 1. "build": Node installs the dependencies, runs the tests and builds the static files (dist/).
# 2. the final image: only nginx and those files. Node is not needed to serve HTML, CSS and JS.

FROM node:26-alpine AS build
WORKDIR /app

# First only the dependency list: as long as it does not change, this layer comes from the cache.
COPY package.json package-lock.json ./
RUN npm ci

COPY . .
# The frontend tests need nothing outside (no database): they run here, and a failure stops the build.
RUN npm test && npm run build

FROM nginx:alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
