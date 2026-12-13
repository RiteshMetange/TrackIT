package com.ritesh.jobtracker;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.*;

@Service
public class WebApplicationService {
 private final ApplicationEntityRepository repository;
 public WebApplicationService(ApplicationEntityRepository repository){this.repository=repository;}
 @Transactional(readOnly=true) public List<Application> list(String email){return repository.findByUserEmailOrderByAppliedDateDescIdDesc(normalize(email)).stream().map(entity -> entity.toApplication()).toList();}
 @Transactional public Application add(String email,String company,String role,String status,LocalDate date,String notes){return add(email,company,role,status,date,notes,"");}
 @Transactional public Application add(String email,String company,String role,String status,LocalDate date,String notes,String jobUrl){String owner=normalize(email);validateFields(company,role,notes);jobUrl=validateJobUrl(jobUrl);ensureCapacity(owner,1);Application a=new Application(0,"",date==null?LocalDate.now():date,company.trim(),role.trim(),parse(status),"MANUAL","","",notes,false,jobUrl);return repository.save(new ApplicationEntity(owner,a)).toApplication();}
 @Transactional public Application edit(String email,int id,String company,String role,String status,String notes){return edit(email,id,company,role,status,notes,owned(email,id).getJobUrl());}
 @Transactional public Application edit(String email,int id,String company,String role,String status,String notes,String jobUrl){validateFields(company,role,notes);jobUrl=validateJobUrl(jobUrl);ApplicationEntity row=owned(email,id);Application updated=row.toApplication().withField("company",company.trim()).withField("role",role.trim()).withField("status",parse(status).name()).withField("notes",notes).withField("jobUrl",jobUrl);row.copy(updated);return row.toApplication();}
 @Transactional public void delete(String email,int id){repository.delete(owned(email,id));}
 @Transactional public ApplicationCsvStore.SyncResult sync(String email,List<Application> incoming){int added=0,seen=0;String owner=normalize(email);for(Application app:incoming){if(!app.gmailMessageId().isBlank()&&repository.existsByUserEmailAndGmailMessageId(owner,app.gmailMessageId())){seen++;continue;}if(repository.countByUserEmail(owner)>=2000)throw new UserRowLimitException();repository.save(new ApplicationEntity(owner,app));added++;}return new ApplicationCsvStore.SyncResult(added,seen);}
 @Transactional public void deleteAll(String email){repository.deleteByUserEmail(normalize(email));}
 private void ensureCapacity(String owner,int count){if(repository.countByUserEmail(owner)+count>2000)throw new UserRowLimitException();}
 private static void validateFields(String company,String role,String notes){if(company==null||company.isBlank()||company.length()>200)throw new IllegalArgumentException("Company is required and must be 200 characters or fewer.");if(role==null||role.isBlank()||role.length()>200)throw new IllegalArgumentException("Role is required and must be 200 characters or fewer.");if(notes!=null&&notes.length()>2000)throw new IllegalArgumentException("Notes must be 2000 characters or fewer.");}
 private static String validateJobUrl(String value){if(value==null||value.isBlank())return "";String url=value.trim();if(url.length()>2000)throw new IllegalArgumentException("Job link must be 2000 characters or fewer.");try{java.net.URI uri=new java.net.URI(url);String scheme=uri.getScheme();if(!uri.isAbsolute()||uri.getHost()==null||!("http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme)))throw new IllegalArgumentException("Job link must be an absolute http or https URL.");return url;}catch(java.net.URISyntaxException e){throw new IllegalArgumentException("Enter a valid http or https job link.");}}
 public static boolean isValidJobUrl(String value){try{return !validateJobUrl(value).isEmpty();}catch(IllegalArgumentException e){return false;}}
 public static class UserRowLimitException extends RuntimeException{public UserRowLimitException(){super("You have reached the 2,000 application limit. Delete an application before adding more.");}}
 private ApplicationEntity owned(String email,int id){return repository.findByIdAndUserEmail((long)id,normalize(email)).orElseThrow(()->new ApplicationService.ApplicationNotFoundException(id));}
 private static String normalize(String email){if(email==null||email.isBlank())throw new IllegalStateException("Please sign in again.");return email.trim().toLowerCase(Locale.ROOT);}
 private static Status parse(String value){try{return Status.valueOf(value==null?"":value.trim().toUpperCase(Locale.ROOT));}catch(Exception e){throw new ApplicationService.BadApplicationStatusException();}}
}
