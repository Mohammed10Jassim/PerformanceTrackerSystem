# Domain Migration: IP addresses to rishikirti.com

Status on 2026-12-23: production runs on the public domains. Some follow-up work is still open (section 7).

This note replaces the IP-based Keycloak and CORS values in
[05 Production Deployment](./05-production-deployment.md). It contains no secrets; keep it that way.

## 1. URLs

| Part | URL | Served by |
|------|-----|-----------|
| Frontend | `https://performance.rishikirti.com` | nginx, static files in `/var/www/performance-tracker` |
| Backend API | `https://api-performance.rishikirti.com` | nginx → port 8080, container `performance-tracker-app` |
| Keycloak | `https://auth-performance.rishikirti.com` | nginx → port 8081, container `performance-keycloak`, realm `rkt` |

- All three names resolve to the public IP `14.97.63.222`, which forwards ports 80 and 443 to nginx on `192.168.0.57`.
- HTTP redirects to HTTPS. TLS ends at nginx.
- The certificate is the existing `*.rishikirti.com` wildcard, `/etc/nginx/ssl/store.rishikirti.com.crt` and `.key`.
  **It expires on 28 March 2027.** Other sites on this server use it too.
- The same nginx also serves `store`, `auth` and `projectsapi` (`.rishikirti.com`). Always run `nginx -t` before a reload.
- `auth.rishikirti.com` is a **different** Keycloak. The PMS uses `auth-performance`.

## 2. Backend settings

| Setting | Value | Set in |
|---------|-------|--------|
| `KEYCLOAK_ISSUER_URI` | `https://auth-performance.rishikirti.com/realms/rkt` | `docker/compose.yml` |
| `KEYCLOAK_JWK_SET_URI` | `https://auth-performance.rishikirti.com/realms/rkt/protocol/openid-connect/certs` | `docker/compose.yml` |
| `KEYCLOAK_SERVER_URL` | `https://auth-performance.rishikirti.com` | `docker/compose.yml` |
| `CORS_ALLOWED_ORIGINS` | `https://performance.rishikirti.com,https://192.168.0.57,http://192.168.0.57` | `backend/.env` |

- Paths are relative to `~/Perfomance-tracker` on the server (the folder name is spelled this way).
- Values under `environment:` in `compose.yml` override the same names in `backend/.env`.
- The issuer must match the `iss` value in the login token exactly, or every API call returns 401.
- CORS origins have no path: `https://performance.rishikirti.com`, never `https://performance.rishikirti.com/*`.
- Do not add `Access-Control-*` headers in nginx. The backend sends them.

Keycloak always reports the issuer `https://auth-performance.rishikirti.com/realms/rkt`, even when it is called on
port 8081. Its hostname settings on the server were not reviewed for this note.

## 3. nginx files

| File | Purpose |
|------|---------|
| `/etc/nginx/conf.d/auth-performance.rishikirti.com.conf` | Keycloak domain |
| `/etc/nginx/conf.d/api-performance.rishikirti.com.conf` | API domain |
| `/etc/nginx/sites-available/performance.rishikirti.com` | Frontend; also proxies `/api/` and public Keycloak paths |
| `/etc/nginx/conf.d/00-pms-keycloak-admin.conf` | Rule that limits the Keycloak admin console |
| `/etc/nginx/sites-available/performance-tracker` | Redirects the old `192.168.0.57` address to `https://performance.rishikirti.com` |

### Keycloak admin console

`/admin` and `/realms/master` on `auth-performance` are limited to private network addresses. Other visitors should get 403.
On `performance.rishikirti.com`, `/realms/master` returns 404.

- Office PCs that use the public name appear to arrive as the router, `192.168.0.1`, which is allowed.
- With a VPN such as Cloudflare WARP on, you should get 403. Turn it off, or add
  `192.168.0.57 auth-performance.rishikirti.com` to the PC's hosts file.
- The backend uses `/admin` for user sync through this domain. Keep the private ranges allowed, or sync will fail.

## 4. Changes on 2026-12-23

| Change | Backup on the server |
|--------|----------------------|
| Backend release: employees can create tasks on their own KPAs (pull request #1) | `backups/20261223-181901/` and image `performance-tracker:rollback-20261223-181901` |
| Keycloak admin restriction in nginx | `backups/nginx-20261223-183642/` |
| Old address `192.168.0.57` redirects (301) to the new site | `backups/nginx-oldip-20261223-184635/` |

The first backup holds the JAR, `.env`, `compose.yml` and a database dump. The domain switch itself (DNS, first nginx
files, Keycloak hostname, frontend build) was done separately, and its backups are not recorded here.

## 5. Rollback

These commands undo the three changes above. They do not move production back to IP addresses.

Backend release:

```bash
sudo bash <<'EOF'
set -e; P=/home/odoo/Perfomance-tracker; TS=20261223-181901
cp -p $P/backups/$TS/PerformanceTracker-0.0.1-SNAPSHOT.jar $P/backend/
docker tag performance-tracker:rollback-$TS performance-tracker:latest
cd $P/docker && docker compose --env-file ../backend/.env -f compose.yml up -d --no-deps --no-build --force-recreate app </dev/null
EOF
```

Keycloak admin restriction (this opens the console to the internet again):

```bash
sudo bash <<'EOF'
set -e; B=/home/odoo/Perfomance-tracker/backups/nginx-20261223-183642
cp -p $B/auth-performance.rishikirti.com.conf /etc/nginx/conf.d/
cp -p $B/performance.rishikirti.com /etc/nginx/sites-available/
rm -f /etc/nginx/conf.d/00-pms-keycloak-admin.conf
nginx -t && systemctl reload nginx
EOF
```

Old address redirect (browsers may remember it until their cache is cleared):

```bash
sudo bash <<'EOF'
set -e; B=/home/odoo/Perfomance-tracker/backups/nginx-oldip-20261223-184635
cp -p $B/performance-tracker /etc/nginx/sites-available/
nginx -t && systemctl reload nginx
EOF
```

Never run `docker compose down -v`: it deletes the data volumes.

## 6. Development and builds

Dev does not use the domains.

- **Backend:** the default profile is `dev`, with Keycloak at `http://192.168.0.120:8081` and a local PostgreSQL.
  Build with `mvn package`. Production uses the same JAR with `SPRING_PROFILES_ACTIVE=prod`.
- **Frontend:** the API and Keycloak URLs are fixed at build time, so dev and prod need separate builds. The source is not
  in this repository or on the server. In the 2 December build the URLs were in `src/Baseurl.js` and
  `src/auth/keycloak.js`. The frontend developer should add the build steps here.

## 7. Open items

- [ ] Confirm from a phone on mobile data that the Keycloak admin console returns 403.
- [ ] Confirm that the Users page and user sync still work after the admin restriction.
- [ ] Remove `console.log(keycloak.token)` from the frontend. The live build still prints the login token.
- [ ] Bind ports 8080 and 8081 to `127.0.0.1`. Both are still reachable on the office network.
- [ ] Ask the network admin to confirm that the router forwards only 80 and 443.
- [ ] After a stable week, remove the IP addresses from `CORS_ALLOWED_ORIGINS`.
- [ ] Rotate the `performance-tracker-admin` client secret (an old one was committed to Git), and check that the Keycloak
      admin password is not a default one.
- [ ] Turn on HSTS for the frontend and API once everything has been stable for a few days.
- [ ] Plan firewall rules with the cluster team, because this server is also a k3s node.
- [ ] Plan a move of Keycloak from its built-in H2 file database to PostgreSQL.
- [ ] Renew the wildcard certificate before 28 March 2027.
