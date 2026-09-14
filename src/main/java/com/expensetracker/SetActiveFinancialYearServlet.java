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

@WebServlet("/SetActiveFinancialYearServlet")
public class SetActiveFinancialYearServlet extends HttpServlet {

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
        String fyIdParam = request.getParameter("fyId");

        if (fyIdParam == null || fyIdParam.trim().isEmpty()) {
            json.put("status", "error");
            json.put("message", "Financial year ID is required");
            out.print(json.toString());
            return;
        }

        int fyId;
        try {
            fyId = Integer.parseInt(fyIdParam.trim());
        } catch (NumberFormatException e) {
            json.put("status", "error");
            json.put("message", "Invalid financial year ID format");
            out.print(json.toString());
            return;
        }

        try (Connection con = DBConnection.getConnection()) {
            // Verify that this financial year exists and belongs to the user
            String checkExistsSql = "SELECT fy_id FROM financial_year WHERE user_id = ? AND fy_id = ?";
            try (PreparedStatement cps = con.prepareStatement(checkExistsSql)) {
                cps.setInt(1, userId);
                cps.setInt(2, fyId);
                try (java.sql.ResultSet rs = cps.executeQuery()) {
                    if (!rs.next()) {
                        json.put("status", "error");
                        json.put("message", "Financial year not found or access denied.");
                        out.print(json.toString());
                        return;
                    }
                }
            }

            // Set all financial years for this user to inactive
            String deactivateSql = "UPDATE financial_year SET is_active = 0 WHERE user_id = ?";
            try (PreparedStatement dps = con.prepareStatement(deactivateSql)) {
                dps.setInt(1, userId);
                dps.executeUpdate();
            }

            // Set the specified financial year to active
            String activateSql = "UPDATE financial_year SET is_active = 1 WHERE user_id = ? AND fy_id = ?";
            int rows;
            try (PreparedStatement aps = con.prepareStatement(activateSql)) {
                aps.setInt(1, userId);
                aps.setInt(2, fyId);
                rows = aps.executeUpdate();
            }

            if (rows > 0) {
                json.put("status", "success");
                json.put("message", "Active financial year updated successfully");
                json.put("fyId", fyId);
            } else {
                json.put("status", "error");
                json.put("message", "Financial year not found or access denied");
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
