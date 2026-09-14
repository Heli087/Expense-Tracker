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

@WebServlet({"/AddExpenseServlet", "/AddTransactionServlet", "/AddIncomeServlet"})
public class AddExpenseServlet extends HttpServlet {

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

        // Check whether user is logged in
        if (session == null || session.getAttribute("userId") == null) {

            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

            json.put("status", "error");
            json.put("message", "User not logged in");

            out.print(json.toString());
            out.flush();

            return;
        }

        try {

            // Get logged-in user's ID from session
            int userId = (Integer) session.getAttribute("userId");

            int fyId = 0;
            String fyIdStr = request.getParameter("fyId");
            if (fyIdStr != null && !fyIdStr.trim().isEmpty()) {
                try {
                    fyId = Integer.parseInt(fyIdStr.trim());
                } catch (NumberFormatException ignored) {}
            }

            int categoryId = Integer.parseInt(
                    request.getParameter("categoryId")
            );

            double amount = Double.parseDouble(
                    request.getParameter("amount")
            );

            String remark =
                    request.getParameter("remark");

            String transactionDate =
                    request.getParameter("transDate");

            // Transaction Type: 'Credit' for Income, 'Debit' for Expense (default: Debit)
            String typeParam = request.getParameter("transactionType");
            if (typeParam == null || typeParam.trim().isEmpty()) {
                typeParam = request.getParameter("type");
            }
            String transactionType = "Debit";
            if (typeParam != null) {
                String cleanType = typeParam.trim();
                if ("Credit".equalsIgnoreCase(cleanType) || "Income".equalsIgnoreCase(cleanType)) {
                    transactionType = "Credit";
                }
            }

            // Also check request path for AddIncomeServlet
            String uri = request.getRequestURI();
            if (uri != null && uri.contains("AddIncomeServlet")) {
                transactionType = "Credit";
            }

            // Basic validation
            if (amount <= 0) {

                json.put("status", "error");
                json.put(
                        "message",
                        "Amount must be greater than 0"
                );

                out.print(json.toString());
                out.flush();

                return;
            }

            if (transactionDate == null || transactionDate.trim().isEmpty()) {
                json.put("status", "error");
                json.put("message", "Transaction date is required.");
                out.print(json.toString());
                out.flush();
                return;
            }
            transactionDate = transactionDate.trim();

            try (Connection con = DBConnection.getConnection()) {

                // Match financial year by transaction date for this user
                int matchedFyId = 0;
                String fySql = "SELECT fy_id FROM financial_year WHERE user_id = ? AND ? >= DATE(from_date) AND ? <= DATE(to_date) ORDER BY is_active DESC, fy_id DESC LIMIT 1";
                try (PreparedStatement fyPs = con.prepareStatement(fySql)) {
                    fyPs.setInt(1, userId);
                    fyPs.setString(2, transactionDate);
                    fyPs.setString(3, transactionDate);
                    try (java.sql.ResultSet fyRs = fyPs.executeQuery()) {
                        if (fyRs.next()) {
                            matchedFyId = fyRs.getInt("fy_id");
                        }
                    }
                }

                if (matchedFyId > 0) {
                    fyId = matchedFyId;
                } else {
                    int totalFys = 0;
                    try (PreparedStatement countPs = con.prepareStatement("SELECT COUNT(*) FROM financial_year WHERE user_id = ?")) {
                        countPs.setInt(1, userId);
                        try (java.sql.ResultSet crs = countPs.executeQuery()) {
                            if (crs.next()) totalFys = crs.getInt(1);
                        }
                    }
                    json.put("status", "error");
                    if (totalFys == 0) {
                        json.put("message", "No Financial Year configured. Please create a Financial Year before adding transactions.");
                    } else {
                        json.put("message", "No Financial Year configured for the selected date (" + transactionDate + "). Please create this Financial Year in Financial Years page first.");
                    }
                    out.print(json.toString());
                    out.flush();
                    return;
                }

                // Verify category belongs to this user
                String catCheckSql = "SELECT category_id FROM category WHERE category_id = ? AND user_id = ?";
                try (PreparedStatement catPs = con.prepareStatement(catCheckSql)) {
                    catPs.setInt(1, categoryId);
                    catPs.setInt(2, userId);
                    try (java.sql.ResultSet catRs = catPs.executeQuery()) {
                        if (!catRs.next()) {
                            json.put("status", "error");
                            json.put("message", "Selected category is invalid or does not belong to you.");
                            out.print(json.toString());
                            out.flush();
                            return;
                        }
                    }
                }

                String sql =
                        "INSERT INTO expenseTransaction " +
                        "(fy_id, cat_id, transaction_type, " +
                        "amount, remark, trans_date, user_id) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?)";

                try (PreparedStatement ps = con.prepareStatement(sql)) {

                ps.setInt(1, fyId);
                ps.setInt(2, categoryId);
                ps.setString(3, transactionType);
                ps.setDouble(4, amount);
                ps.setString(5, remark);
                ps.setString(6, transactionDate);
                ps.setInt(7, userId);

                int rows = ps.executeUpdate();

                if (rows > 0) {
                    boolean isCredit = "Credit".equals(transactionType);
                    json.put("status", "success");
                    json.put(
                            "message",
                            isCredit ? "Income recorded successfully" : "Expense added successfully"
                    );
                    json.put("transactionType", transactionType);

                } else {

                    json.put("status", "error");
                    json.put(
                            "message",
                            "Unable to save transaction"
                    );
                }
            }
        }

        } catch (NumberFormatException e) {

            json.put("status", "error");
            json.put(
                    "message",
                    "Invalid financial year, category, or amount"
            );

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