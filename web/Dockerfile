FROM node:22-bookworm-slim

WORKDIR /app

COPY package.json package-lock.json ./
COPY web/package.json ./web/
RUN npm ci --workspace web

WORKDIR /app/web

COPY web/ .
RUN npm run build

EXPOSE 3301

CMD ["npm", "run", "start", "--", "--hostname", "0.0.0.0"]
