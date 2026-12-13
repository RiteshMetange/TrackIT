package com.ritesh.jobtracker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.core.env.Environment;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = {
        "GOOGLE_CLIENT_ID=test-client-id",
        "GOOGLE_CLIENT_SECRET=test-client-secret",
        "ALLOWED_EMAILS=test@example.com",
        "trackit.csv.path=target/web-security-test-applications.csv",
        "spring.datasource.url=jdbc:h2:mem:trackit;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@AutoConfigureMockMvc
class WebSecurityTest {
    @Autowired MockMvc mockMvc;
    @Autowired ApplicationCsvStore store;
    @Autowired WebApplicationService webApplications;
    @Autowired ApplicationEntityRepository repository;
    @Autowired SourceDataMigration sourceDataMigration;
    @Autowired Environment environment;

    @BeforeEach void clearDb(){repository.deleteAll();}

    @Test void localProfileBindsOnlyToLoopback() {
        assertEquals("127.0.0.1", environment.getProperty("server.address"));
    }

    @Test void healthzIsPublicAndReturnsOnlyPlainOk() throws Exception {
        mockMvc.perform(get("/healthz"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/plain"))
                .andExpect(content().string("ok"));
    }

    @Test
    @WithMockUser(username = "test@example.com")
    void postRequiresCsrfToken() throws Exception {
        mockMvc.perform(post("/sync")).andExpect(status().isForbidden());
    }

    @Test
    void loginPageRendersGoogleSignInLink() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Continue with Google")));
    }

    @Test
    @WithMockUser(username = "test@example.com")
    void companyNameIsEscapedByThymeleaf() throws Exception {
        webApplications.add("test@example.com","<script>alert(1)</script>", "Safe Role", "APPLIED", LocalDate.now(), "");
        var user=new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")), java.util.Map.of("email","test@example.com","email_verified",true,"sub","test"),"sub");

        mockMvc.perform(get("/").with(oauth2Login().oauth2User(user)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("&lt;script&gt;alert(1)&lt;/script&gt;")))
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))));
    }

    @Test void differentGoogleUserCannotViewEditOrDeleteAnotherUsersRow() throws Exception {
        Application mine=webApplications.add("alice@example.com","Alice Co","Engineer","APPLIED",LocalDate.now(),"");
        var bob=new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")), java.util.Map.of("email","bob@example.com","email_verified",true,"sub","bob"),"sub");
        mockMvc.perform(get("/").with(oauth2Login().oauth2User(bob))).andExpect(status().isOk()).andExpect(content().string(not(containsString("Alice Co"))));
        mockMvc.perform(post("/applications/{id}/edit",mine.id()).with(oauth2Login().oauth2User(bob)).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).param("company","Changed").param("role","Changed").param("status","OFFER"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/applications/{id}/delete",mine.id()).with(oauth2Login().oauth2User(bob)).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().is3xxRedirection());
        assertEquals("Alice Co",webApplications.list("alice@example.com").getFirst().company());
    }

    @Test void deleteAllRemovesOnlyCallerRows() throws Exception {
        webApplications.add("alice@example.com","Alice Co","Engineer","APPLIED",LocalDate.now(),"");
        webApplications.add("bob@example.com","Bob Co","Designer","APPLIED",LocalDate.now(),"");
        var alice=new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")),java.util.Map.of("email","ALICE@example.com","email_verified",true,"sub","alice"),"sub");
        mockMvc.perform(get("/account").with(oauth2Login().oauth2User(alice))).andExpect(status().isOk()).andExpect(content().string(containsString("alice@example.com")));
        mockMvc.perform(post("/applications/delete-all").with(oauth2Login().oauth2User(alice)).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andExpect(status().is3xxRedirection());
        assertEquals(0,webApplications.list("alice@example.com").size());
        assertEquals(1,webApplications.list("bob@example.com").size());
    }

    @Test void accountRequiresLoginAndUsesOnlyAuthenticatedPrincipal() throws Exception {
        mockMvc.perform(get("/account")).andExpect(status().is3xxRedirection()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Location",containsString("/login")));
        var bob=new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")),java.util.Map.of("email","bob@example.com","email_verified",true,"name","Bob User","sub","bob"),"sub");
        mockMvc.perform(get("/account").with(oauth2Login().oauth2User(bob)).param("email","alice@example.com"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("bob@example.com")))
                .andExpect(content().string(containsString("Bob User"))).andExpect(content().string(not(containsString("alice@example.com"))));
    }

    @Test void dashboardNoLongerContainsDeleteAllForm() throws Exception {
        var user=new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")),java.util.Map.of("email","test@example.com","email_verified",true,"sub","test"),"sub");
        mockMvc.perform(get("/").with(oauth2Login().oauth2User(user))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/applications/delete-all"))))
                .andExpect(content().string(not(containsString("Delete my data"))));
    }

    @Test void unverifiedGoogleEmailIsRejected() throws Exception {
        var user=new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")),java.util.Map.of("email","test@example.com","email_verified",false,"sub","test"),"sub");
        mockMvc.perform(get("/").with(oauth2Login().oauth2User(user))).andExpect(status().isForbidden());
    }

    @Test void syncRateLimitIsPerUserAndFriendly() throws Exception {
        var user=new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")),java.util.Map.of("email","test@example.com","email_verified",true,"sub","test"),"sub");
        var request=post("/sync").with(oauth2Login().oauth2User(user)).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf());
        mockMvc.perform(request).andExpect(status().is3xxRedirection());
        mockMvc.perform(request).andExpect(status().is3xxRedirection()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attribute("error","Please wait a minute between Gmail syncs."));
    }

    @Test void sourceMigrationUpdatesOnlyUneditedLegacyRows() {
        Application legacy=new Application(0,"legacy-1",LocalDate.now(),"Workday Co","Engineer",Status.APPLIED,"DIRECT","Workday <jobs@myworkday.com>","Application received","",false);
        Application edited=new Application(0,"legacy-2",LocalDate.now(),"Edited Co","Engineer",Status.APPLIED,"DIRECT","jobs@linkedin.com","Application received","",true);
        repository.saveAndFlush(new ApplicationEntity("alice@example.com",legacy));
        repository.saveAndFlush(new ApplicationEntity("alice@example.com",edited));
        sourceDataMigration.run(null);
        var rows=repository.findByUserEmailOrderByAppliedDateDescIdDesc("alice@example.com");
        assertEquals("WORKDAY",rows.stream().filter(r->"legacy-1".equals(r.getGmailMessageId())).findFirst().orElseThrow().toApplication().source());
        assertEquals("DIRECT",rows.stream().filter(r->"legacy-2".equals(r.getGmailMessageId())).findFirst().orElseThrow().toApplication().source());
    }

    @Test void jobUrlRejectsUnsafeSchemes() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,()->webApplications.add("alice@example.com","A","R","APPLIED",LocalDate.now(),"","javascript:alert(1)"));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,()->webApplications.add("alice@example.com","A","R","APPLIED",LocalDate.now(),"","data:text/html,unsafe"));
    }

    @Test void anotherUserCannotSetOrViewJobUrl() throws Exception {
        Application aliceRow=webApplications.add("alice@example.com","Private Job","Engineer","APPLIED",LocalDate.now(),"","https://jobs.example/alice-secret");
        var bob=new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")),java.util.Map.of("email","bob@example.com","email_verified",true,"sub","bob"),"sub");
        mockMvc.perform(get("/").with(oauth2Login().oauth2User(bob))).andExpect(status().isOk()).andExpect(content().string(not(containsString("jobs.example/alice-secret"))));
        mockMvc.perform(post("/applications/{id}/edit",aliceRow.id()).with(oauth2Login().oauth2User(bob)).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).param("company","Changed").param("role","Changed").param("status","OFFER").param("jobUrl","https://jobs.example/bob"))
                .andExpect(status().is3xxRedirection());
        assertEquals("https://jobs.example/alice-secret",webApplications.list("alice@example.com").getFirst().jobUrl());
    }
}
