# Frontend image: builds the React UI with Vite, then serves it with nginx, which also forwards /api to the
# backend. That keeps the UI and the API on one origin, as CloudFront does in the deployed system.
# Build context: the frontend/ folder. Vite writes the VITE_* values into the bundle at build time, so they
# are build arguments. They identify the Firebase project and are public, not secrets.

FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
ARG VITE_FIREBASE_API_KEY
ARG VITE_FIREBASE_AUTH_DOMAIN
ARG VITE_FIREBASE_PROJECT_ID
ARG VITE_FIREBASE_APP_ID
ARG VITE_API_URL=
RUN npm run build

FROM nginx:stable-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
