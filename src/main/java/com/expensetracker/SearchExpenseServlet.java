package com.expensetracker;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/searchExpense")
public class SearchExpenseServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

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

        String transIdParam = request.getParameter("trans_id");
        String keyword = request.getParameter("keyword");
        if (keyword == null || keyword.trim().isEmpty()) {
            keyword = request.getParameter("q");
        }

        String fyIdParam = request.getParameter("fyId");
        String catIdParam = request.getParameter("categoryId");
        if (catIdParam == null || catIdParam.trim().isEmpty()) {
            catIdParam = request.getParameter("catId");
        }

        String typeParam = request.getParameter("type");
        if (typeParam == null || typeParam.trim().isEmpty()) {
            typeParam = request.getParameter("transactionType");
        }

        String dateFrom = request.getParameter("dateFrom");
        String dateTo = request.getParameter("dateTo");
        String minAmountParam = request.getParameter("minAmount");
        String maxAmountParam = request.getParameter("maxAmount");

        try (Connection con = DBConnection.getConnection()) {
            StringBuilder sql = new StringBuilder(
                "SELECT et.trans_id, et.fy_id, fy.fy_name, et.cat_id, c.category_name, c.category_desc, " +
                "       et.transaction_type, et.amount, et.remark, et.trans_date " +
                "FROM expensetransaction et " +
                "JOIN financial_year fy ON et.fy_id = fy.fy_id " +
                "JOIN category c ON et.cat_id = c.category_id " +
                "WHERE et.user_id = ? "
            );

            List<Object> params = new ArrayList<>();
            params.add(userId);

            // 1. Direct transaction ID lookup if specified
            if (transIdParam != null && !transIdParam.trim().isEmpty()) {
                try {
                    int tid = Integer.parseInt(transIdParam.trim());
                    sql.append("AND et.trans_id = ? ");
                    params.add(tid);
                } catch (NumberFormatException ignored) {}
            }

            // 2. Keyword search across category name, description, and remark
            if (keyword != null && !keyword.trim().isEmpty()) {
                sql.append("AND (c.category_name LIKE ? OR c.category_desc LIKE ? OR et.remark LIKE ?) ");
                String kw = "%" + keyword.trim() + "%";
                params.add(kw);
                params.add(kw);
                params.add(kw);
            }

            // 3. Financial year filter
            if (fyIdParam != null && !fyIdParam.trim().isEmpty()) {
                try {
                    int fy = Integer.parseInt(fyIdParam.trim());
                    if (fy > 0) {
                        sql.append("AND et.fy_id = ? ");
                        params.add(fy);
                    }
                } catch (NumberFormatException ignored) {}
            }

            // 4. Category filter
            if (catIdParam != null && !catIdParam.trim().isEmpty()) {
                try {
                    int cat = Integer.parseInt(catIdParam.trim());
                    if (cat > 0) {
                        sql.append("AND et.cat_id = ? ");
                        params.add(cat);
                    }
                } catch (NumberFormatException ignored) {}
            }

            // 5. Transaction Type filter
            if (typeParam != null && !typeParam.trim().isEmpty() && !"all".equalsIgnoreCase(typeParam.trim())) {
                if ("Debit".equalsIgnoreCase(typeParam.trim()) || "Expense".equalsIgnoreCase(typeParam.trim())) {
                    sql.append("AND et.transaction_type = 'Debit' ");
                } else if ("Credit".equalsIgnoreCase(typeParam.trim()) || "Income".equalsIgnoreCase(typeParam.trim())) {
                    sql.append("AND et.transaction_type = 'Credit' ");
                }
            }

            // 6. Date range filter
            if (dateFrom != null && !dateFrom.trim().isEmpty()) {
                sql.append("AND et.trans_date >= ? ");
                params.add(dateFrom.trim());
            }

            if (dateTo != null && !dateTo.trim().isEmpty()) {
                sql.append("AND et.trans_date <= ? ");
                params.add(dateTo.trim());
            }

            // 7. Amount range filter
            if (minAmountParam != null && !minAmountParam.trim().isEmpty()) {
                try {
                    double minAmt = Double.parseDouble(minAmountParam.trim());
                    sql.append("AND et.amount >= ? ");
                    params.add(minAmt);
                } catch (NumberFormatException ignored) {}
            }

            if (maxAmountParam != null && !maxAmountParam.trim().isEmpty()) {
                try {
                    double maxAmt = Double.parseDouble(maxAmountParam.trim());
                    sql.append("AND et.amount <= ? ");
                    params.add(maxAmt);
                } catch (NumberFormatException ignored) {}
            }

            // Safe sorting based on whitelisted sort options
            String sortParam = request.getParameter("sortBy");
            if (sortParam == null || sortParam.trim().isEmpty()) {
                sortParam = request.getParameter("sort");
            }

            String orderByClause;
            if ("oldest".equalsIgnoreCase(sortParam)) {
                orderByClause = "ORDER BY et.trans_date ASC, et.trans_id ASC";
            } else if ("amount_desc".equalsIgnoreCase(sortParam) || "amount_high".equalsIgnoreCase(sortParam)) {
                orderByClause = "ORDER BY et.amount DESC, et.trans_date DESC";
            } else if ("amount_asc".equalsIgnoreCase(sortParam) || "amount_low".equalsIgnoreCase(sortParam)) {
                orderByClause = "ORDER BY et.amount ASC, et.trans_date ASC";
            } else if ("category_asc".equalsIgnoreCase(sortParam) || "category_a_z".equalsIgnoreCase(sortParam)) {
                orderByClause = "ORDER BY c.category_name ASC, et.trans_date DESC";
            } else if ("category_desc".equalsIgnoreCase(sortParam) || "category_z_a".equalsIgnoreCase(sortParam)) {
                orderByClause = "ORDER BY c.category_name DESC, et.trans_date DESC";
            } else {
                // Default: newest transactions first
                orderByClause = "ORDER BY et.trans_date DESC, et.trans_id DESC";
            }
            sql.append(orderByClause);

            JSONArray transactions = new JSONArray();

            try (PreparedStatement ps = con.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        JSONObject t = new JSONObject();
                        t.put("transactionId", rs.getInt("trans_id"));
                        t.put("transId", rs.getInt("trans_id"));
                        t.put("fyId", rs.getInt("fy_id"));
                        t.put("financialYear", rs.getString("fy_name"));
                        t.put("categoryId", rs.getInt("cat_id"));
                        t.put("categoryName", rs.getString("category_name"));
                        t.put("categoryDesc", rs.getString("category_desc"));
                        t.put("transactionType", rs.getString("transaction_type"));
                        t.put("amount", rs.getDouble("amount"));
                        t.put("remark", rs.getString("remark") != null ? rs.getString("remark") : "");
                        t.put("transDate", rs.getDate("trans_date") != null ? rs.getDate("trans_date").toString() : "");
                        transactions.put(t);
                    }
                }
            }

            json.put("status", "success");
            json.put("count", transactions.length());
            json.put("transactions", transactions);

        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            json.put("status", "error");
            json.put("message", e.getMessage());
        }

        out.print(json.toString());
    }
}