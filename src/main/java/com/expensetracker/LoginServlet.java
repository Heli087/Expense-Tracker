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
import jakarta.servlet.http.HttpSession;

@WebServlet("/LoginServlet")
public class LoginServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject json = new JSONObject();

        String email = request.getParameter("email");
        String password = request.getParameter("password");

        if (email == null || email.trim().isEmpty()
                || password == null || password.trim().isEmpty()) {

            json.put("status", "error");
            json.put("message", "Please enter Email and Password.");

            response.getWriter().print(json.toString());
            return;
        }

        try (Connection con = DBConnection.getConnection()) {

            String sql =
                "SELECT user_id, full_name, email, password " +
                "FROM users " +
                "WHERE email = ?";

            PreparedStatement ps = con.prepareStatement(sql);

            ps.setString(1, email.trim());
            

            ResultSet rs = ps.executeQuery();

            if (rs.next() && PasswordUtil.matches(password, rs.getString("password"))) {

                // Create Session
                HttpSession session = request.getSession(true);

                session.setAttribute(
                        "userId",
                        rs.getInt("user_id"));

                session.setAttribute(
                        "fullName",
                        rs.getString("full_name"));

                session.setAttribute(
                        "email",
                        rs.getString("email"));

                session.setMaxInactiveInterval(30 * 60);

                json.put("status", "success");
                json.put("message", "Login Successful");

            } else {

                json.put("status", "error");
                json.put("message",
                        "Invalid Email or Password.");
            }

        } catch (Exception e) {

            e.printStackTrace();

            json.put("status", "error");
            json.put("message",
                    "Server Error : " + e.getMessage());
        }

        PrintWriter out = response.getWriter();
        out.print(json.toString());
        out.flush();
    }
}