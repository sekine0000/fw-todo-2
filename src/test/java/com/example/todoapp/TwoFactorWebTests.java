package com.example.todoapp;

import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;

@WebMvcTest(TwoFactorController.class)
@Import({AuditSecurityConfiguration.class, TotpService.class})
@org.springframework.boot.autoconfigure.ImportAutoConfiguration(org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration.class)
@org.springframework.boot.context.properties.EnableConfigurationProperties(org.springframework.boot.security.autoconfigure.SecurityProperties.class)
@org.springframework.test.context.TestPropertySource(properties = {"spring.security.user.name=admin", "SPRING_SECURITY_USER_PASSWORD=test-password", "spring.security.user.roles=ADMIN"})
class TwoFactorWebTests {
    @Autowired org.springframework.web.context.WebApplicationContext context;
    @MockitoBean TwoFactorService service;
    @Autowired TotpService totp;
    MockMvc mvc;
    @BeforeEach void setup() {
        mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(context)
                .apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()).build();
    }
    MockHttpSession pending(long expiry) {
        var session = new MockHttpSession();
        session.setAttribute(TwoFactorLogin.PENDING, new TwoFactorLogin.Pending(
                UsernamePasswordAuthenticationToken.authenticated("admin", null, AuthorityUtils.createAuthorityList("ROLE_ADMIN")), expiry));
        return session;
    }
    @Test void passwordLoginRequiresTotpBeforeAuthenticationIsPersisted() throws Exception {
        when(service.enabled("admin")).thenReturn(true);
        var result = mvc.perform(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin()
                .user("admin").password("test-password"))
                .andExpect(redirectedUrl("/2fa")).andExpect(unauthenticated()).andReturn();
        var session = (MockHttpSession) result.getRequest().getSession();
        assertNotNull(session.getAttribute(TwoFactorLogin.PENDING));
        mvc.perform(get("/admin/audit-logs").session(session)).andExpect(redirectedUrl("/2fa"));
        mvc.perform(get("/todos").session(session)).andExpect(redirectedUrl("/2fa"));
        mvc.perform(post("/api/todo").session(session).with(csrf())).andExpect(redirectedUrl("/2fa"));
        mvc.perform(get("/settings/2fa").session(session)).andExpect(redirectedUrl("/2fa"));
    }
    @Test void validCodeRestoresAuthenticationAndRotatesSession() throws Exception {
        var session = pending(Instant.now().getEpochSecond() + 300);
        String oldId = session.getId();
        when(service.verify("admin", "123456", false)).thenReturn(true);
        mvc.perform(post("/2fa").session(session).with(csrf()).param("code", "123456"))
                .andExpect(redirectedUrl("/admin/audit-logs")).andExpect(authenticated().withUsername("admin"));
        assertNotEquals(oldId, session.getId());
        assertNull(session.getAttribute(TwoFactorLogin.PENDING));
    }
    @Test void databaseFailureCannotLeavePasswordAuthenticationInSession() {
        when(service.enabled("admin")).thenThrow(new IllegalStateException("Database unavailable"));
        var session = new MockHttpSession();
        assertThrows(Exception.class, () -> mvc.perform(post("/login").session(session).with(csrf())
                .param("username", "admin").param("password", "test-password")));
        assertNull(session.getAttribute("SPRING_SECURITY_CONTEXT"));
        assertNotNull(session.getAttribute(TwoFactorLogin.PENDING));
    }
    @Test void challengeRendersCodeFormWithCsrf() throws Exception {
        mvc.perform(get("/2fa").session(pending(Instant.now().getEpochSecond() + 300)))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"_csrf\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("one-time-code")));
    }

    @Test void pendingLoginCanLoadThemeAssetsButCannotUseScreenApi() throws Exception {
        var session = pending(Instant.now().getEpochSecond() + 300);
        for (String path : new String[]{"/css/style.css", "/css/label-colors.css", "/js/theme.js"}) {
            mvc.perform(get(path).session(session)).andExpect(status().isOk());
        }
        mvc.perform(get("/ui-api/saved-searches").session(session)).andExpect(redirectedUrl("/2fa"));
        mvc.perform(get("/2fa").session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/js/theme.js")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-theme-toggle")));
    }
    @Test void invalidCodeAndCsrfCannotFinishLogin() throws Exception {
        var session = pending(Instant.now().getEpochSecond() + 300);
        mvc.perform(post("/2fa").session(session).param("code", "123456")).andExpect(status().isForbidden());
        verifyNoInteractions(service);
        mvc.perform(post("/2fa").session(session).with(csrf()).param("code", "123456"))
                .andExpect(redirectedUrl("/2fa?error")).andExpect(unauthenticated());
        assertNotNull(session.getAttribute(TwoFactorLogin.PENDING));
    }
    @Test void expiredLoginAndDirectChallengeCannotAuthenticate() throws Exception {
        mvc.perform(get("/2fa").session(pending(0))).andExpect(redirectedUrl("/login?expired"));
        mvc.perform(get("/2fa")).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/2fa").with(csrf()).param("code", "123456")).andExpect(redirectedUrl("/login"));
        verifyNoInteractions(service);
    }
    @Test void anonymousAndCsrfCannotChangeSettings() throws Exception {
        mvc.perform(get("/settings/2fa")).andExpect(status().is3xxRedirection());
        for (String action : new String[]{"setup", "enable", "disable"}) {
            mvc.perform(post("/settings/2fa/" + action).with(user("alice"))).andExpect(status().isForbidden());
        }
        verifyNoInteractions(service);
    }
    @Test void setupQrDecodesToGoogleAuthenticatorUri() throws Exception {
        when(service.configured()).thenReturn(true);
        var session = new MockHttpSession();
        mvc.perform(post("/settings/2fa/setup").with(user("alice")).with(csrf()).session(session))
                .andExpect(redirectedUrl("/settings/2fa"));
        var result = mvc.perform(get("/settings/2fa").with(user("alice")).session(session))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store")).andReturn();
        var model = result.getModelAndView().getModel();
        byte[] png = java.util.Base64.getDecoder().decode((String) model.get("qr"));
        var image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
        var bitmap = new com.google.zxing.BinaryBitmap(new com.google.zxing.common.HybridBinarizer(new com.google.zxing.client.j2se.BufferedImageLuminanceSource(image)));
        String uri = new com.google.zxing.MultiFormatReader().decode(bitmap).getText();
        assertTrue(uri.startsWith("otpauth://totp/ToDo%3Aalice?secret=" + model.get("secret")));
        assertTrue(uri.endsWith("&issuer=ToDo&algorithm=SHA1&digits=6&period=30"));
        mvc.perform(post("/settings/2fa/enable").with(user("alice")).with(csrf()).session(session).param("code", "123456"));
        verify(service).enable(eq("alice"), eq((String) model.get("secret")), eq("123456"));
    }
    @Test void disableRequiresVerificationForCurrentUser() throws Exception {
        mvc.perform(post("/settings/2fa/disable").with(user("alice")).with(csrf()).param("code", "123456"))
                .andExpect(redirectedUrl("/settings/2fa"));
        verify(service).verify("alice", "123456", true);
    }
    @Test void enrollmentIsLimitedToFiveAttemptsAndBoundToUser() throws Exception {
        when(service.configured()).thenReturn(true);
        var session = new MockHttpSession();
        mvc.perform(post("/settings/2fa/setup").with(user("alice")).with(csrf()).session(session));
        mvc.perform(post("/settings/2fa/enable").with(user("bob")).with(csrf()).session(session).param("code", "123456"));
        verify(service, never()).enable(anyString(), anyString(), anyString());
        for (int i = 0; i < 6; i++) {
            mvc.perform(post("/settings/2fa/enable").with(user("alice")).with(csrf()).session(session).param("code", "123456"));
        }
        verify(service, times(5)).enable(eq("alice"), anyString(), eq("123456"));
    }
}
