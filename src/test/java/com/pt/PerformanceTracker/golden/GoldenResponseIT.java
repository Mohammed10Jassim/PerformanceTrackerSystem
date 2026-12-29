package com.pt.PerformanceTracker.golden;

import com.pt.PerformanceTracker.organization.department.repository.DepartmentRepository;
import com.pt.PerformanceTracker.security.keycloak.config.KeycloakAdminProperties;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientRequestFilter;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.admin.client.spi.ResteasyClientClassicProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Golden-response check: calls every GET endpoint as ADMIN, MANAGER and EMPLOYEE against the DEV database.
 * Sends only GET requests. JWT signature checks are replaced by test tokens; roles, scoping and SQL are real. Not part of a normal "mvn test" run (class name ends in IT).
 *
 * mvn test -Dtest=GoldenResponseIT -Dgolden.mode=record    writes baseline/ (contains real employee data, git-ignored)
 * mvn test -Dtest=GoldenResponseIT -Dgolden.mode=compare   compares with baseline/, writes target/golden/
 *
 * Environment: KEYCLOAK_ADMIN_CLIENT_SECRET; the /keycloak cases are skipped with -Dgolden.keycloak=false.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.profiles.active=dev",
        // Never alter the schema from this check; also proves that validate accepts it.
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.session_factory.statement_inspector=com.pt.PerformanceTracker.golden.GoldenResponseIT$SqlCounter",
        // Production-like logging, otherwise the dev TRACE logging dominates the timings.
        "spring.jpa.show-sql=false",
        "logging.level.root=WARN",
        "logging.level.com.pt.PerformanceTracker=WARN",
        "logging.level.org.springframework.security=WARN",
        "logging.level.org.hibernate.SQL=OFF",
        "logging.level.org.hibernate.orm.jdbc.bind=OFF"
})
class GoldenResponseIT
{
    private static final Path BASELINE = Path.of("baseline");
    private static final Path OUTPUT = Path.of("target", "golden");
    private static final List<String> ROLES = List.of("ADMIN", "MANAGER", "EMPLOYEE");
    private static final int RUNS = 5;
    private static final int WARM_UP_PASSES = 6;
    private static final long MISSING_ID = 999_999_999L;

    /** Resources with both a list and a /{id} endpoint. */
    private static final List<String> RESOURCES = List.of("departments", "designations", "department-designations", "employees",
            "projects", "project-departments", "users", "project-kras", "project-kpas", "project-kpa-employees", "project-kpa-tasks");
    private static final Set<String> UNPAGED = Set.of("departments", "users");
    private static final Set<String> SEARCHABLE = Set.of("employees", "projects", "project-kras", "project-kpas", "project-kpa-tasks");
    private static final Set<String> DEPARTMENT_FILTER = Set.of("department-designations", "employees", "project-departments",
            "project-kras", "project-kpas", "project-kpa-employees", "project-kpa-tasks");

    /** Values that differ on every call. */
    private static final Set<String> VOLATILE_FIELDS = Set.of("timestamp", "traceId", "issuedAt");
    /** HashSets of objects without equals/hashCode: their JSON order is already random today. */
    private static final Set<String> UNORDERED_FIELDS = Set.of("roles", "designations");

    /**
     * Unsorted queries whose row order already changes between identical calls (PostgreSQL switches from a custom to a
     * generic plan). Only for these the rows are compared regardless of order; everything else must keep its order.
     */
    private static final Set<String> UNSTABLE_ORDER = Set.of("project-kpas_all", "project-kpa-employees_all", "project-kpa-tasks_all",
            "security_authorities");

    /** Unsorted first pages where the same plan switch even changes which rows are on the page (seen on the original code). */
    private static final Set<String> UNSTABLE_PAGE = Set.of("project-kpas", "project-kpas_active", "project-kpa-tasks", "project-kpa-tasks_active");

    /** DEV users whose data the baseline shows. */
    private static final Map<String, String> USERS = Map.of(
            "ADMIN", "mohammed.jassim@kirtitec.com",
            "MANAGER", "piyush.koley@kirtitec.com",
            "EMPLOYEE", "sudhir.yadav@kirtitec.com");
    static final Map<String, Jwt> TOKENS = new ConcurrentHashMap<>();
    static final AtomicInteger SQL = new AtomicInteger();
    static final AtomicInteger KEYCLOAK = new AtomicInteger();

    public static class SqlCounter implements StatementInspector
    {
        @Override
        public String inspect(String sql)
        {
            SQL.incrementAndGet();
            return sql;
        }
    }

    @TestConfiguration
    static class CountingKeycloakConfig
    {
        /** Same client as KeycloakAdminConfig, plus a request counter (token requests are counted too). */
        @Bean
        @Primary
        Keycloak countingKeycloak(KeycloakAdminProperties properties)
        {
            Client client = new ResteasyClientClassicProvider().newRestEasyClient(null, null, false);
            client.register((ClientRequestFilter) context -> KEYCLOAK.incrementAndGet());
            return KeycloakBuilder.builder()
                    .serverUrl(properties.getServerUrl())
                    .realm(properties.getRealm())
                    .clientId(properties.getClientId())
                    .clientSecret(properties.getClientSecret())
                    .grantType(OAuth2Constants.CLIENT_CREDENTIALS)
                    .resteasyClient(client)
                    .build();
        }
    }

    /** Accepts only the random tokens created by this run, so no user password is needed. */
    @TestConfiguration
    static class LocalTokenConfig
    {
        @Bean
        @Primary
        JwtDecoder localJwtDecoder()
        {
            return token ->
            {
                Jwt jwt = TOKENS.get(token);
                if (jwt == null)
                {
                    throw new BadJwtException("Unknown test token");
                }
                return jwt;
            };
        }
    }

    record Result(int status, String body, int bytes, double medianMs, int sql, int keycloak) {}

    @Value("${local.server.port}")
    private int port;
    @Autowired
    private DepartmentRepository departmentRepository;
    @Autowired
    private JdbcTemplate jdbc;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

    /** Needs no credentials: proves that the SQL counter and the HTTP path work. */
    @Test
    void harnessIsWired() throws Exception
    {
        SQL.set(0);
        departmentRepository.count();
        assertEquals(1, SQL.get(), "SQL statements counted");
        assertEquals(401, get("/departments", null).statusCode());
    }

    /** Compression may only change the transfer, never the JSON itself. */
    @Test
    void compressedJsonIsIdentical() throws Exception
    {
        String token = logIn().get("ADMIN");
        String path = "/project-kras?size=1000&sort=id";
        byte[] plain = get(path, token).body();
        HttpResponse<byte[]> compressed = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + token)
                .header("Accept-Encoding", "gzip").GET().build(), HttpResponse.BodyHandlers.ofByteArray());

        assertEquals("gzip", compressed.headers().firstValue("Content-Encoding").orElse("none"));
        assertArrayEquals(plain, new GZIPInputStream(new ByteArrayInputStream(compressed.body())).readAllBytes());
    }

    @Test
    @EnabledIfSystemProperty(named = "golden.mode", matches = "record|compare")
    void goldenResponses() throws Exception
    {
        boolean record = "record".equals(System.getProperty("golden.mode"));
        Map<String, String> tokens = logIn();

        Path idsFile = BASELINE.resolve("ids.json");
        Path fingerprintFile = BASELINE.resolve("data-fingerprint.txt");
        if (record)
        {
            assertTrue(!Files.exists(idsFile) || Boolean.getBoolean("golden.overwrite"),
                    "baseline/ already exists; add -Dgolden.overwrite=true to replace it");
            write(idsFile, json.writeValueAsString(sampleIds(tokens)));
            write(fingerprintFile, fingerprint());
        }
        assertTrue(Files.exists(idsFile), "No baseline yet: run with -Dgolden.mode=record first");
        boolean sameData = Files.readString(fingerprintFile).equals(fingerprint());

        Map<String, String> cases = cases(json.readTree(Files.readString(idsFile)));
        List<String> problems = new ArrayList<>();
        List<String> csv = new ArrayList<>(List.of("role,case,path,status,median_ms,sql,keycloak,bytes"));

        // Warm up the JVM first; otherwise code that runs fewer queries looks slower because it is less warmed up.
        for (int pass = 0; pass < WARM_UP_PASSES; pass++)
        {
            for (String role : ROLES)
            {
                for (String path : cases.values())
                {
                    get(path, tokens.get(role));
                }
            }
        }

        for (String role : ROLES)
        {
            for (Map.Entry<String, String> entry : cases.entrySet())
            {
                String label = role + "/" + entry.getKey();
                Result result = measure(entry.getValue(), tokens.get(role), label, problems);
                csv.add(String.format(Locale.ROOT, "%s,%s,\"%s\",%d,%.1f,%d,%d,%d", role, entry.getKey(), entry.getValue(),
                        result.status(), result.medianMs(), result.sql(), result.keycloak(), result.bytes()));

                String relative = role + "/" + entry.getKey() + ".json";
                String actual = "{\"status\":" + result.status() + ",\"body\":\n" + result.body() + "\n}\n";
                if (record)
                {
                    write(BASELINE.resolve(relative), actual);
                    continue;
                }
                write(OUTPUT.resolve("actual").resolve(relative), actual);
                Path expected = BASELINE.resolve(relative);
                if (!Files.exists(expected))
                {
                    problems.add(label + ": no baseline file");
                }
                else if (!Files.readString(expected).equals(actual))
                {
                    problems.add(label + ": response differs from baseline");
                }
            }
        }

        write((record ? BASELINE : OUTPUT).resolve("metrics.csv"), String.join("\n", csv) + "\n");
        System.out.printf("GOLDEN %s: %d responses, %d problem(s)%n", record ? "record" : "compare", ROLES.size() * cases.size(), problems.size());
        problems.forEach(problem -> System.out.println("GOLDEN PROBLEM " + problem));
        assertTrue(problems.isEmpty(), problems.size() + " problem(s)"
                + (sameData ? "" : "; DEV data changed since the baseline, so differences may not come from the code"));
    }

    private Map<String, String> cases(JsonNode ids)
    {
        Map<String, String> cases = new LinkedHashMap<>();
        long departmentId = ids.get("departments").get(0).asLong();
        long employeeId = ids.get("employees").get(0).asLong();

        for (String resource : RESOURCES)
        {
            cases.put(resource, "/" + resource);
            cases.put(resource + "_active", "/" + resource + "?activeOnly=true");
            if (!UNPAGED.contains(resource))
            {
                cases.put(resource + "_all", "/" + resource + "?size=1000");
                cases.put(resource + "_page2", "/" + resource + "?page=1&size=5&sort=id,desc");
            }
            if (SEARCHABLE.contains(resource))
            {
                cases.put(resource + "_search", "/" + resource + "?search=an&size=1000");
            }
            if (DEPARTMENT_FILTER.contains(resource))
            {
                cases.put(resource + "_department", "/" + resource + "?departmentId=" + departmentId + "&size=1000");
            }
            for (JsonNode id : ids.get(resource))
            {
                cases.put(resource + "_id_" + id.asLong(), "/" + resource + "/" + id.asLong());
            }
            cases.put(resource + "_id_missing", "/" + resource + "/" + MISSING_ID);
        }
        for (JsonNode id : ids.get("projects"))
        {
            cases.put("projects_statuses_" + id.asLong(), "/projects/" + id.asLong() + "/available-statuses");
        }
        for (String resource : List.of("project-kras", "project-kpas", "project-kpa-employees", "project-kpa-tasks"))
        {
            cases.put(resource + "_employee", "/" + resource + "?employeeId=" + employeeId + "&size=1000");
        }
        cases.put("users_by_employee", "/users/employee/" + employeeId);
        cases.put("enums_project-statuses", "/enums/project-statuses");
        cases.put("enums_task-statuses", "/enums/task-statuses");
        cases.put("security_me", "/security/me");
        cases.put("security_authorities", "/security/authorities");
        if (!"false".equals(System.getProperty("golden.keycloak")))
        {
            cases.put("keycloak_users", "/keycloak/users");
            cases.put("keycloak_verify-users", "/keycloak/verify-users");
        }
        cases.put("actuator_health", "/actuator/health");
        cases.put("actuator_info", "/actuator/info");
        // The generated API description: any change to a URL, parameter or DTO shows up here.
        cases.put("api-docs", "/v3/api-docs");
        return cases;
    }

    /** Lowest and highest id each role can list, so allowed and forbidden rows are both covered. */
    private ObjectNode sampleIds(Map<String, String> tokens) throws Exception
    {
        ObjectNode result = json.createObjectNode();
        for (String resource : RESOURCES)
        {
            Set<Long> ids = new LinkedHashSet<>();
            // Least privileged first: the first employee/department id is then one all roles may see.
            for (String role : ROLES.reversed())
            {
                HttpResponse<byte[]> response = get("/" + resource + "?size=1000", tokens.get(role));
                if (response.statusCode() != 200)
                {
                    continue;
                }
                JsonNode rows = json.readTree(response.body());
                rows = rows.has("data") ? rows.get("data") : rows;
                rows = rows.has("content") ? rows.get("content") : rows;
                if (!rows.isEmpty())
                {
                    // Lowest and highest id, because the row order of unsorted lists can change.
                    List<Long> listed = new ArrayList<>();
                    rows.forEach(row -> listed.add(row.get("id").asLong()));
                    ids.add(Collections.min(listed));
                    ids.add(Collections.max(listed));
                }
            }
            ArrayNode array = result.putArray(resource);
            ids.forEach(array::add);
        }
        return result;
    }

    private Result measure(String path, String token, String label, List<String> problems) throws Exception
    {
        get(path, token); // warm-up, not measured
        double[] millis = new double[RUNS];
        int sql = 0;
        int keycloak = 0;
        String body = null;
        String rows = null;
        HttpResponse<byte[]> response = null;
        for (int run = 0; run < RUNS; run++)
        {
            SQL.set(0);
            KEYCLOAK.set(0);
            long start = System.nanoTime();
            response = get(path, token);
            millis[run] = (System.nanoTime() - start) / 1_000_000.0;
            sql = Math.max(sql, SQL.get());
            keycloak = Math.max(keycloak, KEYCLOAK.get());
            String current = normalise(response.body(), UNSTABLE_ORDER.contains(label.substring(label.indexOf('/') + 1)));
            String currentRows = normalise(response.body(), true);
            boolean knownUnstable = UNSTABLE_PAGE.contains(label.substring(label.indexOf('/') + 1));
            if (rows != null && !rows.equals(currentRows) && !knownUnstable)
            {
                problems.add(label + ": response is not stable between identical calls (run " + (run + 1) + ")");
                write(OUTPUT.resolve("unstable").resolve(label + "-before.json"), body);
                write(OUTPUT.resolve("unstable").resolve(label + "-after.json"), current);
            }
            else if (body != null && !body.equals(current))
            {
                // Unsorted query: PostgreSQL switched plans. The last response is still compared with the baseline in order.
                System.out.println("GOLDEN NOTE " + label + ": unsorted rows changed between identical calls");
            }
            rows = currentRows;
            body = current;
        }
        Arrays.sort(millis);
        return new Result(response.statusCode(), body, response.body().length, millis[RUNS / 2], sql, keycloak);
    }

    private String normalise(byte[] body, boolean ignoreRowOrder)
    {
        if (body.length == 0)
        {
            return "null";
        }
        JsonNode result = normalise(json.readTree(body));
        if (ignoreRowOrder && result.isArray())
        {
            result = sortedCopy(result);
        }
        else if (ignoreRowOrder && result.path("content").isArray())
        {
            ((ObjectNode) result).set("content", sortedCopy(result.get("content")));
        }
        return json.writeValueAsString(result);
    }

    /** Sorts object keys, keeps list order, masks values that change on every call. */
    private JsonNode normalise(JsonNode node)
    {
        if (node.isArray())
        {
            ArrayNode copy = json.createArrayNode();
            node.forEach(child -> copy.add(normalise(child)));
            return copy;
        }
        if (!node.isObject())
        {
            return node;
        }
        Map<String, JsonNode> sorted = new TreeMap<>();
        node.properties().forEach(property -> sorted.put(property.getKey(), normalise(property.getValue())));
        ObjectNode copy = json.createObjectNode();
        sorted.forEach((name, value) ->
        {
            if (VOLATILE_FIELDS.contains(name) && value.isValueNode())
            {
                copy.put(name, "<masked>");
            }
            else if ("servers".equals(name) && node.has("openapi"))
            {
                copy.put(name, "<masked>"); // contains the random port
            }
            else if (UNORDERED_FIELDS.contains(name) && value.isArray())
            {
                copy.set(name, sortedCopy(value));
            }
            else
            {
                copy.set(name, value);
            }
        });
        return copy;
    }

    private ArrayNode sortedCopy(JsonNode array)
    {
        List<JsonNode> items = new ArrayList<>();
        array.forEach(items::add);
        items.sort(Comparator.comparing(JsonNode::toString));
        ArrayNode copy = json.createArrayNode();
        items.forEach(copy::add);
        return copy;
    }

    private HttpResponse<byte[]> get(String path, String token) throws IOException, InterruptedException
    {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
        if (token != null)
        {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    /** One random token per role, valid only inside this JVM, with the claims the application reads. */
    private Map<String, String> logIn()
    {
        Map<String, String> tokens = new LinkedHashMap<>();
        for (String role : ROLES)
        {
            String email = USERS.get(role);
            Map<String, Object> user = jdbc.queryForMap("select keycloak_id, first_name, last_name from users where email = ?", email);
            List<String> roles = "EMPLOYEE".equals(role) ? List.of(role) : List.of(role, "EMPLOYEE");
            String token = UUID.randomUUID().toString();
            TOKENS.put(token, Jwt.withTokenValue(token)
                    .header("alg", "none")
                    .subject((String) user.get("keycloak_id"))
                    .claim("email", email)
                    .claim("given_name", user.get("first_name"))
                    .claim("family_name", user.get("last_name"))
                    .claim("resource_access", Map.of("performance-tracker", Map.of("roles", roles)))
                    .build());
            tokens.put(role, token);
        }
        return tokens;
    }

    /** Row count and last change per table, to tell data changes apart from code changes. */
    private String fingerprint()
    {
        StringBuilder result = new StringBuilder();
        for (String table : List.of("departments", "designations", "department_designations", "employees", "projects", "project_departments",
                "users", "project_kras", "project_kpas", "project_kpa_employees", "project_kpa_tasks"))
        {
            result.append(table).append(' ').append(jdbc.queryForObject(
                    "select count(*) || ' ' || coalesce(max(updated_at)::text, '-') from " + table, String.class)).append('\n');
        }
        return result.toString();
    }

    private static void write(Path file, String content) throws IOException
    {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }
}
