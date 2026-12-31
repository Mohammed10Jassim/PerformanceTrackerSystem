package com.pt.PerformanceTracker.organization.employee.photo;

import com.jayway.jsonpath.JsonPath;
import com.pt.PerformanceTracker.organization.department.entity.DepartmentEntity;
import com.pt.PerformanceTracker.organization.departmentDesignation.entity.DepartmentDesignationEntity;
import com.pt.PerformanceTracker.organization.designation.entity.DesignationEntity;
import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.organization.employee.service.EmployeePhotoService;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserService;
import jakarta.persistence.EntityManager;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.IntStream;

import static com.pt.PerformanceTracker.organization.employee.photo.TestImages.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Photo API over real HTTP, because upload limits and caching headers only apply in the real server.
 * Tokens are fake ("user ROLE") and Keycloak is mocked. Uses its own database, see {@link OwnTestDatabase}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "logging.level.org.springframework.security=INFO", "logging.level.org.hibernate.SQL=OFF", "spring.jpa.show-sql=false",
        "logging.level.org.hibernate.orm.jdbc.bind=TRACE", // as in the dev profile, see imageBytesAreNotLogged
        "spring.jpa.properties.hibernate.session_factory.statement_inspector=com.pt.PerformanceTracker.organization.employee.photo.EmployeePhotoTest$SqlRecorder"})
@ContextConfiguration(initializers = OwnTestDatabase.class)
@ExtendWith(OutputCaptureExtension.class)
class EmployeePhotoTest
{
    private static final int LIMIT = 2 * 1024 * 1024;

    @LocalServerPort
    private int port;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private TransactionTemplate transaction;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EmployeePhotoService photoService;
    @MockitoBean
    private JwtDecoder jwtDecoder;
    @MockitoBean
    private KeycloakUserService keycloakUserService;

    private final HttpClient http = HttpClient.newHttpClient();
    private final String tag = "T" + UUID.randomUUID().toString().substring(0, 8) + "-";
    private static long nextCode = 1;

    private DepartmentDesignationEntity own;
    private Long employee;
    private Long colleague;
    private Long manager;
    private Long stranger;

    @BeforeEach
    void setUp()
    {
        when(jwtDecoder.decode(anyString())).thenAnswer(call ->
        {
            String[] token = call.<String>getArgument(0).split("\\.");
            if (token.length != 2)
            {
                throw new BadJwtException("expired");
            }
            return Jwt.withTokenValue(call.getArgument(0)).header("alg", "none").subject(token[0])
                    .claim("resource_access", Map.of("performance-tracker", Map.of("roles", List.of(token[1])))).build();
        });

        transaction.executeWithoutResult(status ->
        {
            own = department("own");
            DepartmentDesignationEntity other = department("other");
            employee = user("employee", own);
            colleague = user("colleague", own);
            manager = user("manager", own);
            stranger = user("stranger", other);
            user("admin", other);
        });
    }

    // ----- upload, read, replace, delete -----

    @Test
    void ownPhotoFromUploadToDelete() throws Exception
    {
        assertThat(employeeJson("employee", "EMPLOYEE", "/employees/me", "$.data.hasPhoto")).isEqualTo(false);
        assertThat(employeeJson("employee", "EMPLOYEE", "/employees/me", "$.data.photoUpdatedAt")).isNull();

        HttpResponse<byte[]> uploaded = upload("employee", "EMPLOYEE", "/employees/me/photo", jpeg());
        assertThat(uploaded.statusCode()).isEqualTo(200);
        assertThat(this.<Boolean>json(uploaded, "$.success")).isTrue();
        assertThat(this.<Integer>json(uploaded, "$.data.id")).isEqualTo(employee.intValue());
        assertThat(this.<Boolean>json(uploaded, "$.data.hasPhoto")).isTrue();
        String firstChange = json(uploaded, "$.data.photoUpdatedAt");
        assertThat(LocalDateTime.parse(firstChange)).isBetween(LocalDateTime.now().minusMinutes(1), LocalDateTime.now());
        // The same value everywhere, because the frontend uses it to recognise a new photo.
        assertThat(employeeJson("employee", "EMPLOYEE", "/employees/me", "$.data.photoUpdatedAt")).isEqualTo(firstChange);
        assertThat(employeeJson("employee", "EMPLOYEE", "/employees/" + employee, "$.data.photoUpdatedAt")).isEqualTo(firstChange);
        assertThat(employeeJson("employee", "EMPLOYEE", "/employees", "$.data.content[0].photoUpdatedAt")).isEqualTo(firstChange);

        assertThat(photo("employee", "EMPLOYEE", employee).body()).isEqualTo(jpeg());

        HttpResponse<byte[]> replaced = upload("employee", "EMPLOYEE", "/employees/me/photo", png());
        assertThat(this.<String>json(replaced, "$.data.photoUpdatedAt")).isGreaterThan(firstChange);
        assertThat(photo("employee", "EMPLOYEE", employee).body()).isEqualTo(png());
        assertThat(photosOf(employee)).isEqualTo(1);

        for (int i = 0; i < 2; i++)
        {
            HttpResponse<byte[]> deleted = send("employee", "EMPLOYEE", "DELETE", "/employees/me/photo");
            assertThat(deleted.statusCode()).isEqualTo(204);
            assertThat(deleted.body()).isEmpty();
        }
        assertThat(photosOf(employee)).isZero();
        assertThat(employeeJson("employee", "EMPLOYEE", "/employees/me", "$.data.hasPhoto")).isEqualTo(false);
        assertThat(employeeJson("employee", "EMPLOYEE", "/employees/me", "$.data.photoUpdatedAt")).isNull();
        assertError(photo("employee", "EMPLOYEE", employee), 404, "EMP-007", "Employee " + employee + " has no photo.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "HR_ADMIN"})
    void adminsChangeAnyPhoto(String role) throws Exception
    {
        String url = "/employees/" + stranger + "/photo";
        HttpResponse<byte[]> uploaded = upload("admin", role, url, webp());
        assertThat(uploaded.statusCode()).isEqualTo(200);
        assertThat(this.<Integer>json(uploaded, "$.data.id")).isEqualTo(stranger.intValue());
        assertThat(this.<Boolean>json(uploaded, "$.data.hasPhoto")).isTrue();
        assertThat(photo("admin", role, stranger).body()).isEqualTo(webp());
        assertThat(upload("admin", role, url, jpeg()).statusCode()).isEqualTo(200);
        assertThat(send("admin", role, "DELETE", url).statusCode()).isEqualTo(204);
        assertThat(send("admin", role, "DELETE", url).statusCode()).isEqualTo(204);
        assertThat(photosOf(stranger)).isZero();
    }

    @Test
    void photoIsServedWithItsRealTypeAndCached() throws Exception
    {
        for (var image : Map.of("image/jpeg", jpeg(), "image/png", png(), "image/webp", webp()).entrySet())
        {
            // The type and name sent by the client don't matter.
            assertThat(send("employee", "EMPLOYEE", "PUT", "/employees/me/photo", part("file", "x.txt", "text/plain", image.getValue())).statusCode()).isEqualTo(200);

            HttpResponse<byte[]> response = send("employee", "EMPLOYEE", "GET", "/employees/" + employee + "/photo?v=2026-12-31T10%3A00%3A00");
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().allValues("Content-Type")).containsExactly(image.getKey());
            assertThat(response.headers().allValues("Cache-Control")).containsExactly("private, max-age=86400");
            assertThat(response.headers().allValues("Pragma")).isEmpty();
            assertThat(response.headers().allValues("Expires")).isEmpty();
            assertThat(response.headers().allValues("X-Content-Type-Options")).containsExactly("nosniff");
            assertThat(response.body()).isEqualTo(image.getValue());
        }
    }

    @Test
    void storedPhotoHasNoLocationAndIsUpright() throws Exception
    {
        upload("employee", "EMPLOYEE", "/employees/me/photo", jpegWithExif(6));

        byte[] stored = jdbc.queryForObject("select data from employee_photos where employee_id = ?", byte[].class, employee);
        assertThat(text(stored)).doesNotContain(SECRET, "Exif");
        assertThat(quarters(stored)).isEqualTo("BR WG");
    }

    // ----- refused files -----

    @Test
    void wrongFilesGetAMessageForTheUser() throws Exception
    {
        String url = "/employees/me/photo";
        String missing = "Choose an image file.";
        assertInvalid(send("employee", "EMPLOYEE", "PUT", url, part("other", "a.jpg", "image/jpeg", jpeg())), missing);
        assertInvalid(upload("employee", "EMPLOYEE", url, new byte[0]), missing);
        assertInvalid(sendRaw("employee.EMPLOYEE", "PUT", url, "multipart/form-data", new byte[0]), missing);

        String wrongType = "Only JPG, PNG or WebP images are allowed.";
        assertInvalid(upload("employee", "EMPLOYEE", url, ascii("just text")), wrongType);
        assertInvalid(upload("employee", "EMPLOYEE", url, Arrays.copyOf(jpeg(), 300)), wrongType);
        assertThat(photosOf(employee)).isZero();
    }

    @Test
    void twoMegabytesIsTheLimit() throws Exception
    {
        String tooLarge = "The image is larger than 2 MB.";
        for (String url : List.of("/employees/me/photo", "/employees/" + employee + "/photo"))
        {
            assertThat(upload("manager", "MANAGER", url, jpegOfSize(LIMIT)).statusCode()).isEqualTo(200);
            assertInvalid(upload("manager", "MANAGER", url, jpegOfSize(LIMIT + 1)), tooLarge);
            // Over the request limit and over Tomcat's default for reading the rest: still a 400, no lost connection.
            assertInvalid(upload("manager", "MANAGER", url, jpegOfSize(12 * 1024 * 1024)), tooLarge);
        }
        assertThat(photo("manager", "MANAGER", employee).body()).hasSize(LIMIT);
    }

    // ----- permissions -----

    @Test
    void managersChangeOnlyTheirOwnDepartment() throws Exception
    {
        for (Long id : List.of(employee, manager))
        {
            assertThat(upload("manager", "MANAGER", "/employees/" + id + "/photo", jpeg()).statusCode()).isEqualTo(200);
            assertThat(photo("manager", "MANAGER", id).statusCode()).isEqualTo(200);
            assertThat(send("manager", "MANAGER", "DELETE", "/employees/" + id + "/photo").statusCode()).isEqualTo(204);
        }
        assertThat(upload("manager", "MANAGER", "/employees/me/photo", jpeg()).statusCode()).isEqualTo(200);
        assertThat(photosOf(manager)).isEqualTo(1);

        upload("stranger", "EMPLOYEE", "/employees/me/photo", jpeg());
        String refusal = "Managers can only change photos in their own department.";
        // The permission comes first, also when the file is wrong.
        assertError(upload("manager", "MANAGER", "/employees/" + stranger + "/photo", ascii("text")), 403, "AUTH-002", refusal);
        assertError(send("manager", "MANAGER", "DELETE", "/employees/" + stranger + "/photo"), 403, "AUTH-002", refusal);
        assertThat(photo("manager", "MANAGER", stranger).statusCode()).isEqualTo(403);
        assertThat(photosOf(stranger)).isEqualTo(1);
    }

    @Test
    void employeesChangeAndSeeOnlyTheirOwn() throws Exception
    {
        upload("colleague", "EMPLOYEE", "/employees/me/photo", jpeg());

        for (Long id : List.of(employee, colleague))
        {
            assertThat(upload("employee", "EMPLOYEE", "/employees/" + id + "/photo", jpeg()).statusCode()).isEqualTo(403);
            assertThat(send("employee", "EMPLOYEE", "DELETE", "/employees/" + id + "/photo").statusCode()).isEqualTo(403);
        }
        // Exactly the same rule and answer as for the employee.
        HttpResponse<byte[]> refused = photo("employee", "EMPLOYEE", colleague);
        HttpResponse<byte[]> employeeRefused = send("employee", "EMPLOYEE", "GET", "/employees/" + colleague);
        assertThat(refused.statusCode()).isEqualTo(403).isEqualTo(employeeRefused.statusCode());
        assertThat(this.<String>json(refused, "$.message")).isEqualTo(json(employeeRefused, "$.message"));
        assertThat(photosOf(colleague)).isEqualTo(1);
    }

    @Test
    void serviceRefusesToo()
    {
        var authentication = new org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken(jwtDecoder.decode(tag + "employee.EMPLOYEE"),
                List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_EMPLOYEE")));
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(authentication);
        try
        {
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> photoService.deletePhoto(colleague))
                    .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        }
        finally
        {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }

    @Test
    void withoutAValidTokenNothingWorks() throws Exception
    {
        for (String token : Arrays.asList(null, "expired"))
        {
            for (String url : List.of("/employees/me/photo", "/employees/" + employee + "/photo"))
            {
                assertThat(sendRaw(token, "PUT", url, "multipart/form-data; boundary=b", part("file", "a.jpg", "image/jpeg", jpeg())).statusCode()).isEqualTo(401);
                assertThat(sendRaw(token, "DELETE", url, null, null).statusCode()).isEqualTo(401);
            }
            assertThat(sendRaw(token, "GET", "/employees/" + employee + "/photo", null, null).statusCode()).isEqualTo(401);
        }
    }

    @Test
    void unknownEmployeeIsNotFound() throws Exception
    {
        String url = "/employees/999999999/photo";
        for (HttpResponse<byte[]> response : List.of(send("admin", "ADMIN", "GET", url), upload("admin", "ADMIN", url, jpeg()), send("admin", "ADMIN", "DELETE", url)))
        {
            assertError(response, 404, "EMP-001", "Employee not found with id 999999999.");
        }
    }

    @Test
    void errorsAreReadableWhenTheClientAcceptsOnlyImages() throws Exception
    {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/employees/" + employee + "/photo"))
                .header("Authorization", "Bearer " + tag + "employee.EMPLOYEE").header("Accept", "image/*").build();
        assertError(http.send(request, BodyHandlers.ofByteArray()), 404, "EMP-007", "Employee " + employee + " has no photo.");
    }

    @Test
    void browsersMayUploadAndDelete() throws Exception
    {
        for (String method : List.of("PUT", "DELETE"))
        {
            HttpRequest preflight = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/employees/me/photo"))
                    .method("OPTIONS", BodyPublishers.noBody()).header("Origin", "http://localhost:3000").header("Access-Control-Request-Method", method)
                    .header("Access-Control-Request-Headers", "authorization").build();
            HttpResponse<byte[]> response = http.send(preflight, BodyHandlers.ofByteArray());
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue("Access-Control-Allow-Methods").orElse("")).contains(method);
        }
    }

    // ----- lists, life cycle, logging -----

    @Test
    void listsShowPhotosWithoutReadingThem() throws Exception
    {
        upload("employee", "EMPLOYEE", "/employees/me/photo", jpeg());
        String url = "/employees?size=1000&departmentId=" + own.getDepartment().getId();

        SqlRecorder.STATEMENTS.clear();
        List<Boolean> few = JsonPath.read(text(send("admin", "ADMIN", "GET", url).body()), "$.data.content[*].hasPhoto");
        List<String> statementsForFew = List.copyOf(SqlRecorder.STATEMENTS);
        assertThat(few).containsExactlyInAnyOrder(true, false, false);

        transaction.executeWithoutResult(status -> IntStream.range(0, 30).forEach(i -> user("extra" + i, own)));
        SqlRecorder.STATEMENTS.clear();
        List<Boolean> many = JsonPath.read(text(send("admin", "ADMIN", "GET", url).body()), "$.data.content[*].hasPhoto");
        assertThat(many).hasSize(33).containsOnlyOnce(true);
        assertThat(SqlRecorder.STATEMENTS).hasSameSizeAs(statementsForFew).noneMatch(sql -> sql.contains("employee_photos"));
    }

    @Test
    void photoSurvivesDeactivationAndOtherUpdatesButNotDeletion() throws Exception
    {
        String changed = json(upload("employee", "EMPLOYEE", "/employees/me/photo", jpeg()), "$.data.photoUpdatedAt");

        HttpResponse<byte[]> deactivated = send("admin", "ADMIN", "PATCH", "/employees/deactivate/" + employee);
        assertThat(this.<Boolean>json(deactivated, "$.data.hasPhoto")).isTrue();
        assertThat(photo("admin", "ADMIN", employee).statusCode()).isEqualTo(200);
        send("admin", "ADMIN", "PATCH", "/employees/activate/" + employee);
        sendRaw(tag + "employee.EMPLOYEE", "PATCH", "/employees/me", "application/json", ascii("{\"firstName\":\"New\"}"));
        assertThat(employeeJson("employee", "EMPLOYEE", "/employees/me", "$.data.firstName")).isEqualTo("New");
        assertThat(employeeJson("employee", "EMPLOYEE", "/employees/me", "$.data.photoUpdatedAt")).isEqualTo(changed);
        assertThat(photo("employee", "EMPLOYEE", employee).body()).isEqualTo(jpeg());

        jdbc.update("delete from users where employee_id = ?", employee);
        assertThat(send("admin", "ADMIN", "DELETE", "/employees/delete/" + employee).statusCode()).isEqualTo(204);
        assertThat(photosOf(employee)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from employee_photos p left join employees e on e.id = p.employee_id where e.id is null", Long.class)).isZero();
    }

    @Test
    void uploadsAtTheSameTimeLeaveOnePhoto() throws Exception
    {
        List<CompletableFuture<Integer>> uploads = IntStream.range(0, 8).mapToObj(i -> CompletableFuture.supplyAsync(() ->
        {
            try
            {
                return upload("employee", "EMPLOYEE", "/employees/me/photo", i % 2 == 0 ? jpeg() : png()).statusCode();
            }
            catch (Exception ex)
            {
                throw new IllegalStateException(ex);
            }
        })).toList();

        assertThat(uploads).extracting(CompletableFuture::join).containsOnly(200);
        assertThat(photosOf(employee)).isEqualTo(1);
    }

    @Test
    void imageBytesAreNotLogged(CapturedOutput output) throws Exception
    {
        upload("employee", "EMPLOYEE", "/employees/me/photo", jpeg());
        photo("employee", "EMPLOYEE", employee);

        // The parameter log is on, but shows only the size.
        assertThat(output.getAll()).contains("byte[" + jpeg().length + "]").doesNotContain("-1, -40, -1");
    }

    /** Production validates the schema at startup, so the script must create what the entities expect. */
    @Test
    void sqlScriptCreatesTheSameSchemaAsTheEntities() throws Exception
    {
        String script = Files.readString(Path.of("scripts/add-employee-photos.sql")).replace("BEGIN;", "").replace("COMMIT;", "");
        transaction.executeWithoutResult(status ->
        {
            List<String> fromEntities = photoSchema();
            jdbc.execute("drop table employee_photos; alter table employees drop column photo_updated_at");
            jdbc.execute(script);
            assertThat(photoSchema()).isEqualTo(fromEntities).hasSizeGreaterThan(10);
            jdbc.execute(script);
            assertThat(photoSchema()).isEqualTo(fromEntities);
            status.setRollbackOnly();
        });
    }

    private List<String> photoSchema()
    {
        return jdbc.queryForList("""
                select column_name || ' ' || data_type || ' ' || coalesce(character_maximum_length, datetime_precision, 0) || ' ' || is_nullable || ' ' || is_identity
                from information_schema.columns where table_name = 'employee_photos' or (table_name = 'employees' and column_name = 'photo_updated_at')
                union all
                select case contype when 'p' then 'primary key' else conname end || ' ' || pg_get_constraintdef(oid) from pg_constraint
                where conrelid = 'employee_photos'::regclass and contype <> 'n'
                order by 1""", String.class);
    }

    // ----- helpers -----

    /** Records the SQL of the application. Created by Hibernate. */
    public static class SqlRecorder implements StatementInspector
    {
        static final List<String> STATEMENTS = new CopyOnWriteArrayList<>();

        @Override
        public String inspect(String sql)
        {
            STATEMENTS.add(sql);
            return sql;
        }
    }

    /** A readable JPEG, filled up with segments (type JPG0) that the cleaner keeps. */
    private static byte[] jpegOfSize(int size) throws Exception
    {
        byte[] jpeg = jpeg();
        java.io.ByteArrayOutputStream filling = new java.io.ByteArrayOutputStream();
        int left = size - jpeg.length;
        while (left > 0)
        {
            int length = left > 60_000 ? 50_000 : left;
            filling.writeBytes(segment(0xF0, "", new byte[length - 4]));
            left -= length;
        }
        byte[] result = insert(jpeg, 2, filling.toByteArray());
        assertThat(result).hasSize(size);
        return result;
    }

    private void assertInvalid(HttpResponse<byte[]> response, String message)
    {
        assertError(response, 400, "VAL-001", message);
        assertThat(this.<String>json(response, "$.validationErrors.file")).isEqualTo(message);
    }

    private void assertError(HttpResponse<byte[]> response, int status, String errorCode, String message)
    {
        assertThat(response.statusCode()).as(text(response.body())).isEqualTo(status);
        assertThat(this.<String>json(response, "$.errorCode")).isEqualTo(errorCode);
        assertThat(this.<String>json(response, "$.message")).isEqualTo(message);
        assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("no-store").doesNotContain("86400");
    }

    private <T> T json(HttpResponse<byte[]> response, String path)
    {
        return JsonPath.read(text(response.body()), path);
    }

    private Object employeeJson(String user, String role, String url, String path) throws Exception
    {
        return json(send(user, role, "GET", url), path);
    }

    private long photosOf(Long id)
    {
        return jdbc.queryForObject("select count(*) from employee_photos where employee_id = ?", Long.class, id);
    }

    private HttpResponse<byte[]> photo(String user, String role, Long id) throws Exception
    {
        return send(user, role, "GET", "/employees/" + id + "/photo");
    }

    private HttpResponse<byte[]> upload(String user, String role, String url, byte[] file) throws Exception
    {
        return send(user, role, "PUT", url, part("file", "photo.jpg", "image/jpeg", file));
    }

    private HttpResponse<byte[]> send(String user, String role, String method, String url) throws Exception
    {
        return sendRaw(tag + user + "." + role, method, url, null, null);
    }

    private HttpResponse<byte[]> send(String user, String role, String method, String url, byte[] multipart) throws Exception
    {
        return sendRaw(tag + user + "." + role, method, url, "multipart/form-data; boundary=b", multipart);
    }

    private HttpResponse<byte[]> sendRaw(String token, String method, String url, String contentType, byte[] body) throws Exception
    {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + url))
                .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofByteArray(body));
        if (token != null)
        {
            request.header("Authorization", "Bearer " + token);
        }
        if (contentType != null)
        {
            request.header("Content-Type", contentType);
        }
        return http.send(request.build(), BodyHandlers.ofByteArray());
    }

    private static byte[] part(String name, String fileName, String contentType, byte[] content)
    {
        return concat(ascii("--b\r\nContent-Disposition: form-data; name=\"" + name + "\"; filename=\"" + fileName + "\"\r\nContent-Type: " + contentType + "\r\n\r\n"),
                content, ascii("\r\n--b--\r\n"));
    }

    private DepartmentDesignationEntity department(String name)
    {
        DepartmentEntity department = save(DepartmentEntity.builder().departmentCode(nextCode++).departmentName(tag + name).build());
        DesignationEntity designation = save(DesignationEntity.builder().designationName(tag + name).build());
        return save(DepartmentDesignationEntity.builder().department(department).designation(designation).build());
    }

    private Long user(String name, DepartmentDesignationEntity membership)
    {
        String email = tag + name + "@example.test";
        EmployeeEntity created = save(EmployeeEntity.builder().employeeCode(nextCode++).firstName(name).lastName("Test").email(email)
                .departmentDesignations(new HashSet<>(Set.of(membership))).build());
        save(UserEntity.builder().employee(created).firstName(name).keycloakId(tag + name).email(email).build());
        return created.getId();
    }

    private <T> T save(T entity)
    {
        entityManager.persist(entity);
        return entity;
    }
}
