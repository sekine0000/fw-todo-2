package com.example.todoapp;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;

@Controller
public class TwoFactorController {
    private static final String SETUP = TwoFactorController.class.getName() + ".setup";
    private record Setup(String username, String secret, long expiresAt, int attempts) implements java.io.Serializable { }
    private final TwoFactorService service;
    private final TotpService totp;
    public TwoFactorController(TwoFactorService service, TotpService totp) { this.service = service; this.totp = totp; }

    @GetMapping("/2fa")
    String challenge(HttpSession session) {
        return session.getAttribute(TwoFactorLogin.PENDING) == null ? "redirect:/login" : "two-factor-challenge";
    }
    @PostMapping("/2fa")
    void verify(@RequestParam String code, HttpServletRequest request, HttpServletResponse response) throws Exception {
        var session = request.getSession(false);
        var pending = session == null ? null : (TwoFactorLogin.Pending) session.getAttribute(TwoFactorLogin.PENDING);
        if (pending == null || pending.expiresAt() <= Instant.now().getEpochSecond()) {
            response.sendRedirect(request.getContextPath() + "/login"); return;
        }
        if (!service.verify(pending.authentication().getName(), code, false)) {
            response.sendRedirect(request.getContextPath() + "/2fa?error"); return;
        }
        session.removeAttribute(TwoFactorLogin.PENDING);
        request.changeSessionId();
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(pending.authentication());
        SecurityContextHolder.setContext(context);
        TwoFactorLogin.repository().saveContext(context, request, response);
        var success = new SavedRequestAwareAuthenticationSuccessHandler();
        success.setDefaultTargetUrl("/admin/audit-logs");
        success.onAuthenticationSuccess(request, response, pending.authentication());
    }
    @GetMapping("/settings/2fa")
    String settings(Authentication authentication, HttpSession session, Model model, HttpServletResponse response) throws Exception {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        boolean enabled = service.enabled(authentication.getName());
        model.addAttribute("enabled", enabled);
        model.addAttribute("configured", service.configured());
        Setup setup = (Setup) session.getAttribute(SETUP);
        if (setup != null && (!setup.username().equals(authentication.getName()) || setup.expiresAt() <= Instant.now().getEpochSecond())) {
            session.removeAttribute(SETUP); setup = null;
        }
        if (!enabled && setup != null) {
            String uri = "otpauth://totp/" + encode("ToDo:" + authentication.getName()) + "?secret=" + setup.secret()
                    + "&issuer=ToDo&algorithm=SHA1&digits=6&period=30";
            var matrix = new QRCodeWriter().encode(uri, BarcodeFormat.QR_CODE, 300, 300);
            var out = new java.io.ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            model.addAttribute("qr", Base64.getEncoder().encodeToString(out.toByteArray()));
            model.addAttribute("secret", setup.secret());
        }
        return "two-factor-settings";
    }
    @PostMapping("/settings/2fa/setup")
    String setup(Authentication authentication, HttpSession session, RedirectAttributes flash) {
        if (!service.configured()) { flash.addFlashAttribute("error", "管理者による暗号化キーの設定が必要です。"); }
        else if (!service.enabled(authentication.getName())) {
            Setup existing = (Setup) session.getAttribute(SETUP);
            if (existing == null || !existing.username().equals(authentication.getName()) || existing.expiresAt() <= Instant.now().getEpochSecond()) {
                session.setAttribute(SETUP, new Setup(authentication.getName(), totp.newSecret(), Instant.now().getEpochSecond() + 600, 0));
            }
        }
        return "redirect:/settings/2fa";
    }
    @PostMapping("/settings/2fa/enable")
    String enable(Authentication authentication, HttpSession session, @RequestParam String code, RedirectAttributes flash) {
        synchronized (session) {
            Setup setup = (Setup) session.getAttribute(SETUP);
            if (setup != null && setup.username().equals(authentication.getName()) && setup.expiresAt() > Instant.now().getEpochSecond()
                    && setup.attempts() < 5) {
                session.setAttribute(SETUP, new Setup(setup.username(), setup.secret(), setup.expiresAt(), setup.attempts() + 1));
                if (service.enable(authentication.getName(), setup.secret(), code)) {
                    session.removeAttribute(SETUP);
                    flash.addFlashAttribute("message", "二要素認証を有効にしました。次のログインからコードが必要です。");
                    return "redirect:/settings/2fa";
                }
            }
        }
        flash.addFlashAttribute("error", "コードが無効か、登録の有効期限・試行回数を超えています。10分後に再登録できます。");
        return "redirect:/settings/2fa";
    }
    @PostMapping("/settings/2fa/disable")
    String disable(Authentication authentication, @RequestParam String code, RedirectAttributes flash, HttpSession session) {
        if (service.verify(authentication.getName(), code, true)) {
            session.removeAttribute(SETUP);
            flash.addFlashAttribute("message", "二要素認証を無効にしました。");
        } else { flash.addFlashAttribute("error", "コードが無効・使用済みです。5回失敗すると5分間停止します。"); }
        return "redirect:/settings/2fa";
    }
    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20"); }
}
