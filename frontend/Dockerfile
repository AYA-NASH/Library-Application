FROM node:20-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci || npm install
COPY . .

ARG VITE_API_BASE_URL=/api
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL

ARG VITE_GOOGLE_CLIENT_ID
ARG VITE_STRIPE_PUBLISHABLE_KEY

RUN [ -z "$VITE_GOOGLE_CLIENT_ID" ] && unset VITE_GOOGLE_CLIENT_ID; \
    [ -z "$VITE_STRIPE_PUBLISHABLE_KEY" ] && unset VITE_STRIPE_PUBLISHABLE_KEY; \
    npm run build

FROM nginx:alpine
COPY nginx.conf /etc/nginx/nginx.conf.template

COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
CMD ["/bin/sh", "-c", "envsubst '${BACKEND_URL} ${BACKEND_HOST}' < /etc/nginx/nginx.conf.template > /etc/nginx/conf.d/default.conf && nginx -g 'daemon off;'"]

