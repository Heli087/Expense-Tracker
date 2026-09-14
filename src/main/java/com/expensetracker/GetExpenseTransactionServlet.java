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

@WebServlet({"/GetExpenseTransactionServlet", "/GetTransactionsServlet"})
public class GetExpenseTransactionServlet extends HttpServlet {

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        PrintWriter out = response.getWriter();

        JSONObject json = new JSONObject();
        JSONArray transactions = new JSONArray();

        /*
         * Get the existing session.
         * false means: do not create a new session
         * if the user is not logged in.
         */
        HttpSession session = request.getSession(false);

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

            String typeFilter = request.getParameter("type");
            if (typeFilter == null || typeFilter.trim().isEmpty()) {
                typeFilter = request.getParameter("transactionType");
            }

            String fyIdFilter = request.getParameter("fyId");

            StringBuilder sql = new StringBuilder(
                    "SELECT " +
                    "et.trans_id, " +
                    "et.fy_id, " +
                    "fy.fy_name, " +
                    "et.cat_id, " +
                    "c.category_name, " +
                    "et.transaction_type, " +
                    "et.amount, " +
                    "et.remark, " +
                    "et.trans_date " +
                    "FROM expenseTransaction et " +
                    "JOIN financial_year fy ON et.fy_id = fy.fy_id " +
                    "JOIN category c ON et.cat_id = c.category_id " +
                    "WHERE et.user_id = ? "
            );

            java.util.List<Object> params = new java.util.ArrayList<>();
            params.add(userId);

            if (typeFilter != null && !typeFilter.trim().isEmpty() && !"all".equalsIgnoreCase(typeFilter.trim())) {
                String cleanType = typeFilter.trim();
                if ("Credit".equalsIgnoreCase(cleanType) || "Income".equalsIgnoreCase(cleanType)) {
                    sql.append("AND et.transaction_type = 'Credit' ");
                } else if ("Debit".equalsIgnoreCase(cleanType) || "Expense".equalsIgnoreCase(cleanType)) {
                    sql.append("AND et.transaction_type = 'Debit' ");
                }
            }

            if (fyIdFilter != null && !fyIdFilter.trim().isEmpty()) {
                try {
                    int fy = Integer.parseInt(fyIdFilter.trim());
                    if (fy > 0) {
                        sql.append("AND et.fy_id = ? ");
                        params.add(fy);
                    }
                } catch (NumberFormatException ignored) {}
            }

            sql.append("ORDER BY et.trans_date DESC, et.trans_id DESC");

            try (
                Connection con = DBConnection.getConnection();
                PreparedStatement ps = con.prepareStatement(sql.toString())
            ) {

                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }

                try (ResultSet rs = ps.executeQuery()) {

                    while (rs.next()) {

                        JSONObject transaction =
                                new JSONObject();

                        transaction.put(
                                "transactionId",
                                rs.getInt("trans_id")
                        );

                        transaction.put(
                                "fyId",
                                rs.getInt("fy_id")
                        );

                        transaction.put(
                                "financialYear",
                                rs.getString("fy_name")
                        );

                        transaction.put(
                                "categoryId",
                                rs.getInt("cat_id")
                        );

                        transaction.put(
                                "categoryName",
                                rs.getString("category_name")
                        );

                        transaction.put(
                                "transactionType",
                                rs.getString("transaction_type")
                        );

                        transaction.put(
                                "amount",
                                rs.getDouble("amount")
                        );

                        transaction.put(
                                "remark",
                                rs.getString("remark")
                        );

                        transaction.put(
                                "transDate",
                                rs.getString("trans_date")
                        );

                        transactions.put(transaction);
                    }
                }
            }

            json.put("status", "success");
            json.put("transactions", transactions);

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