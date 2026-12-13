package com.ritesh.jobtracker;

import com.google.api.client.auth.oauth2.BearerToken;
import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.stereotype.Service;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.*;

@Service public class GmailSyncService {
 private final OAuth2AuthorizedClientManager authorizedClientManager; private final WebApplicationService applications;
 public GmailSyncService(OAuth2AuthorizedClientManager manager,WebApplicationService applications){this.authorizedClientManager=manager;this.applications=applications;}
 public ApplicationCsvStore.SyncResult sync(Authentication principal,String email){try{OAuth2AuthorizedClient client=authorizedClientManager.authorize(OAuth2AuthorizeRequest.withClientRegistrationId("google").principal(principal).build());if(client==null||client.getAccessToken()==null)throw new ReauthenticationRequiredException();Credential credential=new Credential(BearerToken.authorizationHeaderAccessMethod());credential.setAccessToken(client.getAccessToken().getTokenValue());Gmail gmail=new Gmail.Builder(GoogleNetHttpTransport.newTrustedTransport(),GsonFactory.getDefaultInstance(),credential).setApplicationName("TrackIT").build();List<Application> incoming=new ArrayList<>();for(Main.TrackedEmail item:Main.fetchMatchingMessages(gmail))incoming.add(new Application(0,item.messageId(),Main.applicationDate(item),item.company(),item.role(),item.status(),item.source().name(),item.rawSender(),item.rawSubject(),"",false));return applications.sync(email,incoming);}catch(WebApplicationService.UserRowLimitException e){throw e;}catch(ApplicationCsvStore.CsvAccessException|ApplicationCsvStore.InvalidCsvException e){throw new GmailSyncException(e);}catch(GoogleJsonResponseException e){if(e.getStatusCode()==401)throw new ReauthenticationRequiredException();throw new GmailSyncException();}catch(OAuth2AuthorizationException e){throw new ReauthenticationRequiredException();}catch(IOException|GeneralSecurityException e){throw new GmailSyncException();}}
 public static class ReauthenticationRequiredException extends RuntimeException{public ReauthenticationRequiredException(){super("Please sign in again.");}}
 public static class GmailSyncException extends RuntimeException{public GmailSyncException(){super("Gmail could not be reached. Check your connection and try again.");}public GmailSyncException(Throwable cause){super("Gmail sync could not be completed.",cause);}}
}
