package com.expensetracker;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

@WebServlet("/updateExpense")
public class UpdateExpenseServlet extends HttpServlet {

    protected void doPost(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        int transId = Integer.parseInt(request.getParameter("trans_id"));
        int fyId = Integer.parseInt(request.getParameter("fy_id"));
        int catId = Integer.parseInt(request.getParameter("cat_id"));
        double debit = Double.parseDouble(request.getParameter("debit_amt"));
        double credit = Double.parseDouble(request.getParameter("credit_amt"));
        String date = request.getParameter("trans_date");
        String createdBy = request.getParameter("created_by");

        response.setContentType("text/html");
        PrintWriter out = response.getWriter();

        try {

            Connection con = DBConnection.getConnection();

            String sql = "UPDATE expensetransaction SET fy_id=?, cat_id=?, debit_amt=?, credit_amt=?, trans_date=?, created_by=? WHERE trans_id=?";

            PreparedStatement ps = con.prepareStatement(sql);

            ps.setInt(1, fyId);
            ps.setInt(2, catId);
            ps.setDouble(3, debit);
            ps.setDouble(4, credit);
            ps.setString(5, date);
            ps.setString(6, createdBy);
            ps.setInt(7, transId);

            int row = ps.executeUpdate();

            if (row > 0) {
                out.println("<h2>Transaction Updated Successfully!</h2>");
                out.println("<a href='viewTransaction'>View Transactions</a>");
            } else {
                out.println("<h2>Transaction Not Found!</h2>");
            }

            con.close();

        } catch (Exception e) {
            e.printStackTrace(out);
        }
    }
}