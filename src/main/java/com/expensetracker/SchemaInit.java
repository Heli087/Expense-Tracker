package com.expensetracker;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

/** Creates any missing tables when the app starts. */
@WebListener
public class SchemaInit implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent event) {
        for (int attempt = 1; attempt <= 20; attempt++) {
            try (Connection con = DBConnection.getConnection()) {
                if (con != null) {
                    create(con);
                    System.out.println("Database tables are ready.");
                    return;
                }
                Thread.sleep(3000);
            } catch (Exception e) {
                throw new IllegalStateException("Could not create the database tables", e);
            }
        }
        throw new IllegalStateException("Database not reachable");
    }

    private void create(Connection con) throws Exception {
        try (InputStream in = SchemaInit.class.getResourceAsStream("/schema.sql");
             Statement st = con.createStatement()) {
            String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?m)^--.*$", "");
            for (String statement : sql.split(";")) {
                if (!statement.isBlank()) {
                    st.execute(statement);
                }
            }
        }
    }
}
