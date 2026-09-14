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

@WebServlet("/UpdateProfilePicServlet")
public class UpdateProfilePicServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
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
        String action = request.getParameter("action");
        String profilePic = request.getParameter("profilePic");

        try (Connection con = DBConnection.getConnection()) {
            if ("remove".equalsIgnoreCase(action)) {
                String sql = "UPDATE users SET profile_pic = NULL WHERE user_id = ?";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, userId);
                    int rows = ps.executeUpdate();
                    if (rows > 0) {
                        json.put("status", "success");
                        json.put("message", "Profile picture removed");
                        json.put("profilePic", "");
                    } else {
                        json.put("status", "error");
                        json.put("message", "User not found");
                    }
                }
            } else {
                if (profilePic == null || profilePic.trim().isEmpty()) {
                    json.put("status", "error");
                    json.put("message", "No image data received");
                    out.print(json.toString());
                    return;
                }

                String sql = "UPDATE users SET profile_pic = ? WHERE user_id = ?";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setString(1, profilePic);
                    ps.setInt(2, userId);
                    int rows = ps.executeUpdate();
                    if (rows > 0) {
                        json.put("status", "success");
                        json.put("message", "Profile picture updated successfully");
                        json.put("profilePic", profilePic);
                    } else {
                        json.put("status", "error");
                        json.put("message", "Could not update profile picture");
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            json.put("status", "error");
            json.put("message", e.getMessage());
        }

        out.print(json.toString());
    }
}
