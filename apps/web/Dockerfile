FROM node:22-bookworm-slim

WORKDIR /app

COPY package.json package-lock.json ./
COPY apps/web/package.json ./apps/web/
RUN npm ci --workspace apps/web

WORKDIR /app/apps/web

COPY apps/web/ .
RUN npm run build

EXPOSE 3301

CMD ["npm", "run", "start", "--", "--hostname", "0.0.0.0"]
