package com.expensetracker;

import java.io.IOException;

import org.json.JSONObject;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/LogoutServlet")
public class LogoutServlet extends HttpServlet {

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject json = new JSONObject();

        try {

            // Get existing session only
            HttpSession session =
                    request.getSession(false);

            // If a session exists, destroy it
            if (session != null) {
                session.invalidate();
            }

            json.put("status", "success");
            json.put(
                "message",
                "Logged out successfully"
            );

        } catch (Exception e) {

            e.printStackTrace();

            json.put("status", "error");
            json.put(
                "message",
                "Unable to logout"
            );
        }

        response.getWriter().print(
            json.toString()
        );
    }
}