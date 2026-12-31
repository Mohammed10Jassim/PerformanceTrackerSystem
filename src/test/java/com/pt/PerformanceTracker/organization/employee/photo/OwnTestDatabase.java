package com.pt.PerformanceTracker.organization.employee.photo;

import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.ContextClosedEvent;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Runs a test against its own empty database on the configured PostgreSQL server, never against
 * the dev data. The database is created before the test and dropped after it.
 */
class OwnTestDatabase implements ApplicationContextInitializer<ConfigurableApplicationContext>
{
    private static final String NAME = "performance_tracker_photo_test";

    @Override
    public void initialize(ConfigurableApplicationContext context)
    {
        String url = context.getEnvironment().getRequiredProperty("spring.datasource.url");
        String server = url.substring(0, url.lastIndexOf('/') + 1);
        String username = context.getEnvironment().getProperty("spring.datasource.username");
        String password = context.getEnvironment().getProperty("spring.datasource.password");

        String drop = "drop database if exists " + NAME + " with (force)";
        execute(server, username, password, drop, "create database " + NAME);
        context.addApplicationListener(event ->
        {
            if (event instanceof ContextClosedEvent)
            {
                execute(server, username, password, drop);
            }
        });

        TestPropertyValues.of("spring.datasource.url=" + server + NAME, "spring.jpa.hibernate.ddl-auto=create").applyTo(context);
    }

    private static void execute(String server, String username, String password, String... commands)
    {
        try (Connection connection = DriverManager.getConnection(server + "postgres", username, password); Statement statement = connection.createStatement())
        {
            for (String command : commands)
            {
                statement.execute(command);
            }
        }
        catch (SQLException ex)
        {
            throw new IllegalStateException("Could not prepare the test database", ex);
        }
    }
}
