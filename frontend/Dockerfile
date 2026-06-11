# ===================================================================
# Frontend Dockerfile — Multi-stage build
# ===================================================================
# Stage 1: Build Angular with Node.js
# Stage 2: Serve static files with Nginx
# ===================================================================

# --- Stage 1: Build ---
FROM node:20-alpine AS build
WORKDIR /app
COPY package.json package-lock.json* ./
RUN npm ci
COPY . .
RUN npm run build -- --configuration production

# --- Stage 2: Serve with Nginx ---
FROM nginx:alpine
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html
# Angular routing: redirect all paths to index.html
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
