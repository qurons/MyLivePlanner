FROM node:24-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:1.30-alpine
# Pull Alpine security fixes released after the base image was built (Trivy image scan gate).
RUN apk upgrade --no-cache
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/live-planner-admin/browser /usr/share/nginx/html
EXPOSE 80
