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

@WebServlet("/EditFinancialYearServlet")
public class EditFinancialYearServlet extends HttpServlet {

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

        int fyId;
        try {
            fyId = Integer.parseInt(request.getParameter("fyId"));
        } catch (Exception e) {
            json.put("status", "error");
            json.put("message", "Invalid financial year ID.");
            response.getWriter().print(json.toString());
            return;
        }

        String fyName = request.getParameter("fyName");
        if (fyName == null || fyName.trim().isEmpty()) {
            String fromDateParam = request.getParameter("fromDate");
            String toDateParam = request.getParameter("toDate");
            if (fromDateParam != null && fromDateParam.length() >= 4 && toDateParam != null && toDateParam.length() >= 4) {
                fyName = fromDateParam.substring(0, 4) + "-" + toDateParam.substring(0, 4);
            }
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
            json.put("message", "Invalid financial year format. Must be consecutive years like 2026-2027.");
            response.getWriter().print(json.toString());
            return;
        }

        int startYear = Integer.parseInt(matcher.group(1));
        int endYear = Integer.parseInt(matcher.group(2));

        if (endYear != startYear + 1) {
            json.put("status", "error");
            json.put("message", "Invalid financial year. Ending year must be consecutive (startYear + 1), e.g. " + startYear + "-" + (startYear + 1) + ".");
            response.getWriter().print(json.toString());
            return;
        }

        String fromDate = startYear + "-04-01 00:00:00";
        String toDate = endYear + "-03-31 23:59:59";

        try (
            Connection con = DBConnection.getConnection()
        ) {

            // Duplicate check
            String duplicateSql =
                    "SELECT fy_id FROM financial_year " +
                    "WHERE fy_name=? AND user_id=? AND fy_id<>?";

            PreparedStatement check =
                    con.prepareStatement(duplicateSql);

            check.setString(1, fyName);
            check.setInt(2, userId);
            check.setInt(3, fyId);

            ResultSet rs = check.executeQuery();

            if (rs.next()) {

                json.put("status","error");
                json.put("message",
                        "Financial year already exists.");

                response.getWriter().print(json.toString());
                return;
            }

            String sql =
                    "UPDATE financial_year " +
                    "SET fy_name=?, from_date=?, to_date=? " +
                    "WHERE fy_id=? AND user_id=?";

            PreparedStatement ps =
                    con.prepareStatement(sql);

            ps.setString(1, fyName);
            ps.setString(2, fromDate);
            ps.setString(3, toDate);
            ps.setInt(4, fyId);
            ps.setInt(5, userId);

            int rows = ps.executeUpdate();

            if(rows>0){

                json.put("status","success");
                json.put("message",
                        "Financial year updated.");

            }else{

                json.put("status","error");
                json.put("message",
                        "Update failed.");
            }

        } catch (Exception e) {

            e.printStackTrace();

            json.put("status","error");
            json.put("message",e.getMessage());
        }

        response.getWriter().print(json.toString());

    }
}