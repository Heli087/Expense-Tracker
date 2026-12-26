package com.expensetracker;

import java.sql.Connection;
import java.sql.DriverManager;

public class DBConnection {

    private static String env(String name) {
        String value = System.getenv(name);
        if (value == null || value.isEmpty()) {
            throw new IllegalStateException("Missing environment variable " + name);
        }
        return value;
    }

    public static Connection getConnection() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            String url = "jdbc:mysql://" + env("DB_HOST") + ":" + env("DB_PORT") + "/" + env("DB_NAME")
                    + "?sslMode=" + System.getenv().getOrDefault("DB_SSL_MODE", "VERIFY_IDENTITY");
            return DriverManager.getConnection(url, env("DB_USER"), env("DB_PASSWORD"));
        } catch (Exception e) {
            System.out.println("Database Connection Failed!");
            e.printStackTrace();
            return null;
        }
    }
}
