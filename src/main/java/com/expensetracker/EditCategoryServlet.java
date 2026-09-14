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

@WebServlet("/EditCategoryServlet")
public class EditCategoryServlet extends HttpServlet {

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
        String categoryName = request.getParameter("categoryName");
        String categoryDesc = request.getParameter("categoryDesc");
        String categoryType = request.getParameter("categoryType");
        if (categoryType == null || categoryType.trim().isEmpty()) {
            categoryType = request.getParameter("type");
        }

        boolean updateType = (categoryType != null && !categoryType.trim().isEmpty());
        String cleanType = "Expense";
        if (updateType) {
            cleanType = ("Income".equalsIgnoreCase(categoryType.trim()) || "Credit".equalsIgnoreCase(categoryType.trim())) ? "Income" : "Expense";
        }

        try (Connection con = DBConnection.getConnection()) {
            String sql;
            if (updateType) {
                sql = "UPDATE category SET category_name = ?, category_desc = ?, category_type = ? WHERE category_id = ? AND user_id = ?";
            } else {
                sql = "UPDATE category SET category_name = ?, category_desc = ? WHERE category_id = ? AND user_id = ?";
            }

            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, categoryName);
                ps.setString(2, categoryDesc);
                if (updateType) {
                    ps.setString(3, cleanType);
                    ps.setInt(4, Integer.parseInt(categoryId));
                    ps.setInt(5, userId);
                } else {
                    ps.setInt(3, Integer.parseInt(categoryId));
                    ps.setInt(4, userId);
                }

                int rows = ps.executeUpdate();

                if (rows > 0) {
                    json.put("status", "success");
                    json.put("message", "Category updated successfully");
                } else {
                    json.put("status", "error");
                    json.put("message", "Category not found");
                }
            }
        } catch (java.sql.SQLIntegrityConstraintViolationException e) {
            json.put("status", "error");
            json.put("message", "A category with this name and type already exists.");
        } catch (Exception e) {

            e.printStackTrace();

            json.put("status", "error");
            json.put("message", e.getMessage());
        }

        out.print(json.toString());
        out.flush();
    }
}