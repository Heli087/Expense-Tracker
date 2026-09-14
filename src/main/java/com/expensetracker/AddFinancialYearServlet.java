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

@WebServlet("/AddFinancialYearServlet")
public class AddFinancialYearServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject json = new JSONObject();

        try {

            /* -------------------------
               Check Login Session
            -------------------------- */

            HttpSession session = request.getSession(false);

            if (session == null || session.getAttribute("userId") == null) {

                json.put("status", "error");
                json.put("message", "Session expired. Please login again.");

                response.getWriter().print(json.toString());
                return;
            }

            int userId = (Integer) session.getAttribute("userId");

            /* -------------------------
               Read and Validate Financial Year
            -------------------------- */

            String fyName = request.getParameter("fyName");
            if (fyName == null || fyName.trim().isEmpty()) {
                fyName = request.getParameter("year");
            }

            if (fyName == null || fyName.trim().isEmpty()) {
                json.put("status", "error");
                json.put("message", "Financial year is required.");
                response.getWriter().print(json.toString());
                return;
            }

            fyName = fyName.trim();

            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("^(\\d{4})-(\\d{4})$");
            java.util.regex.Matcher matcher = pattern.matcher(fyName);
            if (!matcher.matches()) {
                json.put("status", "error");
                json.put("message", "Enter valid year format");
                response.getWriter().print(json.toString());
                return;
            }

            int startYear = Integer.parseInt(matcher.group(1));
            int endYear = Integer.parseInt(matcher.group(2));

            if (endYear != startYear + 1) {
                json.put("status", "error");
                json.put("message", "Enter valid year format");
                response.getWriter().print(json.toString());
                return;
            }

            String reqFrom = request.getParameter("fromDate");
            String reqTo = request.getParameter("toDate");
            if (reqFrom != null && !reqFrom.trim().isEmpty() && !reqFrom.startsWith(startYear + "-04-01")) {
                json.put("status", "error");
                json.put("message", "Enter valid year format");
                response.getWriter().print(json.toString());
                return;
            }
            if (reqTo != null && !reqTo.trim().isEmpty() && !reqTo.startsWith(endYear + "-03-31")) {
                json.put("status", "error");
                json.put("message", "Enter valid year format");
                response.getWriter().print(json.toString());
                return;
            }

            // Always derive dates on backend using Indian financial-year convention (01 Apr to 31 Mar)
            String derivedFromDate = startYear + "-04-01 00:00:00";
            String derivedToDate = endYear + "-03-31 23:59:59";

            try (Connection con = DBConnection.getConnection()) {
                // Check for duplicate financial year for this user
                String checkDupSql = "SELECT fy_id FROM financial_year WHERE user_id = ? AND fy_name = ?";
                try (PreparedStatement checkDupPs = con.prepareStatement(checkDupSql)) {
                    checkDupPs.setInt(1, userId);
                    checkDupPs.setString(2, fyName);
                    try (java.sql.ResultSet rs = checkDupPs.executeQuery()) {
                        if (rs.next()) {
                            json.put("status", "error");
                            json.put("message", "Financial Year " + fyName + " already exists.");
                            response.getWriter().print(json.toString());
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
                        "(fy_name, from_date, to_date, user_id, is_active) " +
                        "VALUES (?, ?, ?, ?, ?)";

                try (PreparedStatement ps = con.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, fyName);
                    ps.setString(2, derivedFromDate);
                    ps.setString(3, derivedToDate);
                    ps.setInt(4, userId);
                    ps.setInt(5, activeFlag);

                    int rows = ps.executeUpdate();

                    if (rows > 0) {
                        int newFyId = 0;
                        try (java.sql.ResultSet gk = ps.getGeneratedKeys()) {
                            if (gk.next()) {
                                newFyId = gk.getInt(1);
                            }
                        }

                        if (newFyId > 0) {
                            // Re-link any existing transactions for this user falling into this financial year range
                            String relinkSql = "UPDATE expenseTransaction SET fy_id = ? WHERE user_id = ? AND trans_date >= DATE(?) AND trans_date <= DATE(?)";
                            try (PreparedStatement rps = con.prepareStatement(relinkSql)) {
                                rps.setInt(1, newFyId);
                                rps.setInt(2, userId);
                                rps.setString(3, derivedFromDate);
                                rps.setString(4, derivedToDate);
                                rps.executeUpdate();
                            }
                        }

                        json.put("status", "success");
                        json.put("message", "Financial Year " + fyName + " added successfully.");
                        json.put("fyName", fyName);
                        json.put("fromDate", derivedFromDate);
                        json.put("toDate", derivedToDate);
                        json.put("isActive", activeFlag == 1);
                    } else {
                        json.put("status", "error");
                        json.put("message", "Unable to add Financial Year.");
                    }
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