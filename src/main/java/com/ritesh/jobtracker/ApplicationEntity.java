package com.ritesh.jobtracker;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name="applications", indexes=@Index(name="ix_applications_user_email", columnList="user_email"), uniqueConstraints=@UniqueConstraint(name="ux_applications_user_message", columnNames={"user_email","gmail_message_id"}))
public class ApplicationEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="user_email", nullable=false, length=320) private String userEmail;
    @Column(name="gmail_message_id") private String gmailMessageId;
    @Column(name="applied_date", nullable=false) private LocalDate appliedDate;
    private String company;
    private String role;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private Status status;
    private String source;
    @Column(length=4096) private String notes;
    @Column(nullable=false) private boolean userEdited;
    private String sender;
    private String subject;
    @Column(name="job_url", length=2000) private String jobUrl;

    protected ApplicationEntity() {}
    public ApplicationEntity(String userEmail, Application app) { this.userEmail=userEmail; copy(app); }
    public void copy(Application app) { gmailMessageId=app.gmailMessageId().isBlank()?null:app.gmailMessageId(); appliedDate=app.appliedDate(); company=app.company(); role=app.role(); status=app.status(); source=app.source(); notes=app.notes(); userEdited=app.userEdited(); sender=app.sender(); subject=app.subject(); jobUrl=app.jobUrl(); }
    public Application toApplication() { return new Application(Math.toIntExact(id),gmailMessageId,appliedDate,company,role,status,source,sender,subject,notes,userEdited,jobUrl); }
    public Long getId(){return id;} public String getGmailMessageId(){return gmailMessageId;} public boolean isUserEdited(){return userEdited;} public String getUserEmail(){return userEmail;} public String getSender(){return sender;} public String getJobUrl(){return jobUrl;}
    public void setSource(String source){this.source=source;}
}
