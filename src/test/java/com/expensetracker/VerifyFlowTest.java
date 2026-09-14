package com.expensetracker;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class VerifyFlowTest {

    static class MockSession implements InvocationHandler {
        private final Map<String, Object> attributes = new HashMap<>();

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if (name.equals("getAttribute")) {
                return attributes.get((String) args[0]);
            } else if (name.equals("setAttribute")) {
                attributes.put((String) args[0], args[1]);
                return null;
            } else if (name.equals("removeAttribute")) {
                attributes.remove((String) args[0]);
                return null;
            } else if (name.equals("setMaxInactiveInterval")) {
                return null;
            }
            return null;
        }
    }

    static class MockReq implements InvocationHandler {
        private final Map<String, String> params;
        private final HttpSession session;
        private final String uri;

        MockReq(Map<String, String> params, HttpSession session, String uri) {
            this.params = params != null ? params : new HashMap<>();
            this.session = session;
            this.uri = uri != null ? uri : "";
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if (name.equals("getParameter")) {
                return params.get((String) args[0]);
            } else if (name.equals("getSession")) {
                return session;
            } else if (name.equals("getRequestURI")) {
                return uri;
            } else if (name.equals("setCharacterEncoding")) {
                return null;
            }
            return null;
        }
    }

    static class MockResp implements InvocationHandler {
        private final StringWriter sw = new StringWriter();
        private final PrintWriter pw = new PrintWriter(sw);

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if (name.equals("getWriter")) {
                return pw;
            } else if (name.equals("setContentType") || name.equals("setCharacterEncoding") || name.equals("setStatus")) {
                return null;
            }
            return null;
        }

        public String getOutput() {
            pw.flush();
            return sw.toString();
        }
    }

    public static HttpServletRequest createRequest(Map<String, String> params, HttpSession session, String uri) {
        return (HttpServletRequest) Proxy.newProxyInstance(
                HttpServletRequest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                new MockReq(params, session, uri)
        );
    }

    public static MockResp createResponseProxy(HttpServletResponse[] holder) {
        MockResp handler = new MockResp();
        holder[0] = (HttpServletResponse) Proxy.newProxyInstance(
                HttpServletResponse.class.getClassLoader(),
                new Class<?>[]{HttpServletResponse.class},
                handler
        );
        return handler;
    }

    public static HttpSession createSession() {
        return (HttpSession) Proxy.newProxyInstance(
                HttpSession.class.getClassLoader(),
                new Class<?>[]{HttpSession.class},
                new MockSession()
        );
    }

    public static void main(String[] args) throws Exception {
        System.out.println("========== STARTING VERIFICATION TEST ==========");
        long timestamp = System.currentTimeMillis();

        // 1. Register completely new User A
        String userAEmail = "user_a_" + timestamp + "@test.com";
        String userAPass = "TestPass123!";
        String userAName = "User Alpha " + timestamp;

        Map<String, String> regParamsA = new HashMap<>();
        regParamsA.put("fullName", userAName);
        regParamsA.put("username", "usera" + timestamp);
        regParamsA.put("email", userAEmail);
        regParamsA.put("password", userAPass);

        HttpServletResponse[] respA = new HttpServletResponse[1];
        MockResp mRespA = createResponseProxy(respA);
        RegisterServlet regServlet = new RegisterServlet();
        regServlet.doPost(createRequest(regParamsA, null, "/RegisterServlet"), respA[0]);

        JSONObject regResA = new JSONObject(mRespA.getOutput());
        System.out.println("1. User A registration response: " + regResA);
        if (!"success".equals(regResA.optString("status"))) {
            throw new RuntimeException("User A registration failed: " + regResA);
        }

        // 2. Login User A
        HttpSession sessionA = createSession();
        Map<String, String> loginParamsA = new HashMap<>();
        loginParamsA.put("email", userAEmail);
        loginParamsA.put("password", userAPass);

        HttpServletResponse[] loginRespA = new HttpServletResponse[1];
        MockResp mLoginRespA = createResponseProxy(loginRespA);
        LoginServlet loginServlet = new LoginServlet();
        loginServlet.doPost(createRequest(loginParamsA, sessionA, "/LoginServlet"), loginRespA[0]);

        JSONObject loginResA = new JSONObject(mLoginRespA.getOutput());
        System.out.println("2. User A login response: " + loginResA);
        if (!"success".equals(loginResA.optString("status"))) {
            throw new RuntimeException("User A login failed");
        }
        int userAId = (Integer) sessionA.getAttribute("userId");
        System.out.println("   User A ID: " + userAId);

        // 3. Confirm database has ZERO Financial Years for User A
        try (Connection con = DBConnection.getConnection()) {
            PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM financial_year WHERE user_id = ?");
            ps.setInt(1, userAId);
            ResultSet rs = ps.executeQuery();
            rs.next();
            int fyCount = rs.getInt(1);
            System.out.println("3. DB check for User A financial years count: " + fyCount);
            if (fyCount != 0) {
                throw new RuntimeException("FAILURE: User A has " + fyCount + " financial years in DB after registration! Expected 0.");
            }
        }

        // 4. Confirm GetYearsServlet returns ZERO years and does NOT show 2026-2027 automatically
        HttpServletResponse[] gyRespA = new HttpServletResponse[1];
        MockResp mGyRespA = createResponseProxy(gyRespA);
        GetYearsServlet gyServlet = new GetYearsServlet();
        gyServlet.doGet(createRequest(new HashMap<>(), sessionA, "/GetYearsServlet"), gyRespA[0]);

        JSONObject gyResA = new JSONObject(mGyRespA.getOutput());
        System.out.println("4. GetYearsServlet response for User A: " + gyResA);
        JSONArray yearsA = gyResA.getJSONArray("years");
        if (yearsA.length() != 0) {
            throw new RuntimeException("FAILURE: GetYearsServlet returned " + yearsA.length() + " years for new user!");
        }
        System.out.println("   Confirmed: Application returns 0 financial years. No default year auto-created!");

        // 5. Confirm DashboardStatsServlet handles 0 financial years
        HttpServletResponse[] dsRespA = new HttpServletResponse[1];
        MockResp mDsRespA = createResponseProxy(dsRespA);
        DashboardStatsServlet dsServlet = new DashboardStatsServlet();
        dsServlet.doGet(createRequest(new HashMap<>(), sessionA, "/DashboardStatsServlet"), dsRespA[0]);
        JSONObject dsResA = new JSONObject(mDsRespA.getOutput());
        System.out.println("5. DashboardStatsServlet for User A with 0 FY: " + dsResA);
        if (dsResA.getInt("fyId") != 0 || !"-".equals(dsResA.getString("financialYear"))) {
            throw new RuntimeException("FAILURE: Dashboard assumed a financial year when 0 exist!");
        }

        // 6. Confirm AddExpenseServlet blocks adding transaction when no FY exists
        HttpServletResponse[] expRespA = new HttpServletResponse[1];
        MockResp mExpRespA = createResponseProxy(expRespA);
        Map<String, String> expParams = new HashMap<>();
        expParams.put("fyId", "0");
        expParams.put("categoryId", "1");
        expParams.put("amount", "100.00");
        expParams.put("transDate", "2026-09-06");
        expParams.put("transactionType", "Debit");
        AddExpenseServlet expServlet = new AddExpenseServlet();
        expServlet.doPost(createRequest(expParams, sessionA, "/AddExpenseServlet"), expRespA[0]);
        JSONObject expResA = new JSONObject(mExpRespA.getOutput());
        System.out.println("6. Transaction attempt with 0 FY response: " + expResA);
        if (!"error".equals(expResA.optString("status"))) {
            throw new RuntimeException("FAILURE: Transaction was allowed without a valid Financial Year!");
        }

        // 7. User explicitly creates first Financial Year (2026-2027)
        Map<String, String> addFyParams = new HashMap<>();
        addFyParams.put("fyName", "2026-2027");

        HttpServletResponse[] addFyRespA = new HttpServletResponse[1];
        MockResp mAddFyRespA = createResponseProxy(addFyRespA);
        AddFinancialYearServlet addFyServlet = new AddFinancialYearServlet();
        addFyServlet.doPost(createRequest(addFyParams, sessionA, "/AddFinancialYearServlet"), addFyRespA[0]);

        JSONObject addFyResA = new JSONObject(mAddFyRespA.getOutput());
        System.out.println("7. AddFinancialYearServlet response: " + addFyResA);
        if (!"success".equals(addFyResA.optString("status"))) {
            throw new RuntimeException("FAILURE: Failed to add first financial year: " + addFyResA);
        }
        if (!addFyResA.optBoolean("isActive")) {
            throw new RuntimeException("FAILURE: First created financial year was not marked active!");
        }
        if (!"2026-04-01 00:00:00".equals(addFyResA.optString("fromDate")) ||
            !"2027-03-31 23:59:59".equals(addFyResA.optString("toDate"))) {
            throw new RuntimeException("FAILURE: Derived dates incorrect! " + addFyResA);
        }

        // Verify in DB
        int createdFyId = 0;
        try (Connection con = DBConnection.getConnection()) {
            PreparedStatement ps = con.prepareStatement("SELECT fy_id, fy_name, from_date, to_date, is_active FROM financial_year WHERE user_id = ?");
            ps.setInt(1, userAId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                createdFyId = rs.getInt("fy_id");
                System.out.println("   DB record created: fy_id=" + createdFyId +
                        ", fy_name=" + rs.getString("fy_name") +
                        ", from_date=" + rs.getString("from_date") +
                        ", to_date=" + rs.getString("to_date") +
                        ", is_active=" + rs.getInt("is_active"));
                if (rs.getInt("is_active") != 1) {
                    throw new RuntimeException("FAILURE: is_active in DB is not 1 for first created year!");
                }
            } else {
                throw new RuntimeException("FAILURE: No FY record found in DB after creation!");
            }
        }

        // 8. Confirm Dashboard now uses it
        HttpServletResponse[] dsRespA2 = new HttpServletResponse[1];
        MockResp mDsRespA2 = createResponseProxy(dsRespA2);
        dsServlet.doGet(createRequest(new HashMap<>(), sessionA, "/DashboardStatsServlet"), dsRespA2[0]);
        JSONObject dsResA2 = new JSONObject(mDsRespA2.getOutput());
        System.out.println("8. Dashboard response after creating FY: " + dsResA2);
        if (dsResA2.getInt("fyId") != createdFyId || !"2026-2027".equals(dsResA2.getString("financialYear"))) {
            throw new RuntimeException("FAILURE: Dashboard did not use the created financial year!");
        }

        // 9. Confirm GetYearsServlet now returns the created year as active
        HttpServletResponse[] gyRespA2 = new HttpServletResponse[1];
        MockResp mGyRespA2 = createResponseProxy(gyRespA2);
        gyServlet.doGet(createRequest(new HashMap<>(), sessionA, "/GetYearsServlet"), gyRespA2[0]);
        JSONObject gyResA2 = new JSONObject(mGyRespA2.getOutput());
        System.out.println("9. GetYearsServlet after creating FY: " + gyResA2);
        JSONArray yearsA2 = gyResA2.getJSONArray("years");
        if (yearsA2.length() != 1 || !yearsA2.getJSONObject(0).getBoolean("isActive")) {
            throw new RuntimeException("FAILURE: GetYearsServlet did not report created year as active!");
        }

        // 10. Confirm Transactions now allows adding transaction
        int catId = 0;
        try (Connection con = DBConnection.getConnection()) {
            PreparedStatement psCat = con.prepareStatement("INSERT INTO category (user_id, category_name, category_type) VALUES (?, 'Test Food', 'Expense')", PreparedStatement.RETURN_GENERATED_KEYS);
            psCat.setInt(1, userAId);
            psCat.executeUpdate();
            ResultSet rsCat = psCat.getGeneratedKeys();
            if (rsCat.next()) catId = rsCat.getInt(1);
        }

        HttpServletResponse[] expRespA2 = new HttpServletResponse[1];
        MockResp mExpRespA2 = createResponseProxy(expRespA2);
        Map<String, String> expParams2 = new HashMap<>();
        expParams2.put("fyId", String.valueOf(createdFyId));
        expParams2.put("categoryId", String.valueOf(catId));
        expParams2.put("amount", "250.00");
        expParams2.put("transDate", "2026-09-06");
        expParams2.put("transactionType", "Debit");
        expServlet.doPost(createRequest(expParams2, sessionA, "/AddExpenseServlet"), expRespA2[0]);
        JSONObject expResA2 = new JSONObject(mExpRespA2.getOutput());
        System.out.println("10. Add transaction response: " + expResA2);
        if (!"success".equals(expResA2.optString("status"))) {
            throw new RuntimeException("FAILURE: Could not add transaction with valid FY!");
        }

        // 11. Logout / Login again: verify created year remains
        HttpSession sessionA2 = createSession();
        HttpServletResponse[] loginRespA2 = new HttpServletResponse[1];
        MockResp mLoginRespA2 = createResponseProxy(loginRespA2);
        loginServlet.doPost(createRequest(loginParamsA, sessionA2, "/LoginServlet"), loginRespA2[0]);

        HttpServletResponse[] gyRespA3 = new HttpServletResponse[1];
        MockResp mGyRespA3 = createResponseProxy(gyRespA3);
        gyServlet.doGet(createRequest(new HashMap<>(), sessionA2, "/GetYearsServlet"), gyRespA3[0]);
        JSONObject gyResA3 = new JSONObject(mGyRespA3.getOutput());
        System.out.println("11. Relogin GetYearsServlet response: " + gyResA3);
        JSONArray yearsA3 = gyResA3.getJSONArray("years");
        if (yearsA3.length() != 1 || !"2026-2027".equals(yearsA3.getJSONObject(0).getString("fyName"))) {
            throw new RuntimeException("FAILURE: User A's financial year did not persist after relogin!");
        }

        // 12. Register completely new User B
        String userBEmail = "user_b_" + timestamp + "@test.com";
        String userBPass = "TestPass456!";
        String userBName = "User Beta " + timestamp;

        Map<String, String> regParamsB = new HashMap<>();
        regParamsB.put("fullName", userBName);
        regParamsB.put("username", "userb" + timestamp);
        regParamsB.put("email", userBEmail);
        regParamsB.put("password", userBPass);

        HttpServletResponse[] respB = new HttpServletResponse[1];
        MockResp mRespB = createResponseProxy(respB);
        regServlet.doPost(createRequest(regParamsB, null, "/RegisterServlet"), respB[0]);

        HttpSession sessionB = createSession();
        Map<String, String> loginParamsB = new HashMap<>();
        loginParamsB.put("email", userBEmail);
        loginParamsB.put("password", userBPass);

        HttpServletResponse[] loginRespB = new HttpServletResponse[1];
        MockResp mLoginRespB = createResponseProxy(loginRespB);
        loginServlet.doPost(createRequest(loginParamsB, sessionB, "/LoginServlet"), loginRespB[0]);

        int userBId = (Integer) sessionB.getAttribute("userId");
        System.out.println("12. User B ID: " + userBId);

        // 13. Confirm User B has ZERO financial years in DB and does NOT inherit User A's year
        try (Connection con = DBConnection.getConnection()) {
            PreparedStatement psB = con.prepareStatement("SELECT COUNT(*) FROM financial_year WHERE user_id = ?");
            psB.setInt(1, userBId);
            ResultSet rsB = psB.executeQuery();
            rsB.next();
            int countB = rsB.getInt(1);
            System.out.println("13. DB check for User B financial years count: " + countB);
            if (countB != 0) {
                throw new RuntimeException("FAILURE: User B has " + countB + " financial years! Expected 0.");
            }
        }

        HttpServletResponse[] gyRespB = new HttpServletResponse[1];
        MockResp mGyRespB = createResponseProxy(gyRespB);
        gyServlet.doGet(createRequest(new HashMap<>(), sessionB, "/GetYearsServlet"), gyRespB[0]);
        JSONObject gyResB = new JSONObject(mGyRespB.getOutput());
        System.out.println("   GetYearsServlet response for User B: " + gyResB);
        JSONArray yearsB = gyResB.getJSONArray("years");
        if (yearsB.length() != 0) {
            throw new RuntimeException("FAILURE: User B inherited User A's financial year! Found: " + yearsB);
        }
        System.out.println("   Confirmed: User B does NOT inherit User A's financial year!");

        System.out.println("========== ALL VERIFICATION TESTS PASSED SUCCESSFULLY! ==========");
    }
}
