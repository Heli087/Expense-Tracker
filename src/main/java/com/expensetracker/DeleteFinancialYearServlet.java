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

@WebServlet("/DeleteFinancialYearServlet")
public class DeleteFinancialYearServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject json = new JSONObject();

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("userId") == null) {

            json.put("status", "error");
            json.put("message", "Session expired.");

            response.getWriter().print(json.toString());
            return;
        }

        int userId = (Integer) session.getAttribute("userId");

        String fyIdParam = request.getParameter("fyId");
        if (fyIdParam == null || fyIdParam.trim().isEmpty()) {
            json.put("status", "error");
            json.put("message", "Financial year ID is required.");
            response.getWriter().print(json.toString());
            return;
        }

        int fyId;
        try {
            fyId = Integer.parseInt(fyIdParam.trim());
        } catch (NumberFormatException e) {
            json.put("status", "error");
            json.put("message", "Invalid financial year ID format.");
            response.getWriter().print(json.toString());
            return;
        }

        try (
                Connection con = DBConnection.getConnection();
        ) {

            // Check if transactions exist
            String checkSql =
                    "SELECT COUNT(*) FROM expensetransaction " +
                    "WHERE fy_id=? AND user_id=?";

            try (PreparedStatement checkPs = con.prepareStatement(checkSql)) {
                checkPs.setInt(1, fyId);
                checkPs.setInt(2, userId);

                try (ResultSet rs = checkPs.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        json.put("status", "error");
                        json.put("message",
                                "Cannot delete. Transactions exist for this financial year.");
                        response.getWriter().print(json.toString());
                        return;
                    }
                }
            }

            // Check if this financial year was active
            boolean wasActive = false;
            String checkActiveSql = "SELECT is_active FROM financial_year WHERE fy_id=? AND user_id=?";
            try (PreparedStatement capPs = con.prepareStatement(checkActiveSql)) {
                capPs.setInt(1, fyId);
                capPs.setInt(2, userId);
                try (ResultSet ars = capPs.executeQuery()) {
                    if (ars.next()) {
                        wasActive = (ars.getInt("is_active") == 1);
                    }
                }
            }

            String deleteSql =
                    "DELETE FROM financial_year " +
                    "WHERE fy_id=? AND user_id=?";

            try (PreparedStatement deletePs = con.prepareStatement(deleteSql)) {
                deletePs.setInt(1, fyId);
                deletePs.setInt(2, userId);

                int rows = deletePs.executeUpdate();

                if (rows > 0) {
                    // If the deleted year was active, set the latest remaining year to active
                    if (wasActive) {
                        String setLatestActive =
                                "UPDATE financial_year SET is_active = 1 WHERE user_id = ? " +
                                "ORDER BY from_date DESC, fy_id DESC LIMIT 1";
                        try (PreparedStatement laps = con.prepareStatement(setLatestActive)) {
                            laps.setInt(1, userId);
                            laps.executeUpdate();
                        }
                    }

                    json.put("status", "success");
                    json.put("message",
                            "Financial year deleted successfully.");

                } else {
                    json.put("status", "error");
                    json.put("message",
                            "Financial year not found.");
                }
            }

        } catch (Exception e) {

            e.printStackTrace();

            json.put("status", "error");
            json.put("message", e.getMessage());
        }

        response.getWriter().print(json.toString());
    }
}   