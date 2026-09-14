package com.expensetracker;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/viewTransaction")
public class ViewTransactionServlet extends HttpServlet {

    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("text/html");
        PrintWriter out = response.getWriter();

        out.println("<html><body>");
        out.println("<h2>Expense Transactions</h2>");

        try {
            Connection con = DBConnection.getConnection();
            Statement st = con.createStatement();

            ResultSet rs = st.executeQuery("SELECT * FROM expensetransaction");

            out.println("<table border='1' cellpadding='5'>");
            out.println("<tr>");
            out.println("<th>ID</th>");
            out.println("<th>FY ID</th>");
            out.println("<th>Category ID</th>");
            out.println("<th>Debit</th>");
            out.println("<th>Credit</th>");
            out.println("<th>Date</th>");
            out.println("<th>Created By</th>");
            out.println("</tr>");

            while(rs.next()) {
                out.println("<tr>");
                out.println("<td>" + rs.getInt("trans_id") + "</td>");
                out.println("<td>" + rs.getInt("fy_id") + "</td>");
                out.println("<td>" + rs.getInt("cat_id") + "</td>");
                out.println("<td>" + rs.getDouble("debit_amt") + "</td>");
                out.println("<td>" + rs.getDouble("credit_amt") + "</td>");
                out.println("<td>" + rs.getDate("trans_date") + "</td>");
                out.println("<td>" + rs.getString("created_by") + "</td>");
                out.println("</tr>");
            }

            out.println("</table>");

            con.close();

        } catch(Exception e) {
            e.printStackTrace(out);
        }

        out.println("</body></html>");
    }
}