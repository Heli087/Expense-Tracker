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

@WebServlet("/AddYearServlet")
public class AddYearServlet extends HttpServlet {

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        PrintWriter out = response.getWriter();
        JSONObject json = new JSONObject();

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("userId") == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            json.put("status", "error");
            json.put("message", "User is not logged in");

            out.print(json.toString());
            return;
        }

        int userId = (Integer) session.getAttribute("userId");

        String year = request.getParameter("year");
        if (year == null || year.trim().isEmpty()) {
            year = request.getParameter("fyName");
        }

        if (year == null || year.trim().isEmpty()) {
            json.put("status", "error");
            json.put("message", "Financial year is required.");
            out.print(json.toString());
            return;
        }

        year = year.trim();

        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("^(\\d{4})-(\\d{4})$");
        java.util.regex.Matcher matcher = pattern.matcher(year);
        if (!matcher.matches()) {
            json.put("status", "error");
            json.put("message", "Enter valid year format");
            out.print(json.toString());
            return;
        }

        int startYear = Integer.parseInt(matcher.group(1));
        int endYear = Integer.parseInt(matcher.group(2));

        if (endYear != startYear + 1) {
            json.put("status", "error");
            json.put("message", "Enter valid year format");
            out.print(json.toString());
            return;
        }

        String reqFrom = request.getParameter("fromDate");
        String reqTo = request.getParameter("toDate");
        if (reqFrom != null && !reqFrom.trim().isEmpty() && !reqFrom.startsWith(startYear + "-04-01")) {
            json.put("status", "error");
            json.put("message", "Enter valid year format");
            out.print(json.toString());
            return;
        }
        if (reqTo != null && !reqTo.trim().isEmpty() && !reqTo.startsWith(endYear + "-03-31")) {
            json.put("status", "error");
            json.put("message", "Enter valid year format");
            out.print(json.toString());
            return;
        }

        String derivedFromDate = startYear + "-04-01 00:00:00";
        String derivedToDate = endYear + "-03-31 23:59:59";

        try (Connection con = DBConnection.getConnection()) {
            String checkDupSql = "SELECT fy_id FROM financial_year WHERE user_id = ? AND fy_name = ?";
            try (PreparedStatement checkDupPs = con.prepareStatement(checkDupSql)) {
                checkDupPs.setInt(1, userId);
                checkDupPs.setString(2, year);
                try (java.sql.ResultSet rs = checkDupPs.executeQuery()) {
                    if (rs.next()) {
                        json.put("status", "error");
                        json.put("message", "Financial Year " + year + " already exists.");
                        out.print(json.toString());
                        return;
                    }
                }
            }

            // Check existing financial years count for this user
            int existingCount = 0;
            String countSql = "SELECT COUNT(*) FROM financial_year WHERE user_id = ?";
            try (PreparedStatement countPs = con.prepareStatement(countSql)) {
                countPs.setInt(1, userId);
                try (java.sql.ResultSet crs = countPs.executeQuery()) {
                    if (crs.next()) {
                        existingCount = crs.getInt(1);
                    }
                }
            }

            // First financial year created by a user becomes that user's active Financial Year (is_active = 1).
            // Afterward, keep only one active year at a time.
            boolean makeActiveParam = "true".equalsIgnoreCase(request.getParameter("makeActive")) || "1".equals(request.getParameter("makeActive"));
            int activeFlag = 0;
            if (existingCount == 0 || makeActiveParam) {
                activeFlag = 1;
                String deactSql = "UPDATE financial_year SET is_active = 0 WHERE user_id = ?";
                try (PreparedStatement deactPs = con.prepareStatement(deactSql)) {
                    deactPs.setInt(1, userId);
                    deactPs.executeUpdate();
                }
            } else {
                int activeCount = 0;
                String activeCheckSql = "SELECT COUNT(*) FROM financial_year WHERE user_id = ? AND is_active = 1";
                try (PreparedStatement acPs = con.prepareStatement(activeCheckSql)) {
                    acPs.setInt(1, userId);
                    try (java.sql.ResultSet acRs = acPs.executeQuery()) {
                        if (acRs.next()) activeCount = acRs.getInt(1);
                    }
                }
                if (activeCount == 0) {
                    activeFlag = 1;
                }
            }

            String sql =
                "INSERT INTO financial_year " +
                "(user_id, fy_name, from_date, to_date, is_active) " +
                "VALUES (?, ?, ?, ?, ?)";

            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, userId);
                ps.setString(2, year);
                ps.setString(3, derivedFromDate);
                ps.setString(4, derivedToDate);
                ps.setInt(5, activeFlag);

                int rows = ps.executeUpdate();

                if (rows > 0) {
                    json.put("status", "success");
                    json.put("message", "Year added successfully");
                    json.put("year", year);
                    json.put("fyName", year);
                    json.put("fromDate", derivedFromDate);
                    json.put("toDate", derivedToDate);
                    json.put("isActive", activeFlag == 1);
                } else {
                    json.put("status", "error");
                    json.put("message", "Unable to add year");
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