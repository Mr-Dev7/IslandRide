# IslandRide — Production Deployment & Rollback Guide

## 1. Overview

IslandRide utilizes a modular monolith architecture packaged into lightweight, secure Docker containers managed by Docker Compose or orchestration systems (e.g. Kubernetes, AWS ECS, or standalone Docker host).

### Key Architectural Topology
- **Edge Layer**: Nginx Reverse Proxy (Frontend container) serving Angular static bundle, terminating SSL, forwarding `/api/` to Backend.
- **Application Engine**: Spring Boot 4.1.2 on Java 25 LTS running on container port 8080.
- **Data Tier**:
  - MySQL 8.4 LTS for ACID relational storage and transactional inventory holds.
  - Redis 7.4 Alpine for rate limiting, distributed lock coordination, and ephemeral reservation holds.
- **Storage Tier**: Persistent volume mount (`islandride-storage-data`) keeping uploaded vehicle images and private documents outside container root.

---

## 2. Pre-Deployment Configuration

Create the production environment file (`.env`) from `.env.example`:
```bash
cp .env.example .env
chmod 600 .env
```

Ensure all mandatory production variables are populated:
- `SPRING_PROFILES_ACTIVE=prod`
- `DB_HOST`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`
- `REDIS_HOST`, `REDIS_PASSWORD`
- `JWT_SECRET` (generate with `openssl rand -hex 32`)
- `CORS_ALLOWED_ORIGINS` (explicit domain, e.g. `https://islandride.in`)
- `RATELIMIT_TRUSTED_PROXIES` (IP of your upstream Nginx or cloud load balancer)
- `MAIL_ENABLED=true`, `MAIL_HOST`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`
- `ISLANDRIDE_PAYMENT_PROVIDER=razorpay`, `ISLANDRIDE_PAYMENT_LIVE_ENABLED=true`
- `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`
- `SWAGGER_ENABLED=false`

---

## 3. Initial Deployment Procedure

1. **Build and Start Production Containers**:
   ```bash
   docker compose -f docker-compose.prod.yml --env-file .env up -d --build
   ```

2. **Monitor Startup & Healthchecks**:
   ```bash
   docker compose -f docker-compose.prod.yml ps
   ```
   Both MySQL and Redis will complete initial health probes before the backend starts. Once the backend passes its `/actuator/health` probe (`UP`), the Nginx frontend will accept client traffic.

3. **Verify Database Migrations**:
   Flyway executes automatically during Spring Boot startup:
   ```bash
   docker compose -f docker-compose.prod.yml logs backend | grep -i flyway
   ```
   Confirm all migrations up to `V15__email_verification_tokens.sql` have been successfully applied.

4. **Verify Application Health**:
   ```bash
   curl -i http://localhost/actuator/health
   # Expected response: HTTP 200 OK {"status":"UP"}
   ```

---

## 4. Rolling Upgrade Procedure

To deploy a new application release with minimal downtime:

1. **Pull or Rebuild Updated Images**:
   ```bash
   docker compose -f docker-compose.prod.yml build backend frontend
   ```

2. **Update Backend Gracefully**:
   The backend container has `stop_grace_period: 30s` configured, allowing active HTTP transactions and hold reservations to drain:
   ```bash
   docker compose -f docker-compose.prod.yml up -d --no-deps backend
   ```

3. **Verify Health Probe**:
   ```bash
   docker compose -f docker-compose.prod.yml ps backend
   ```

4. **Update Frontend Container**:
   ```bash
   docker compose -f docker-compose.prod.yml up -d --no-deps frontend
   ```

---

## 5. Rollback Procedure

If unexpected errors occur during deployment:

1. **Rollback Container Images**:
   ```bash
   # Re-tag or point to previous image hash in docker-compose.prod.yml
   docker compose -f docker-compose.prod.yml up -d --no-deps backend frontend
   ```

2. **Database Rollback (if schema migration is incompatible)**:
   - Stop backend to halt writes:
     ```bash
     docker compose -f docker-compose.prod.yml stop backend
     ```
   - Restore database from pre-deployment backup:
     ```bash
     ./scripts/restore-db.sh /backups/islandride_db_backup_pre_deploy.sql.gz
     ```
   - Restart backend on previous release version:
     ```bash
     docker compose -f docker-compose.prod.yml up -d backend
     ```

---

## 6. Telemetry & Monitoring

- Health check probe: `GET /actuator/health` (public, show-details=never).
- Application info: `GET /actuator/info` (public).
- Administrative metrics & prometheus: `GET /actuator/metrics`, `GET /actuator/prometheus` (restricted to `ROLE_SUPER_ADMIN`).

