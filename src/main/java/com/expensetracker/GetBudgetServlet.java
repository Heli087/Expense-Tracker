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

@WebServlet("/GetBudgetServlet")
public class GetBudgetServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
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
        String monthParam = request.getParameter("month");

        int requestedFyId = -1;
        int requestedMonth = 0;

        if (fyIdParam != null && !fyIdParam.trim().isEmpty()) {
            try {
                requestedFyId = Integer.parseInt(fyIdParam.trim());
            } catch (NumberFormatException ignored) {}
        }

        if (monthParam != null && !monthParam.trim().isEmpty()) {
            try {
                requestedMonth = Integer.parseInt(monthParam.trim());
            } catch (NumberFormatException ignored) {}
        }

        try (Connection con = DBConnection.getConnection()) {

            // Get user's currency
            String currency = "INR";
            String currencySymbol = "₹";
            try (PreparedStatement uPs = con.prepareStatement("SELECT currency, currency_symbol FROM users WHERE user_id = ?")) {
                uPs.setInt(1, userId);
                try (ResultSet uRs = uPs.executeQuery()) {
                    if (uRs.next()) {
                        String c = uRs.getString("currency");
                        String s = uRs.getString("currency_symbol");
                        if (c != null && !c.trim().isEmpty()) currency = c;
                        if (s != null && !s.trim().isEmpty()) currencySymbol = s;
                    }
                }
            }

            // Find FY ID and FY Name
            int fyId = requestedFyId;
            String fyName = "-";

            if (fyId > 0) {
                try (PreparedStatement fyPs = con.prepareStatement("SELECT fy_id, fy_name FROM financial_year WHERE fy_id = ? AND user_id = ?")) {
                    fyPs.setInt(1, fyId);
                    fyPs.setInt(2, userId);
                    try (ResultSet fyRs = fyPs.executeQuery()) {
                        if (fyRs.next()) {
                            fyName = fyRs.getString("fy_name");
                        }
                    }
                }
            } else {
                // Pick active or latest financial year
                try (PreparedStatement fyPs = con.prepareStatement("SELECT fy_id, fy_name FROM financial_year WHERE user_id = ? ORDER BY is_active DESC, fy_id DESC LIMIT 1")) {
                    fyPs.setInt(1, userId);
                    try (ResultSet fyRs = fyPs.executeQuery()) {
                        if (fyRs.next()) {
                            fyId = fyRs.getInt("fy_id");
                            fyName = fyRs.getString("fy_name");
                        }
                    }
                }
            }

            double monthlyBudget = 0.0;
            if (fyId > 0) {
                // First try month-specific budget
                if (requestedMonth > 0) {
                    try (PreparedStatement bPs = con.prepareStatement("SELECT amount FROM budget WHERE user_id = ? AND fy_id = ? AND month = ?")) {
                        bPs.setInt(1, userId);
                        bPs.setInt(2, fyId);
                        bPs.setInt(3, requestedMonth);
                        try (ResultSet bRs = bPs.executeQuery()) {
                            if (bRs.next()) {
                                monthlyBudget = bRs.getDouble("amount");
                            }
                        }
                    }
                }
                // Fallback to month = 0 if no month-specific budget found
                if (monthlyBudget <= 0) {
                    try (PreparedStatement bPs = con.prepareStatement("SELECT amount FROM budget WHERE user_id = ? AND fy_id = ? AND month = 0")) {
                        bPs.setInt(1, userId);
                        bPs.setInt(2, fyId);
                        try (ResultSet bRs = bPs.executeQuery()) {
                            if (bRs.next()) {
                                monthlyBudget = bRs.getDouble("amount");
                            }
                        }
                    }
                }
            }

            // Calculate actual total spent (debit) in this FY (and month if specified)
            double actualSpent = 0.0;
            double actualIncome = 0.0;
            if (fyId > 0) {
                StringBuilder spentSql = new StringBuilder("SELECT IFNULL(SUM(amount), 0) AS total FROM expensetransaction WHERE user_id = ? AND fy_id = ? AND transaction_type = 'Debit'");
                if (requestedMonth > 0) {
                    spentSql.append(" AND MONTH(trans_date) = ?");
                }
                try (PreparedStatement spPs = con.prepareStatement(spentSql.toString())) {
                    spPs.setInt(1, userId);
                    spPs.setInt(2, fyId);
                    if (requestedMonth > 0) {
                        spPs.setInt(3, requestedMonth);
                    }
                    try (ResultSet spRs = spPs.executeQuery()) {
                        if (spRs.next()) {
                            actualSpent = spRs.getDouble("total");
                        }
                    }
                }

                // Calculate actual total income (credit) in this FY (and month if specified)
                StringBuilder incSql = new StringBuilder("SELECT IFNULL(SUM(amount), 0) AS total FROM expensetransaction WHERE user_id = ? AND fy_id = ? AND transaction_type = 'Credit'");
                if (requestedMonth > 0) {
                    incSql.append(" AND MONTH(trans_date) = ?");
                }
                try (PreparedStatement incPs = con.prepareStatement(incSql.toString())) {
                    incPs.setInt(1, userId);
                    incPs.setInt(2, fyId);
                    if (requestedMonth > 0) {
                        incPs.setInt(3, requestedMonth);
                    }
                    try (ResultSet incRs = incPs.executeQuery()) {
                        if (incRs.next()) {
                            actualIncome = incRs.getDouble("total");
                        }
                    }
                }
            }

            double netSavings = actualIncome - actualSpent;
            double budgetRemaining = monthlyBudget - actualSpent;
            double percentUsed = monthlyBudget > 0 ? ((actualSpent / monthlyBudget) * 100.0) : 0.0;

            // Load Categories and their individual spending and budgets
            JSONArray categoriesArr = new JSONArray();

            String catSql =
                "SELECT c.category_id, c.category_name, c.category_desc, " +
                "       IFNULL(cb.amount, 0) AS budget_amount, " +
                "       IFNULL(tx.total_spent, 0) AS spent_amount " +
                "FROM category c " +
                "LEFT JOIN category_budget cb ON cb.cat_id = c.category_id AND cb.user_id = ? AND cb.fy_id = ? AND cb.month = ? " +
                "LEFT JOIN (" +
                "    SELECT cat_id, SUM(amount) AS total_spent " +
                "    FROM expensetransaction " +
                "    WHERE user_id = ? AND fy_id = ? AND transaction_type = 'Debit' " +
                (requestedMonth > 0 ? "AND MONTH(trans_date) = ? " : "") +
                "    GROUP BY cat_id" +
                ") tx ON tx.cat_id = c.category_id " +
                "WHERE c.user_id = ? AND (c.category_type = 'Expense' OR c.category_type IS NULL) " +
                "ORDER BY c.category_name ASC";

            try (PreparedStatement catPs = con.prepareStatement(catSql)) {
                int pIdx = 1;
                catPs.setInt(pIdx++, userId);
                catPs.setInt(pIdx++, fyId > 0 ? fyId : 0);
                catPs.setInt(pIdx++, requestedMonth);

                catPs.setInt(pIdx++, userId);
                catPs.setInt(pIdx++, fyId > 0 ? fyId : 0);
                if (requestedMonth > 0) {
                    catPs.setInt(pIdx++, requestedMonth);
                }

                catPs.setInt(pIdx++, userId);

                try (ResultSet catRs = catPs.executeQuery()) {
                    while (catRs.next()) {
                        JSONObject cObj = new JSONObject();
                        int cId = catRs.getInt("category_id");
                        String cName = catRs.getString("category_name");
                        String cDesc = catRs.getString("category_desc");
                        double cBudget = catRs.getDouble("budget_amount");
                        double cSpent = catRs.getDouble("spent_amount");

                        // If month-specific category budget was 0, check if general (month=0) budget exists
                        if (cBudget <= 0 && requestedMonth > 0 && fyId > 0) {
                            try (PreparedStatement genPs = con.prepareStatement("SELECT amount FROM category_budget WHERE user_id = ? AND fy_id = ? AND cat_id = ? AND month = 0")) {
                                genPs.setInt(1, userId);
                                genPs.setInt(2, fyId);
                                genPs.setInt(3, cId);
                                try (ResultSet genRs = genPs.executeQuery()) {
                                    if (genRs.next()) {
                                        cBudget = genRs.getDouble("amount");
                                    }
                                }
                            }
                        }

                        double cPct = cBudget > 0 ? ((cSpent / cBudget) * 100.0) : 0.0;
                        boolean isExceeded = cBudget > 0 && (cSpent > cBudget);

                        cObj.put("categoryId", cId);
                        cObj.put("categoryName", cName != null ? cName : "");
                        cObj.put("categoryDesc", cDesc != null ? cDesc : "");
                        cObj.put("budgetAmount", cBudget);
                        cObj.put("spentAmount", cSpent);
                        cObj.put("percentUsed", Math.round(cPct));
                        cObj.put("isExceeded", isExceeded);
                        cObj.put("hasBudget", cBudget > 0);

                        categoriesArr.put(cObj);
                    }
                }
            }

            json.put("status", "success");
            json.put("fyId", fyId);
            json.put("fyName", fyName);
            json.put("month", requestedMonth);
            json.put("monthlyBudget", monthlyBudget);
            json.put("actualSpent", actualSpent);
            json.put("actualIncome", actualIncome);
            json.put("totalIncome", actualIncome);
            json.put("netSavings", netSavings);
            json.put("budgetRemaining", budgetRemaining);
            json.put("percentUsed", Math.round(percentUsed));
            json.put("currency", currency);
            json.put("currencySymbol", currencySymbol);
            json.put("categories", categoriesArr);

        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            json.put("status", "error");
            json.put("message", e.getMessage());
        }

        out.print(json.toString());
    }
}
