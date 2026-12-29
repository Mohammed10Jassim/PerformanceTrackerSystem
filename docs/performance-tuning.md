# Performance tuning (December 2026)

Goal: a faster backend with no change to the API. Work was done and measured on DEV (102 employees, 18 KRAs, local
PostgreSQL 18). Branch: `feature/performance-tuning`.

## 1. Result

SQL queries for the same 342 requests (114 GET calls for each of three roles):

| Role | Before | After |
|---|---|---|
| ADMIN | 1353 | 467 |
| MANAGER | 830 | 606 |
| EMPLOYEE | 617 | 429 |
| **Total** | **2800** | **1502** |

ADMIN timings, mean of two alternating runs of the original and the final code after a JVM warm-up. Each run takes the
median of 5 calls. Differences of a few milliseconds are noise.

| Endpoint | Before ms | After ms | Before queries | After queries |
|---|---|---|---|---|
| `/employees?size=1000` | 46.0 | 11.1 | 150 | 10 |
| `/users?activeOnly=true` | 25.9 | 6.8 | 204 | 8 |
| `/users` | 22.0 | 10.4 | 206 | 8 |
| `/employees?search=an&size=1000` | 21.2 | 7.1 | 57 | 6 |
| `/department-designations?size=1000` | 17.6 | 6.3 | 47 | 4 |
| `/employees` | 15.3 | 9.2 | 46 | 7 |
| `/designations?size=1000` | 15.1 | 5.8 | 36 | 3 |
| `/designations` | 14.4 | 8.4 | 23 | 4 |
| `/department-designations` | 11.7 | 5.0 | 20 | 5 |
| `/project-departments` | 10.2 | 5.2 | 12 | 5 |
| `/project-kras` | 4.8 | 8.9 | 16 | 6 |

Endpoints whose query count did not change stayed within about 1 ms on average.

Response size with gzip: `/employees?size=1000` 31.8 KB to 3.9 KB, `/users` 23.7 KB to 5.4 KB.

## 2. What changed

| Change | Where |
|---|---|
| Lazy associations are loaded for up to 50 rows per query | `spring.jpa.properties.hibernate.default_batch_fetch_size=50` |
| Designation list loads all department mappings with one query per page | `DesignationServiceImpl.getAllDesignations` |
| JSON responses are compressed for clients that accept gzip | `server.compression.*` |
| The Keycloak client's internal id is looked up once, not on every call | `KeycloakUserServiceImpl.getClientResource` |
| Keycloak calls time out: 5 s to connect, 30 s to read | `KeycloakAdminProperties`; override with `keycloak.admin.connect-timeout` and `keycloak.admin.read-timeout` |

If the `performance-tracker` client is deleted and recreated in Keycloak, restart the backend.

Batch loading was chosen over join fetches because it leaves the main query unchanged. Most lists have no `ORDER BY`, so a
different main query could change the row order.

### Considered and not done

- **Cache (Caffeine):** none was added, so there are no caches or TTLs. The lists take about 5-10 ms; a cache would add
  a risk of stale data for little gain.
- **Indexes:** none were added and there is no `db/perf-indexes.sql`. The largest table is 3 pages, the main queries run in
  under 1.5 ms, and PostgreSQL prefers sequential scans at this size. Every foreign key has an index except
  `user_roles.role_id`, which no captured query filters on. Text search uses `LIKE '%...%'`, which a B-tree index cannot
  serve. Check again when a table reaches several thousand rows.
- **Entity graphs on `findById`:** tried and reverted. Fewer queries, but no speed-up; it measured about 1 ms slower, which is
  close to the noise.
- **Connection pool:** the HikariCP defaults stay (10 connections, 30 s wait).
- **`POST /keycloak/sync-users`:** still one Keycloak call per user. The bulk lookup misses roles inherited through groups.

## 3. Known issue: unsorted lists

Lists without a `sort` parameter have no `ORDER BY`. PostgreSQL can return the rows in a different order for identical
requests, or after its automatic cleanup, so rows can repeat or go missing between pages. This was already the case
before this work. A default sort by `id` would fix it but changes the current order, so it was left as it is.

## 4. Checking a change

`GoldenResponseIT` calls every GET endpoint as ADMIN, MANAGER and EMPLOYEE against the DEV database and compares status and JSON
with a recorded baseline. It sends only GET requests and needs no user passwords. It is not part of a normal `mvn test`.

```powershell
mvn --% test -Dtest=GoldenResponseIT -Dgolden.mode=record -Dgolden.overwrite=true
mvn --% test -Dtest=GoldenResponseIT -Dgolden.mode=compare
```

- Record on the old code, compare on the new code. Timings and query counts are in `metrics.csv`.
- `KEYCLOAK_ADMIN_CLIENT_SECRET` must be set. Add `-Dgolden.keycloak=false` to skip the two `/keycloak` endpoints.
- `baseline/` contains real employee data and is ignored by git.
- If only unsorted lists differ, run the old code again: the order may have changed in the database (section 3).

Not covered: the two `/keycloak` endpoints were not measured (no DEV secret), and create/update calls are covered only by the
existing tests.

## 5. PROD and rollback

- No schema or data change, no new environment variable. The JAR starts with the `prod` profile and `ddl-auto=validate`
  (checked against the DEV database).
- Before deploying, check that nginx passes the backend's `Content-Encoding: gzip` through and does not compress it again.
- Before deploying: tag the running image as `performance-tracker:rollback-<date>`, copy the old JAR and take a database dump.
- Rollback: tag that image as `performance-tracker:latest` again and recreate only the `app` container with `--no-deps`. The
  database needs no rollback.

## 6. When Redis would be worth it

1. Not now: there is one backend instance and no cache.
2. It becomes useful with two or more instances that must share cached data.
3. The same applies to rate limits or sessions shared between instances.
4. If a cache is needed on one instance, start with Caffeine and `@Cacheable`.
5. Moving from Caffeine to Redis later is mostly configuration: the annotations stay, but Redis needs a dependency, a
   server and serializable values.
