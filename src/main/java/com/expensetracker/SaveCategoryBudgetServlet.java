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

@WebServlet("/SaveCategoryBudgetServlet")
public class SaveCategoryBudgetServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        PrintWriter out = response.getWriter();
        JSONObject json = new JSONObject();

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("userId") == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            json.put("status", "error");
            json.put("message", "User not logged in");
            out.print(json.toString());
            return;
        }

        int userId = (Integer) session.getAttribute("userId");
        String action = request.getParameter("action");
        String catIdParam = request.getParameter("catId");
        String fyIdParam = request.getParameter("fyId");
        String monthParam = request.getParameter("month");
        String amountParam = request.getParameter("amount");

        if (catIdParam == null || catIdParam.trim().isEmpty() || fyIdParam == null || fyIdParam.trim().isEmpty()) {
            json.put("status", "error");
            json.put("message", "Category ID and Financial Year ID are required");
            out.print(json.toString());
            return;
        }

        int catId;
        int fyId;
        int month = 0;

        try {
            catId = Integer.parseInt(catIdParam.trim());
            fyId = Integer.parseInt(fyIdParam.trim());
            if (monthParam != null && !monthParam.trim().isEmpty()) {
                month = Integer.parseInt(monthParam.trim());
            }
        } catch (NumberFormatException e) {
            json.put("status", "error");
            json.put("message", "Invalid category, financial year, or month ID");
            out.print(json.toString());
            return;
        }

        try (Connection con = DBConnection.getConnection()) {
            if ("delete".equalsIgnoreCase(action) || "remove".equalsIgnoreCase(action)) {
                String sql = "DELETE FROM category_budget WHERE user_id = ? AND fy_id = ? AND cat_id = ? AND month = ?";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, userId);
                    ps.setInt(2, fyId);
                    ps.setInt(3, catId);
                    ps.setInt(4, month);
                    ps.executeUpdate();
                }
                json.put("status", "success");
                json.put("message", "Category budget removed successfully");
            } else {
                if (amountParam == null || amountParam.trim().isEmpty()) {
                    json.put("status", "error");
                    json.put("message", "Budget amount is required");
                    out.print(json.toString());
                    return;
                }

                double amount;
                try {
                    amount = Double.parseDouble(amountParam.trim());
                } catch (NumberFormatException e) {
                    json.put("status", "error");
                    json.put("message", "Invalid budget amount format");
                    out.print(json.toString());
                    return;
                }

                if (amount <= 0) {
                    json.put("status", "error");
                    json.put("message", "Budget amount must be greater than zero");
                    out.print(json.toString());
                    return;
                }

                // Check if row already exists
                String checkSql = "SELECT cat_budget_id FROM category_budget WHERE user_id = ? AND fy_id = ? AND cat_id = ? AND month = ?";
                int existingId = -1;
                try (PreparedStatement checkPs = con.prepareStatement(checkSql)) {
                    checkPs.setInt(1, userId);
                    checkPs.setInt(2, fyId);
                    checkPs.setInt(3, catId);
                    checkPs.setInt(4, month);
                    try (ResultSet rs = checkPs.executeQuery()) {
                        if (rs.next()) {
                            existingId = rs.getInt("cat_budget_id");
                        }
                    }
                }

                if (existingId > 0) {
                    String updateSql = "UPDATE category_budget SET amount = ? WHERE cat_budget_id = ?";
                    try (PreparedStatement updatePs = con.prepareStatement(updateSql)) {
                        updatePs.setDouble(1, amount);
                        updatePs.setInt(2, existingId);
                        updatePs.executeUpdate();
                    }
                } else {
                    String insertSql = "INSERT INTO category_budget (user_id, fy_id, cat_id, month, amount) VALUES (?, ?, ?, ?, ?)";
                    try (PreparedStatement insertPs = con.prepareStatement(insertSql)) {
                        insertPs.setInt(1, userId);
                        insertPs.setInt(2, fyId);
                        insertPs.setInt(3, catId);
                        insertPs.setInt(4, month);
                        insertPs.setDouble(5, amount);
                        insertPs.executeUpdate();
                    }
                }

                json.put("status", "success");
                json.put("message", "Category budget saved successfully");
                json.put("catId", catId);
                json.put("amount", amount);
                json.put("fyId", fyId);
                json.put("month", month);
            }
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            json.put("status", "error");
            json.put("message", e.getMessage());
        }

        out.print(json.toString());
    }
}
