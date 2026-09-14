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

@WebServlet("/DeleteYearServlet")
public class DeleteYearServlet extends HttpServlet {

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        PrintWriter out = response.getWriter();
        JSONObject json = new JSONObject();

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("userId") == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

            json.put("status", "error");
            json.put("message", "User is not logged in");

            out.print(json.toString());
            return;
        }

        int userId = (Integer) session.getAttribute("userId");

        try {

            int id = Integer.parseInt(request.getParameter("id"));

            String sql =
                "DELETE FROM financial_year " +
                "WHERE fy_id = ? AND user_id = ?";

            try (
                Connection con = DBConnection.getConnection();
                PreparedStatement ps = con.prepareStatement(sql)
            ) {

                ps.setInt(1, id);
                ps.setInt(2, userId);

                int rows = ps.executeUpdate();

                if (rows > 0) {
                    json.put("status", "success");
                    json.put("message", "Year deleted successfully");
                } else {
                    json.put("status", "error");
                    json.put("message", "Year not found");
                }
            }

        } catch (Exception e) {
            e.printStackTrace();

            json.put("status", "error");
            json.put("message", e.getMessage());
        }

        out.print(json.toString());
        out.flush();
    }
}