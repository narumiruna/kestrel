FROM node:22-bookworm-slim

RUN apt-get update \
    && apt-get install -y --no-install-recommends openssl \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app

COPY package.json package-lock.json ./
COPY apps/backend/package.json apps/backend/prisma.config.ts ./apps/backend/
COPY apps/backend/prisma/schema.prisma ./apps/backend/prisma/
RUN npm ci --workspace apps/backend

WORKDIR /app/apps/backend
COPY apps/backend/ .
RUN npm run build

EXPOSE 3300

CMD ["npm", "run", "start:prod"]
