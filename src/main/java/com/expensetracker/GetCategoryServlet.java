package com.expensetracker;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.json.JSONArray;
import org.json.JSONObject;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/GetCategoryServlet")
public class GetCategoryServlet extends HttpServlet {

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        JSONObject json = new JSONObject();
        JSONArray categories = new JSONArray();

        // Get existing session
        HttpSession session = request.getSession(false);

        // Check if user is logged in
        if (session == null || session.getAttribute("userId") == null) {

            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

            json.put("status", "error");
            json.put("message", "User is not logged in");

            PrintWriter out = response.getWriter();
            out.print(json.toString());
            out.flush();

            return;
        }

        // Get logged-in user's ID
        int userId = (Integer) session.getAttribute("userId");

        String typeParam = request.getParameter("type");
        if (typeParam == null || typeParam.trim().isEmpty()) {
            typeParam = request.getParameter("categoryType");
        }

        try (Connection con = DBConnection.getConnection()) {
            StringBuilder sql = new StringBuilder(
                    "SELECT category_id, category_name, category_desc, category_type " +
                    "FROM category " +
                    "WHERE user_id = ? "
            );

            if (typeParam != null && !typeParam.trim().isEmpty() && !"all".equalsIgnoreCase(typeParam.trim())) {
                if ("Income".equalsIgnoreCase(typeParam.trim()) || "Credit".equalsIgnoreCase(typeParam.trim())) {
                    sql.append("AND category_type = 'Income' ");
                } else if ("Expense".equalsIgnoreCase(typeParam.trim()) || "Debit".equalsIgnoreCase(typeParam.trim())) {
                    sql.append("AND category_type = 'Expense' ");
                }
            }

            sql.append("ORDER BY updated_at DESC");

            try (PreparedStatement ps = con.prepareStatement(sql.toString())) {
                ps.setInt(1, userId);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        JSONObject category = new JSONObject();
                        int catId = rs.getInt("category_id");
                        String catName = rs.getString("category_name");
                        String catDesc = rs.getString("category_desc");
                        String catType = rs.getString("category_type");
                        if (catType == null || catType.trim().isEmpty()) {
                            catType = "Expense";
                        }

                        category.put("id", catId);
                        category.put("categoryId", catId);
                        category.put("name", catName != null ? catName : "");
                        category.put("categoryName", catName != null ? catName : "");
                        category.put("description", catDesc != null ? catDesc : "");
                        category.put("categoryDesc", catDesc != null ? catDesc : "");
                        category.put("categoryType", catType);
                        category.put("type", catType);

                        categories.put(category);
                    }
                }
            }

            json.put("status", "success");
            json.put("categories", categories);

        } catch (Exception e) {

            e.printStackTrace();

            response.setStatus(
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            );

            json.put("status", "error");
            json.put("message", e.getMessage());
        }

        PrintWriter out = response.getWriter();
        out.print(json.toString());
        out.flush();
    }

    public static void seedDefaultIncomeCategories(Connection con, int userId) {
        // No-op: Predefined categories have been permanently disabled.
    }

    public static void seedDefaultExpenseCategories(Connection con, int userId) {
        // No-op: Predefined categories have been permanently disabled.
    }

    public static void seedDefaultCategories(Connection con, int userId) {
        // No-op: Predefined categories have been permanently disabled.
    }
}