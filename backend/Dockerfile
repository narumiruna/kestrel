FROM node:22-bookworm-slim

RUN apt-get update \
    && apt-get install -y --no-install-recommends openssl \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app

COPY package.json package-lock.json ./
COPY backend/package.json backend/prisma.config.ts ./backend/
COPY backend/prisma/schema.prisma ./backend/prisma/
RUN npm ci --workspace backend

WORKDIR /app/backend
COPY backend/ .
RUN npm run build

EXPOSE 3300

CMD ["npm", "run", "start:prod"]
