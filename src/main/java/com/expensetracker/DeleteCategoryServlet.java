package com.expensetracker;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;

import org.json.JSONObject;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/DeleteCategoryServlet")
public class DeleteCategoryServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        PrintWriter out = response.getWriter();
        JSONObject json = new JSONObject();

        // Get existing session
        HttpSession session = request.getSession(false);

        // Check if user is logged in
        if (session == null || session.getAttribute("userId") == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

            json.put("status", "error");
            json.put("message", "Please login first");

            out.print(json.toString());
            out.flush();
            return;
        }

        int userId = (Integer) session.getAttribute("userId");

        String categoryId = request.getParameter("categoryId");

        if (categoryId == null || categoryId.trim().isEmpty()) {
            json.put("status", "error");
            json.put("message", "Category ID is required");
            out.print(json.toString());
            out.flush();
            return;
        }

        int catId;
        try {
            catId = Integer.parseInt(categoryId.trim());
        } catch (NumberFormatException e) {
            json.put("status", "error");
            json.put("message", "Invalid category ID format");
            out.print(json.toString());
            out.flush();
            return;
        }

        try (Connection con = DBConnection.getConnection()) {
            // Check whether existing transactions reference this category
            String checkTransSql = "SELECT COUNT(*) FROM expensetransaction WHERE cat_id = ? AND user_id = ?";
            try (PreparedStatement checkPs = con.prepareStatement(checkTransSql)) {
                checkPs.setInt(1, catId);
                checkPs.setInt(2, userId);
                try (java.sql.ResultSet rs = checkPs.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        json.put("status", "error");
                        json.put("message", "This category is used by existing transactions and cannot be deleted.");
                        out.print(json.toString());
                        out.flush();
                        return;
                    }
                }
            }

            // Remove any associated category budget caps first
            String deleteBudgetSql = "DELETE FROM category_budget WHERE cat_id = ? AND user_id = ?";
            try (PreparedStatement dbPs = con.prepareStatement(deleteBudgetSql)) {
                dbPs.setInt(1, catId);
                dbPs.setInt(2, userId);
                dbPs.executeUpdate();
            }

            // Permanently delete category
            String deleteSql = "DELETE FROM category WHERE category_id = ? AND user_id = ?";
            try (PreparedStatement ps = con.prepareStatement(deleteSql)) {
                ps.setInt(1, catId);
                ps.setInt(2, userId);

                int rows = ps.executeUpdate();

                if (rows > 0) {
                    json.put("status", "success");
                    json.put("message", "Category deleted successfully");
                } else {
                    json.put("status", "error");
                    json.put("message", "Category not found or already deleted");
                }
            }
        } catch (Exception e) {

            e.printStackTrace();

            json.put("status", "error");
            json.put("message", e.getMessage());
        }

        out.print(json.toString());
        out.flush();
    }
}