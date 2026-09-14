package com.expensetracker;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;

import org.json.JSONObject;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/UpdateProfileServlet")
public class UpdateProfileServlet extends HttpServlet {

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject json = new JSONObject();

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("userId") == null) {

            json.put("status", "error");
            json.put("message", "User not logged in");

            response.getWriter().print(json.toString());
            return;
        }

        int userId = (Integer) session.getAttribute("userId");

        String action = request.getParameter("action");
        String currency = request.getParameter("currency");
        String currencySymbol = request.getParameter("currencySymbol");

        // Allow direct currency update when requested
        if ("currency".equalsIgnoreCase(action) || "updateCurrency".equalsIgnoreCase(action)
                || (currency != null && !currency.trim().isEmpty() && request.getParameter("fullName") == null)) {
            if (currency == null || currency.trim().isEmpty()) {
                json.put("status", "error");
                json.put("message", "Currency code is required.");
                response.getWriter().print(json.toString());
                return;
            }
            if (currencySymbol == null || currencySymbol.trim().isEmpty()) {
                currencySymbol = "$";
            }
            try (Connection con = DBConnection.getConnection()) {
                String sql = "UPDATE users SET currency=?, currency_symbol=? WHERE user_id=?";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setString(1, currency.trim());
                    ps.setString(2, currencySymbol.trim());
                    ps.setInt(3, userId);
                    int rows = ps.executeUpdate();
                    if (rows > 0) {
                        session.setAttribute("currency", currency.trim());
                        session.setAttribute("currencySymbol", currencySymbol.trim());
                        json.put("status", "success");
                        json.put("message", "Currency preference saved successfully.");
                        json.put("currency", currency.trim());
                        json.put("currencySymbol", currencySymbol.trim());
                    } else {
                        json.put("status", "error");
                        json.put("message", "Could not update currency preference.");
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
                json.put("status", "error");
                json.put("message", e.getMessage());
            }
            response.getWriter().print(json.toString());
            return;
        }

        String username = request.getParameter("username");
        String fullName = request.getParameter("fullName");
        String email = request.getParameter("email");
        String mobile = request.getParameter("mobile");

        if (username == null || username.trim().isEmpty()
                || fullName == null || fullName.trim().isEmpty()
                || email == null || email.trim().isEmpty()) {

            json.put("status", "error");
            json.put("message", "Please fill all required fields.");

            response.getWriter().print(json.toString());
            return;
        }

        try (Connection con = DBConnection.getConnection()) {

            String sql;
            boolean hasCurrency = (currency != null && !currency.trim().isEmpty());

            if (hasCurrency) {
                sql = "UPDATE users " +
                      "SET username=?, full_name=?, email=?, mobile=?, currency=?, currency_symbol=? " +
                      "WHERE user_id=?";
            } else {
                sql = "UPDATE users " +
                      "SET username=?, full_name=?, email=?, mobile=? " +
                      "WHERE user_id=?";
            }

            PreparedStatement ps = con.prepareStatement(sql);

            ps.setString(1, username.trim());
            ps.setString(2, fullName.trim());
            ps.setString(3, email.trim());
            ps.setString(4, mobile != null ? mobile.trim() : "");

            if (hasCurrency) {
                ps.setString(5, currency.trim());
                ps.setString(6, currencySymbol != null && !currencySymbol.trim().isEmpty() ? currencySymbol.trim() : "₹");
                ps.setInt(7, userId);
            } else {
                ps.setInt(5, userId);
            }

            int rows = ps.executeUpdate();

            if (rows > 0) {

                // Update session values
                session.setAttribute("fullName", fullName.trim());
                session.setAttribute("username", username.trim());
                session.setAttribute("email", email.trim());

                json.put("status", "success");
                json.put("message", "Profile updated successfully.");
                json.put("fullName", fullName.trim());
                json.put("username", username.trim());
                json.put("email", email.trim());
                json.put("mobile", mobile != null ? mobile.trim() : "");
                if (hasCurrency) {
                    session.setAttribute("currency", currency.trim());
                    session.setAttribute("currencySymbol", currencySymbol != null && !currencySymbol.trim().isEmpty() ? currencySymbol.trim() : "₹");
                    json.put("currency", currency.trim());
                    json.put("currencySymbol", currencySymbol != null ? currencySymbol.trim() : "₹");
                }

            } else {

                json.put("status", "error");
                json.put("message", "Profile could not be updated.");

            }

        } catch (Exception e) {

            e.printStackTrace();

            json.put("status", "error");
            json.put("message", e.getMessage());
        }

        response.getWriter().print(json.toString());
    }
}