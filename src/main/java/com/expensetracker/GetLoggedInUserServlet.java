package com.expensetracker;

import java.io.IOException;
import java.io.PrintWriter;

import org.json.JSONObject;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/GetLoggedInUserServlet")
public class GetLoggedInUserServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        PrintWriter out = response.getWriter();

        JSONObject obj = new JSONObject();

        HttpSession session = request.getSession(false);

        if (session == null) {

            obj.put("status", "error");
            obj.put("message", "No active session.");

            out.print(obj);
            return;
        }

        Integer userId = (Integer) session.getAttribute("userId");
        String fullName = (String) session.getAttribute("fullName");
        String email = (String) session.getAttribute("email");

        if (userId == null) {
            obj.put("status", "error");
            obj.put("message", "User not logged in.");
            out.print(obj);
            return;
        }

        String currency = "INR";
        String currencySymbol = "₹";
        String profilePic = "";

        try (java.sql.Connection con = DBConnection.getConnection()) {
            String sql = "SELECT full_name, email, currency, currency_symbol, profile_pic FROM users WHERE user_id = ?";
            try (java.sql.PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, userId);
                try (java.sql.ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String dbName = rs.getString("full_name");
                        if (dbName != null && !dbName.trim().isEmpty()) {
                            fullName = dbName;
                            session.setAttribute("fullName", fullName);
                        }
                        String dbEmail = rs.getString("email");
                        if (dbEmail != null && !dbEmail.trim().isEmpty()) {
                            email = dbEmail;
                            session.setAttribute("email", email);
                        }
                        String dbCur = rs.getString("currency");
                        if (dbCur != null && !dbCur.trim().isEmpty()) {
                            currency = dbCur;
                        }
                        String dbSym = rs.getString("currency_symbol");
                        if (dbSym != null && !dbSym.trim().isEmpty()) {
                            currencySymbol = dbSym;
                        }
                        String dbPic = rs.getString("profile_pic");
                        if (dbPic != null) {
                            profilePic = dbPic;
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        obj.put("status", "success");
        obj.put("userId", userId);
        obj.put("fullName", fullName != null ? fullName : "User");
        obj.put("email", email != null ? email : "");
        obj.put("currency", currency);
        obj.put("currencySymbol", currencySymbol);
        obj.put("profilePic", profilePic);

        out.print(obj);
    }
}