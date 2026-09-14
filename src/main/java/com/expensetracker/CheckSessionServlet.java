package com.expensetracker;

import java.io.IOException;

import org.json.JSONObject;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/CheckSessionServlet")
public class CheckSessionServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject json = new JSONObject();

        HttpSession session = request.getSession(false);

        if (session != null && session.getAttribute("userId") != null) {

            json.put("status", "success");
            json.put("userId", session.getAttribute("userId"));
            json.put("userName", session.getAttribute("userName"));
            json.put("userEmail", session.getAttribute("userEmail"));

        } else {

            json.put("status", "error");
            json.put("message", "Session expired");
        }

        response.getWriter().print(json.toString());
    }
}