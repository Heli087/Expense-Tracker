package com.expensetracker;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.json.JSONObject;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/DashboardStatsServlet")
public class DashboardStatsServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject json = new JSONObject();

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("userId") == null) {

            json.put("status", "error");
            json.put("message", "User not logged in");

            response.getWriter().print(json);
            return;
        }

        int userId = (Integer) session.getAttribute("userId");

        double totalIncome = 0;
        double totalExpense = 0;
        double netSavings = 0;
        String financialYear = "-";

        int activeFyId = 0;
        String reqFyId = request.getParameter("fyId");
        if (reqFyId != null && !reqFyId.trim().isEmpty()) {
            try {
                activeFyId = Integer.parseInt(reqFyId.trim());
            } catch (NumberFormatException ignored) {}
        }

        try (Connection con = DBConnection.getConnection()) {

            //-----------------------------
            // Financial Year & Active FY ID
            //-----------------------------
            if (activeFyId > 0) {
                String fySQL = "SELECT fy_name FROM financial_year WHERE user_id=? AND fy_id=?";
                try (PreparedStatement ps3 = con.prepareStatement(fySQL)) {
                    ps3.setInt(1, userId);
                    ps3.setInt(2, activeFyId);
                    try (ResultSet rs3 = ps3.executeQuery()) {
                        if (rs3.next()) {
                            financialYear = rs3.getString("fy_name");
                        }
                    }
                }
            } else {
                String fySQL =
                        "SELECT fy_id, fy_name " +
                        "FROM financial_year " +
                        "WHERE user_id=? " +
                        "ORDER BY is_active DESC, fy_id DESC LIMIT 1";

                try (PreparedStatement ps3 = con.prepareStatement(fySQL)) {
                    ps3.setInt(1, userId);
                    try (ResultSet rs3 = ps3.executeQuery()) {
                        if (rs3.next()) {
                            activeFyId = rs3.getInt("fy_id");
                            financialYear = rs3.getString("fy_name");
                        }
                    }
                }
            }

            //-----------------------------
            // Total Income (Credit) for active FY
            //-----------------------------
            String incomeSQL;
            if (activeFyId > 0) {
                incomeSQL = "SELECT IFNULL(SUM(amount),0) total FROM expenseTransaction WHERE user_id=? AND fy_id=? AND transaction_type='Credit'";
            } else {
                incomeSQL = "SELECT IFNULL(SUM(amount),0) total FROM expenseTransaction WHERE user_id=? AND transaction_type='Credit'";
            }

            try (PreparedStatement ps1 = con.prepareStatement(incomeSQL)) {
                ps1.setInt(1, userId);
                if (activeFyId > 0) {
                    ps1.setInt(2, activeFyId);
                }
                try (ResultSet rs1 = ps1.executeQuery()) {
                    if (rs1.next()) {
                        totalIncome = rs1.getDouble("total");
                    }
                }
            }

            //-----------------------------
            // Total Expense (Debit) for active FY
            //-----------------------------
            String expenseSQL;
            if (activeFyId > 0) {
                expenseSQL = "SELECT IFNULL(SUM(amount),0) total FROM expenseTransaction WHERE user_id=? AND fy_id=? AND transaction_type='Debit'";
            } else {
                expenseSQL = "SELECT IFNULL(SUM(amount),0) total FROM expenseTransaction WHERE user_id=? AND transaction_type='Debit'";
            }

            try (PreparedStatement ps2 = con.prepareStatement(expenseSQL)) {
                ps2.setInt(1, userId);
                if (activeFyId > 0) {
                    ps2.setInt(2, activeFyId);
                }
                try (ResultSet rs2 = ps2.executeQuery()) {
                    if (rs2.next()) {
                        totalExpense = rs2.getDouble("total");
                    }
                }
            }

            //-----------------------------
            // Monthly Budget for active FY
            //-----------------------------
            double monthlyBudget = 0;
            if (activeFyId > 0) {
                String budgetSQL = "SELECT amount FROM budget WHERE user_id=? AND fy_id=? ORDER BY month DESC LIMIT 1";
                try (PreparedStatement bPs = con.prepareStatement(budgetSQL)) {
                    bPs.setInt(1, userId);
                    bPs.setInt(2, activeFyId);
                    try (ResultSet bRs = bPs.executeQuery()) {
                        if (bRs.next()) {
                            monthlyBudget = bRs.getDouble("amount");
                        }
                    }
                }
            }

            double budgetRemaining = monthlyBudget - totalExpense;
            double budgetPercentage = monthlyBudget > 0 ? ((totalExpense / monthlyBudget) * 100.0) : 0.0;

            //-----------------------------
            // User Currency
            //-----------------------------
            String currency = "INR";
            String currencySymbol = "₹";
            String userSQL = "SELECT currency, currency_symbol FROM users WHERE user_id=?";
            try (PreparedStatement uPs = con.prepareStatement(userSQL)) {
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

            netSavings = totalIncome - totalExpense;

            json.put("status","success");
            json.put("totalIncome",totalIncome);
            json.put("totalExpense",totalExpense);
            json.put("netSavings",netSavings);
            json.put("fyId", activeFyId);
            json.put("financialYear",financialYear);
            json.put("monthlyBudget", monthlyBudget);
            json.put("budgetRemaining", budgetRemaining);
            json.put("budgetPercentage", Math.round(budgetPercentage));
            json.put("currency", currency);
            json.put("currencySymbol", currencySymbol);
            json.put("fullName",session.getAttribute("fullName"));

        }

        catch(Exception e){

            e.printStackTrace();

            json.put("status","error");
            json.put("message",e.getMessage());

        }

        response.getWriter().print(json);

    }

}