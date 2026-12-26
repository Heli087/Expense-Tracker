package com.expensetracker;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.json.JSONObject;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/RegisterServlet")
public class RegisterServlet extends HttpServlet {

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject json = new JSONObject();

        String fullName = request.getParameter("fullName");
        String email = request.getParameter("email");
        String password = request.getParameter("password");
        String mobile = request.getParameter("mobile");

        if (fullName == null || fullName.trim().isEmpty()
                || email == null || email.trim().isEmpty()
                || password == null || password.trim().isEmpty()) {

            json.put("status", "error");
            json.put("message", "Please fill all required fields.");

            response.getWriter().print(json.toString());
            return;
        }

        try (Connection con = DBConnection.getConnection()) {

            // Check whether email already exists
            String checkSql =
                    "SELECT user_id FROM users WHERE email = ?";

            try (PreparedStatement checkPs =
                         con.prepareStatement(checkSql)) {

                checkPs.setString(1, email.trim());

                try (ResultSet rs = checkPs.executeQuery()) {

                    if (rs.next()) {

                        json.put("status", "error");
                        json.put(
                            "message",
                            "An account with this email already exists."
                        );

                        response.getWriter().print(json.toString());
                        return;
                    }
                }
            }

            // Derive username from email or full name if not provided
            String username = request.getParameter("username");
            if (username == null || username.trim().isEmpty()) {
                if (email.contains("@")) {
                    username = email.trim().substring(0, email.trim().indexOf('@'));
                } else {
                    username = fullName.trim().toLowerCase().replaceAll("\\s+", "");
                }
            }

            // Insert new user
            String sql =
                    "INSERT INTO users " +
                    "(full_name, username, email, password, mobile) " +
                    "VALUES (?, ?, ?, ?, ?)";

            try (PreparedStatement ps =
                         con.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {

                ps.setString(1, fullName.trim());
                ps.setString(2, username.trim());
                ps.setString(3, email.trim());
                ps.setString(4, PasswordUtil.hash(password));

                if (mobile == null || mobile.trim().isEmpty()) {
                    ps.setNull(5, java.sql.Types.VARCHAR);
                } else {
                    ps.setString(5, mobile.trim());
                }

                int rows = ps.executeUpdate();

                if (rows > 0) {
                    json.put("status", "success");
                    json.put(
                        "message",
                        "Account created successfully."
                    );

                } else {

                    json.put("status", "error");
                    json.put(
                        "message",
                        "Unable to create account."
                    );
                }
            }

        } catch (Exception e) {

            e.printStackTrace();

            json.put("status", "error");
            json.put(
                "message",
                "Registration failed: " + e.getMessage()
            );
        }

        PrintWriter out = response.getWriter();
        out.print(json.toString());
        out.flush();
    }
}