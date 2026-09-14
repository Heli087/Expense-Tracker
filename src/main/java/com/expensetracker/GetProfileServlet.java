package com.expensetracker;

import java.io.IOException;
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

@WebServlet("/GetProfileServlet")
public class GetProfileServlet extends HttpServlet {

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject json = new JSONObject();

        HttpSession session = request.getSession(false);

        if (session == null) {

    json.put("status", "error");
    json.put("message", "Session is NULL");

    response.getWriter().print(json.toString());
    return;
}

if (session.getAttribute("userId") == null) {

    json.put("status", "error");
    json.put("message", "userId is NULL");

    response.getWriter().print(json.toString());
    return;
}

        int userId = (Integer) session.getAttribute("userId");

        try (Connection con = DBConnection.getConnection()) {

            String sql =
                    "SELECT username, full_name, email, mobile, currency, currency_symbol, profile_pic " +
                    "FROM users WHERE user_id=?";

            PreparedStatement ps =
                    con.prepareStatement(sql);

            ps.setInt(1, userId);

            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                String username = rs.getString("username");
                String fullName = rs.getString("full_name");
                String email = rs.getString("email");
                String mobile = rs.getString("mobile");
                String currency = rs.getString("currency");
                String currencySymbol = rs.getString("currency_symbol");
                String profilePic = rs.getString("profile_pic");

                if (username == null || username.trim().isEmpty()) {
                    if (email != null && email.contains("@")) {
                        username = email.substring(0, email.indexOf('@'));
                    } else if (fullName != null) {
                        username = fullName.toLowerCase().replaceAll("\\s+", "");
                    } else {
                        username = "user";
                    }
                }

                json.put("status", "success");
                json.put("username", username != null ? username : "");
                json.put("fullName", fullName != null ? fullName : "");
                json.put("email", email != null ? email : "");
                json.put("mobile", mobile != null ? mobile : "");
                json.put("currency", currency != null && !currency.trim().isEmpty() ? currency : "INR");
                json.put("currencySymbol", currencySymbol != null && !currencySymbol.trim().isEmpty() ? currencySymbol : "₹");
                json.put("profilePic", profilePic != null ? profilePic : "");
            } else {
                json.put("status", "error");
                json.put("message", "User not found");
            }

        } catch (Exception e) {

            e.printStackTrace();

            json.put("status", "error");
            json.put("message", e.getMessage());

        }

        response.getWriter().print(json.toString());

    }

}