package com.expensetracker;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.util.UUID;

import org.json.JSONObject;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * "Sign in with Google". The browser sends the ID token Google gave it, Google is asked
 * whether that token is genuine, and the matching account is signed in (or created).
 * Needs the GOOGLE_CLIENT_ID environment variable; without it the feature is off.
 */
@WebServlet("/GoogleLoginServlet")
public class GoogleLoginServlet extends HttpServlet {

    private static final String CLIENT_ID = System.getenv().getOrDefault("GOOGLE_CLIENT_ID", "").trim();

    /** Tells the login page which client ID to use (a client ID is public). */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        send(response, new JSONObject().put("clientId", CLIENT_ID));
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String credential = request.getParameter("credential");
        if (CLIENT_ID.isEmpty() || credential == null || credential.isEmpty()) {
            fail(response, "Google sign-in is not available.");
            return;
        }

        try {
            JSONObject google = verify(credential);
            if (google == null) {
                fail(response, "Google could not confirm your sign-in. Please try again.");
                return;
            }
            signIn(request, google.getString("email"), google.optString("name", ""));
            send(response, new JSONObject().put("status", "success"));
        } catch (Exception e) {
            e.printStackTrace();
            fail(response, "Google sign-in failed. Please try again.");
        }
    }

    /** Returns the token's details only if Google issued it, to this app, for a verified email. */
    private JSONObject verify(String credential) throws IOException, InterruptedException {
        HttpRequest ask = HttpRequest.newBuilder(URI.create("https://oauth2.googleapis.com/tokeninfo?id_token="
                + URLEncoder.encode(credential, StandardCharsets.UTF_8))).timeout(Duration.ofSeconds(10)).build();
        HttpResponse<String> answer = HttpClient.newHttpClient().send(ask, HttpResponse.BodyHandlers.ofString());
        if (answer.statusCode() != 200) {
            return null;
        }
        JSONObject token = new JSONObject(answer.body());
        String issuer = token.optString("iss");
        boolean genuine = CLIENT_ID.equals(token.optString("aud"))
                && (issuer.equals("accounts.google.com") || issuer.equals("https://accounts.google.com"))
                && "true".equals(token.optString("email_verified"))
                && token.optLong("exp") > System.currentTimeMillis() / 1000;
        return genuine ? token : null;
    }

    private void signIn(HttpServletRequest request, String email, String name) throws Exception {
        try (Connection con = DBConnection.getConnection()) {
            int userId = 0;
            try (PreparedStatement find = con.prepareStatement("SELECT user_id, full_name FROM users WHERE email = ?")) {
                find.setString(1, email);
                try (ResultSet rs = find.executeQuery()) {
                    if (rs.next()) {
                        userId = rs.getInt("user_id");
                        name = rs.getString("full_name");
                    }
                }
            }

            if (userId == 0) {
                String username = email.substring(0, email.indexOf('@'));
                if (name.isBlank()) {
                    name = username;
                }
                try (PreparedStatement add = con.prepareStatement(
                        "INSERT INTO users (full_name, username, email, password) VALUES (?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    add.setString(1, cut(name, 100));
                    add.setString(2, cut(username, 50));
                    add.setString(3, email);
                    // a random password nobody knows: this account is entered through Google
                    add.setString(4, PasswordUtil.hash(UUID.randomUUID().toString()));
                    add.executeUpdate();
                    try (ResultSet key = add.getGeneratedKeys()) {
                        key.next();
                        userId = key.getInt(1);
                    }
                }
            }

            HttpSession old = request.getSession(false);
            if (old != null) {
                old.invalidate();
            }
            HttpSession session = request.getSession(true);
            session.setAttribute("userId", userId);
            session.setAttribute("fullName", name);
            session.setAttribute("email", email);
            session.setMaxInactiveInterval(30 * 60);
        }
    }

    private static String cut(String text, int length) {
        return text.length() <= length ? text : text.substring(0, length);
    }

    private void fail(HttpServletResponse response, String message) throws IOException {
        send(response, new JSONObject().put("status", "error").put("message", message));
    }

    private void send(HttpServletResponse response, JSONObject json) throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().print(json.toString());
    }
}
