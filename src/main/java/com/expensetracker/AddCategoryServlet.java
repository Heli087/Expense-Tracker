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

@WebServlet("/AddCategoryServlet")
public class AddCategoryServlet extends HttpServlet {

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        PrintWriter out = response.getWriter();
        JSONObject json = new JSONObject();

        // Get existing login session
        HttpSession session = request.getSession(false);

        // Check if user is logged in
        if (session == null || session.getAttribute("userId") == null) {

            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

            json.put("status", "error");
            json.put("message", "User not logged in");

            out.print(json.toString());
            out.flush();
            return;
        }

        try {

            // Get logged-in user's ID
            int userId =
                    (Integer) session.getAttribute("userId");

            String categoryName =
                    request.getParameter("categoryName");

            String categoryDesc =
                    request.getParameter("categoryDesc");

            // Validate category name
            if (categoryName == null ||
                categoryName.trim().isEmpty()) {

                json.put("status", "error");
                json.put(
                        "message",
                        "Category name is required"
                );

                out.print(json.toString());
                out.flush();
                return;
            }

            categoryName = categoryName.trim();

            if (categoryDesc != null) {
                categoryDesc = categoryDesc.trim();
            }

            String categoryType = request.getParameter("categoryType");
            if (categoryType == null || categoryType.trim().isEmpty()) {
                categoryType = request.getParameter("type");
            }
            if (categoryType != null && ("Income".equalsIgnoreCase(categoryType.trim()) || "Credit".equalsIgnoreCase(categoryType.trim()))) {
                categoryType = "Income";
            } else {
                categoryType = "Expense";
            }

            String sql =
                    "INSERT INTO category " +
                    "(user_id, category_name, category_desc, category_type) " +
                    "VALUES (?, ?, ?, ?)";

            try (
                Connection con = DBConnection.getConnection();
                PreparedStatement ps = con.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)
            ) {

                ps.setInt(1, userId);
                ps.setString(2, categoryName);
                ps.setString(3, categoryDesc);
                ps.setString(4, categoryType);

                int rows = ps.executeUpdate();

                if (rows > 0) {
                    int generatedCatId = 0;
                    try (java.sql.ResultSet generatedKeys = ps.getGeneratedKeys()) {
                        if (generatedKeys.next()) {
                            generatedCatId = generatedKeys.getInt(1);
                        }
                    }

                    json.put("status", "success");
                    json.put("categoryId", generatedCatId);
                    json.put(
                            "message",
                            categoryType + " category added successfully"
                    );

                    json.put(
                            "categoryName",
                            categoryName
                    );
                    json.put(
                            "categoryType",
                            categoryType
                    );

                } else {

                    json.put("status", "error");
                    json.put(
                            "message",
                            "Unable to add category"
                    );
                }
            }

        } catch (java.sql.SQLIntegrityConstraintViolationException e) {
            json.put("status", "error");
            json.put("message", "A category with this name and type already exists.");
        } catch (Exception e) {

            e.printStackTrace();

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            );

            json.put("status", "error");
            json.put("message", e.getMessage());
        }

        out.print(json.toString());
        out.flush();
    }
}