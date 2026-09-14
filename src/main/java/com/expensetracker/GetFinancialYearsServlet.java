package com.expensetracker;

import java.io.IOException;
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

@WebServlet("/GetFinancialYearsServlet")
public class GetFinancialYearsServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject result = new JSONObject();
        JSONArray years = new JSONArray();

        try {
            HttpSession session = request.getSession(false);

            if (session == null || session.getAttribute("userId") == null) {
                result.put("status", "error");
                result.put("message", "Session expired or user not logged in.");
                response.getWriter().print(result.toString());
                return;
            }

            int userId = (Integer) session.getAttribute("userId");

            String sql =
                "SELECT fy.fy_id, fy.fy_name, fy.from_date, fy.to_date, fy.is_active, " +
                "       IFNULL(inc.total_inc, 0) AS total_income, " +
                "       IFNULL(exp.total_exp, 0) AS total_expense " +
                "FROM financial_year fy " +
                "LEFT JOIN (" +
                "    SELECT fy_id, SUM(amount) AS total_inc " +
                "    FROM expensetransaction " +
                "    WHERE user_id = ? AND transaction_type = 'Credit' " +
                "    GROUP BY fy_id" +
                ") inc ON inc.fy_id = fy.fy_id " +
                "LEFT JOIN (" +
                "    SELECT fy_id, SUM(amount) AS total_exp " +
                "    FROM expensetransaction " +
                "    WHERE user_id = ? AND transaction_type = 'Debit' " +
                "    GROUP BY fy_id" +
                ") exp ON exp.fy_id = fy.fy_id " +
                "WHERE fy.user_id = ? " +
                "ORDER BY fy.from_date DESC, fy.fy_id DESC";

        try (Connection con = DBConnection.getConnection()) {
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, userId);
                ps.setInt(2, userId);
                ps.setInt(3, userId);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        JSONObject obj = new JSONObject();
                        int fyId = rs.getInt("fy_id");
                        String fyName = rs.getString("fy_name");
                        String fromDate = rs.getString("from_date");
                        String toDate = rs.getString("to_date");
                        boolean isActive = (rs.getInt("is_active") == 1);

                        String periodStatus = isActive ? "Active" : "Archived";

                        double totalIncome = rs.getDouble("total_income");
                        double totalExpense = rs.getDouble("total_expense");
                        double netSavings = totalIncome - totalExpense;

                        obj.put("id", fyId);
                        obj.put("fyId", fyId);
                        obj.put("year", fyName != null ? fyName : "");
                        obj.put("fyName", fyName != null ? fyName : "");
                        obj.put("from", fromDate != null ? fromDate : "");
                        obj.put("fromDate", fromDate != null ? fromDate : "");
                        obj.put("to", toDate != null ? toDate : "");
                        obj.put("toDate", toDate != null ? toDate : "");
                        obj.put("isActive", isActive);
                        obj.put("periodStatus", periodStatus);
                        obj.put("status", periodStatus);
                        obj.put("totalIncome", totalIncome);
                        obj.put("totalExpense", totalExpense);
                        obj.put("netSavings", netSavings);

                        years.put(obj);
                    }
                }
            }
        }

            result.put("status", "success");
            result.put("years", years);

        } catch (Exception e) {
            e.printStackTrace();
            result.put("status", "error");
            result.put("message", e.getMessage());
        }

        response.getWriter().print(result.toString());
    }
}