package com.fooddelivery.controller;

import com.fooddelivery.dao.UserDAO;
import com.fooddelivery.dao.impl.UserDAOImpl;
import com.fooddelivery.model.User;
import com.fooddelivery.service.AuthService;
import com.fooddelivery.util.AppConfig;
import com.fooddelivery.util.PasswordUtil;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Real Google Sign-In OAuth 2.0 / OIDC Authorization Code + PKCE flow.
 * Fails honestly with clear admin setup reference if OAuth credentials are absent.
 */
@WebServlet(urlPatterns = {"/oauth/google", "/oauth/google/callback", "/auth/google", "/auth/google/callback"})
public class GoogleOAuthServlet extends HttpServlet {

    private static final SecureRandom RNG = new SecureRandom();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final Pattern ID_TOKEN_P = Pattern.compile("\"id_token\"\\s*:\\s*\"([^\"]+)\"");

    private final UserDAO userDAO = new UserDAOImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String clientId = AppConfig.get("oauth.google.clientId", "");
        String clientSecret = AppConfig.get("oauth.google.clientSecret", "");
        if (clientId.isEmpty() || clientSecret.isEmpty()) {
            System.out.println("[CraveKart OAuth] Google credentials missing (oauth.google.clientId / clientSecret). See SETUP_REAL_SERVICES.md.");
            req.getSession(true).setAttribute("flashError",
                    "Google Sign-In needs Admin setup (oauth.google.clientId / clientSecret). See SETUP_REAL_SERVICES.md.");
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        String reqHost = req.getServerName() != null ? req.getServerName() : "";
        String dynamicRedirect = req.getScheme() + "://" + reqHost
                + ((req.getServerPort() == 80 || req.getServerPort() == 443) ? "" : ":" + req.getServerPort())
                + req.getContextPath() + "/auth/google/callback";
        String redirectUri = AppConfig.get("oauth.google.redirectUri", "");
        if (redirectUri.isEmpty()) {
            redirectUri = dynamicRedirect;
        } else {
            try {
                String cfgHost = URI.create(redirectUri).getHost();
                if (cfgHost != null && !reqHost.isEmpty() && !cfgHost.equalsIgnoreCase(reqHost)) {
                    redirectUri = dynamicRedirect;
                }
            } catch (Exception ignored) {
                redirectUri = dynamicRedirect;
            }
        }

        String sp = req.getServletPath();
        if ("/oauth/google".equals(sp) || "/auth/google".equals(sp)) {
            byte[] verifierBytes = new byte[32];
            RNG.nextBytes(verifierBytes);
            String codeVerifier = Base64.getUrlEncoder().withoutPadding().encodeToString(verifierBytes);
            String state = UUID.randomUUID().toString();
            String codeChallenge;
            try {
                byte[] digest = MessageDigest.getInstance("SHA-256").digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
                codeChallenge = Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
            } catch (Exception e) {
                throw new ServletException("SHA-256 unavailable", e);
            }

            HttpSession session = req.getSession(true);
            session.setAttribute("googleOAuthState", state);
            session.setAttribute("googlePkceVerifier", codeVerifier);
            String next = ValidationUtil.trimOrNull(req.getParameter("next"));
            if (next != null) session.setAttribute("googleOAuthNext", next);

            String authUrl = "https://accounts.google.com/o/oauth2/v2/auth"
                    + "?client_id=" + enc(clientId)
                    + "&redirect_uri=" + enc(redirectUri)
                    + "&response_type=code"
                    + "&scope=" + enc("openid email profile")
                    + "&state=" + enc(state)
                    + "&code_challenge=" + enc(codeChallenge)
                    + "&code_challenge_method=S256"
                    + "&prompt=select_account";
            resp.sendRedirect(authUrl);
            return;
        }

        // /auth/google/callback or /oauth/google/callback
        HttpSession session = req.getSession(false);
        String expectedState = session != null ? (String) session.getAttribute("googleOAuthState") : null;
        String codeVerifier = session != null ? (String) session.getAttribute("googlePkceVerifier") : null;
        String next = session != null ? (String) session.getAttribute("googleOAuthNext") : null;
        String state = req.getParameter("state");
        String code = req.getParameter("code");
        String errParam = req.getParameter("error");

        if (session != null) {
            session.removeAttribute("googleOAuthState");
            session.removeAttribute("googlePkceVerifier");
            session.removeAttribute("googleOAuthNext");
        }

        if (errParam != null || ValidationUtil.isBlank(code) || expectedState == null || !expectedState.equals(state)) {
            req.getSession(true).setAttribute("flashError", "Google Sign-In was cancelled or failed state check.");
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        try {
            String form = "code=" + enc(code)
                    + "&client_id=" + enc(clientId)
                    + "&client_secret=" + enc(clientSecret)
                    + "&redirect_uri=" + enc(redirectUri)
                    + "&grant_type=authorization_code"
                    + "&code_verifier=" + enc(codeVerifier);
            HttpRequest tokenReq = HttpRequest.newBuilder()
                    .uri(URI.create("https://oauth2.googleapis.com/token"))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> tokenResp = HTTP.send(tokenReq, HttpResponse.BodyHandlers.ofString());
            if (tokenResp.statusCode() < 200 || tokenResp.statusCode() >= 300) {
                req.getSession(true).setAttribute("flashError", "Google token exchange failed (HTTP " + tokenResp.statusCode() + "). Check authorized redirect URI.");
                resp.sendRedirect(req.getContextPath() + "/login");
                return;
            }
            Matcher m = ID_TOKEN_P.matcher(tokenResp.body());
            if (!m.find()) {
                req.getSession(true).setAttribute("flashError", "Google did not return an ID token.");
                resp.sendRedirect(req.getContextPath() + "/login");
                return;
            }
            String idToken = m.group(1);

            // Verify ID token server-side via Google tokeninfo endpoint
            HttpRequest verifyReq = HttpRequest.newBuilder()
                    .uri(URI.create("https://oauth2.googleapis.com/tokeninfo?id_token=" + enc(idToken)))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();
            HttpResponse<String> verifyResp = HTTP.send(verifyReq, HttpResponse.BodyHandlers.ofString());
            if (verifyResp.statusCode() != 200) {
                req.getSession(true).setAttribute("flashError", "Unable to verify Google ID token.");
                resp.sendRedirect(req.getContextPath() + "/login");
                return;
            }
            String body = verifyResp.body();
            String aud = extractJsonField(body, "aud");
            String iss = extractJsonField(body, "iss");
            String exp = extractJsonField(body, "exp");
            String sub = extractJsonField(body, "sub");
            String email = extractJsonField(body, "email");
            String emailVerified = extractJsonField(body, "email_verified");
            String name = extractJsonField(body, "name");

            boolean validIssuer = "https://accounts.google.com".equals(iss) || "accounts.google.com".equals(iss);
            boolean notExpired = false;
            try {
                notExpired = !exp.isEmpty() && (Long.parseLong(exp) * 1000L > System.currentTimeMillis());
            } catch (NumberFormatException ignored) {}

            if (!clientId.equals(aud) || !validIssuer || !notExpired || !"true".equalsIgnoreCase(emailVerified) || ValidationUtil.isBlank(email)) {
                req.getSession(true).setAttribute("flashError", "Google token audience, issuer, expiry, or email verification failed.");
                resp.sendRedirect(req.getContextPath() + "/login");
                return;
            }

            User user = userDAO.findByGoogleSub(sub);
            if (user == null) {
                user = userDAO.findByEmail(email.toLowerCase());
                if (user != null) {
                    userDAO.linkGoogleAccount(user.getUserId(), sub);
                    user.setGoogleSub(sub);
                    user.setEmailVerified(true);
                } else {
                    user = new User();
                    user.setFullName(!ValidationUtil.isBlank(name) ? name : email.split("@")[0]);
                    user.setEmail(email.toLowerCase());
                    user.setPhone(null);
                    user.setPasswordHash(PasswordUtil.hashPassword(UUID.randomUUID().toString()));
                    user.setRole("CUSTOMER");
                    user.setActive(true);
                    user.setEmailVerified(true);
                    user.setAuthProvider("GOOGLE");
                    user.setGoogleSub(sub);
                    int uid = userDAO.createUser(user);
                    user.setUserId(uid);
                }
            }
            if (!user.isActive()) {
                req.getSession(true).setAttribute("flashError", "Account deactivated. Contact support.");
                resp.sendRedirect(req.getContextPath() + "/login");
                return;
            }

            AuthService.establishSession(req, user, "GOOGLE_OIDC");
            resp.sendRedirect(AuthService.resolveRoleRedirect(req, user, next));
        } catch (Exception e) {
            req.getSession(true).setAttribute("flashError", "Google Sign-In error: " + e.getMessage());
            resp.sendRedirect(req.getContextPath() + "/login");
        }
    }

    private String enc(String val) {
        return URLEncoder.encode(val != null ? val : "", StandardCharsets.UTF_8);
    }

    private String extractJsonField(String json, String field) {
        if (json == null) return null;
        Pattern p = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*(?:\"([^\"]*)\"|([0-9]+|true|false))");
        Matcher m = p.matcher(json);
        if (!m.find()) return null;
        return m.group(1) != null ? m.group(1) : m.group(2);
    }
}
