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

@WebServlet({"/DeleteExpenseServlet", "/DeleteTransactionServlet"})
public class DeleteExpenseServlet extends HttpServlet {

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        PrintWriter out = response.getWriter();
        JSONObject json = new JSONObject();

        /*
         * Get existing login session.
         */
        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("userId") == null) {

            response.setStatus(
                    HttpServletResponse.SC_UNAUTHORIZED
            );

            json.put("status", "error");
            json.put("message", "User not logged in");

            out.print(json.toString());
            out.flush();

            return;
        }

        try {

            // Get transaction ID sent from JavaScript
            String transactionIdParameter =
                    request.getParameter("transactionId");

            if (
                transactionIdParameter == null ||
                transactionIdParameter.trim().isEmpty()
            ) {

                json.put("status", "error");
                json.put(
                        "message",
                        "Transaction ID is required"
                );

                out.print(json.toString());
                out.flush();

                return;
            }

            int transactionId =
                    Integer.parseInt(transactionIdParameter);

            // Get currently logged-in user
            int userId =
                    (Integer) session.getAttribute("userId");


            /*
             * user_id is included in WHERE condition.
             *
             * This means a user can delete only
             * their own transaction.
             */
            String sql =
                    "DELETE FROM expenseTransaction " +
                    "WHERE trans_id = ? " +
                    "AND user_id = ?";


            try (
                Connection con = DBConnection.getConnection();
                PreparedStatement ps = con.prepareStatement(sql)
            ) {

                ps.setInt(1, transactionId);
                ps.setInt(2, userId);

                int rows = ps.executeUpdate();


                if (rows > 0) {

                    json.put("status", "success");
                    json.put(
                            "message",
                            "Transaction deleted successfully"
                    );

                } else {

                    json.put("status", "error");
                    json.put(
                            "message",
                            "Transaction not found or you are not allowed to delete it"
                    );
                }
            }

        } catch (NumberFormatException e) {

            json.put("status", "error");
            json.put(
                    "message",
                    "Invalid transaction ID"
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